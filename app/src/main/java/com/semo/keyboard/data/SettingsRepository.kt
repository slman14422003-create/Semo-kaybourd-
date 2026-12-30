package com.semo.keyboard.data

import android.content.Context
import android.os.UserManager
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.semo.keyboard.domain.model.AnimationSpeed
import com.semo.keyboard.domain.model.AutoCorrectLevel
import com.semo.keyboard.domain.model.LearnSpeed
import com.semo.keyboard.domain.model.ArabicLayout
import com.semo.keyboard.domain.model.EnglishLayout
import com.semo.keyboard.domain.model.BackspaceSpeed
import com.semo.keyboard.domain.model.HideButtonMode
import com.semo.keyboard.domain.model.HoldDelay
import com.semo.keyboard.domain.model.SpaceBarAction
import com.semo.keyboard.domain.model.KeyboardLanguage
import com.semo.keyboard.domain.model.KeyboardSize
import com.semo.keyboard.domain.model.KeyboardStyle
import com.semo.keyboard.domain.model.KeySpacing
import com.semo.keyboard.domain.model.NumKeyTarget
import com.semo.keyboard.domain.model.ToolbarItem
import com.semo.keyboard.domain.model.KeyboardTheme
import com.semo.keyboard.domain.model.ThemeTweaks
import com.semo.keyboard.domain.model.AppLanguage
import com.semo.keyboard.domain.logic.TranslateLanguages
import com.semo.keyboard.domain.model.OneHandMode
import com.semo.keyboard.domain.model.SemoSettings
import com.semo.keyboard.domain.model.ThemeMode
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

internal val Context.semoDataStore by preferencesDataStore(
    name = "semo_keyboard_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

internal fun Context.isUserStorageUnlocked(): Boolean =
    (getSystemService(Context.USER_SERVICE) as? UserManager)?.isUserUnlocked ?: true

internal fun Context.credentialPrefsFlow(): Flow<Preferences> {
    val app = applicationContext
    return flow {
        if (!app.isUserStorageUnlocked()) {
            emit(emptyPreferences())
            while (!app.isUserStorageUnlocked()) delay(1500)
        }
        emitAll(
            app.semoDataStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        )
    }
}

private const val SETTINGS_FILE_NAME = "semo_keyboard_settings"
private val settingsStoreLock = Any()

@Volatile
private var settingsStoreRef: DataStore<Preferences>? = null

internal fun Context.semoSettingsStore(): DataStore<Preferences> {
    val app = applicationContext
    return settingsStoreRef ?: synchronized(settingsStoreLock) {
        settingsStoreRef ?: PreferenceDataStoreFactory.create(
            migrations = listOf(LegacySettingsMigration(app))
        ) {
            File(app.createDeviceProtectedStorageContext().filesDir, "datastore/$SETTINGS_FILE_NAME.preferences_pb")
        }.also { settingsStoreRef = it }
    }
}

private class LegacySettingsMigration(private val app: Context) : DataMigration<Preferences> {
    private val excludedKeys = setOf("clipboard_items", "learned_words")

    private fun legacyFile() = File(app.filesDir, "datastore/$SETTINGS_FILE_NAME.preferences_pb")

    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData.asMap().isEmpty() && app.isUserStorageUnlocked() && legacyFile().exists()

    @Suppress("UNCHECKED_CAST")
    override suspend fun migrate(currentData: Preferences): Preferences {
        val old = app.semoDataStore.data.first()
        val merged = currentData.toMutablePreferences()
        for ((key, value) in old.asMap()) {
            if (key.name in excludedKeys) continue
            merged[key as Preferences.Key<Any>] = value
        }
        return merged.toPreferences()
    }

    override suspend fun cleanUp() = Unit
}

private fun decodeToolbar(raw: String?, translateSeen: Boolean, voiceSeen: Boolean): List<ToolbarItem> {
    if (raw == null) return ToolbarItem.entries.toList()
    var list = raw.split(',').mapNotNull { n -> runCatching { enumValueOf<ToolbarItem>(n) }.getOrNull() }.distinct()
    if (list.isEmpty()) return ToolbarItem.entries.toList()
    if (!translateSeen && ToolbarItem.TRANSLATE !in list) list = list + ToolbarItem.TRANSLATE
    if (!voiceSeen && ToolbarItem.VOICE !in list) list = list + ToolbarItem.VOICE

    val others = ToolbarItem.entries.filter { it != ToolbarItem.CALC && it != ToolbarItem.TRANSLATE && it != ToolbarItem.VOICE }
    if (ToolbarItem.CALC !in list && others.all { it in list }) return list + ToolbarItem.CALC
    return list
}

private fun decodeTones(raw: String?): Map<String, String> =
    raw.orEmpty().split(' ').mapNotNull { pair ->
        val i = pair.indexOf('=')
        if (i > 0 && i < pair.length - 1) pair.substring(0, i) to pair.substring(i + 1) else null
    }.toMap()

private fun decodeVariants(raw: String?): Map<String, String> =
    raw.orEmpty().split(';').mapNotNull { pair ->
        val i = pair.indexOf('=')
        if (i > 0 && i < pair.length - 1) pair.substring(0, i) to pair.substring(i + 1) else null
    }.toMap()

private fun decodeLanguages(raw: String?): List<KeyboardLanguage> {
    val default = listOf(KeyboardLanguage.ENGLISH, KeyboardLanguage.ARABIC)
    if (raw == null) return default
    val list = raw.split(',').mapNotNull { n -> runCatching { enumValueOf<KeyboardLanguage>(n) }.getOrNull() }.distinct()
    return if (list.isEmpty()) default else list
}

private inline fun <reified T : Enum<T>> String?.toEnumOr(default: T): T =
    this?.let { s -> runCatching { enumValueOf<T>(s) }.getOrNull() } ?: default

class SettingsRepository(context: Context) {

    private val appCtx = context.applicationContext
    private val store = context.applicationContext.semoSettingsStore()
    private val lowEnd: Boolean by lazy { com.semo.keyboard.util.DeviceTier.isLowEnd(appCtx) }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val KEYBOARD_THEME = stringPreferencesKey("keyboard_theme")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val AUTO_CACHE_CLEAR = booleanPreferencesKey("auto_cache_clear")
        val SOUND = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val HAPTIC = booleanPreferencesKey("haptic_enabled")
        val NUMBER_ROW = booleanPreferencesKey("number_row")
        val LANGUAGE = stringPreferencesKey("language")
        val ONBOARDING = booleanPreferencesKey("onboarding_completed")
        val ENGLISH_LAYOUT = stringPreferencesKey("english_layout")
        val ARABIC_LAYOUT = stringPreferencesKey("arabic_layout")
        val STYLE = stringPreferencesKey("key_style")
        val SIZE = stringPreferencesKey("key_size")
        val ONE_HAND = stringPreferencesKey("one_hand")
        val SUGGESTIONS = booleanPreferencesKey("suggestions")
        val KEY_PREVIEW = booleanPreferencesKey("key_preview")
        val AUTO_CAPITALIZE = booleanPreferencesKey("auto_capitalize")
        val DOUBLE_SPACE = booleanPreferencesKey("double_space_period")
        val CLIPBOARD = booleanPreferencesKey("clipboard_enabled")
        val ARABIC_DIGITS = booleanPreferencesKey("arabic_digits")
        val SWIPE_TYPING = booleanPreferencesKey("swipe_typing")
        val AUTO_CORRECT = booleanPreferencesKey("auto_correct")
        val PROTECT_LEARNED = booleanPreferencesKey("protect_learned_words")
        val PROTECT_NAMES = booleanPreferencesKey("protect_names")
        val AC_LEVEL = stringPreferencesKey("auto_correct_level")
        val AC_ARABIC = booleanPreferencesKey("auto_correct_arabic")
        val AC_LATIN = booleanPreferencesKey("auto_correct_latin")
        val AC_MIN_LEN = intPreferencesKey("auto_correct_min_len")
        val AC_PUNCT = booleanPreferencesKey("auto_correct_punct")
        val LEARN_WORDS = booleanPreferencesKey("learn_words_enabled")
        val LEARN_SPEED = stringPreferencesKey("learn_speed")
        val LEARN_NEXT = booleanPreferencesKey("learn_next_words")
        val AUTO_SENTENCE_FIX = booleanPreferencesKey("auto_sentence_fix")
        val AUTO_COMPLETE = booleanPreferencesKey("auto_complete")
        val SMART_WRITING = booleanPreferencesKey("smart_writing")
        val AUTO_PAIRS = booleanPreferencesKey("auto_pairs")
        val SMART_PUNCTUATION = booleanPreferencesKey("smart_punctuation")
        val LAYOUT_VARIANTS = stringPreferencesKey("layout_variants")
        val EMOJI_FAVORITES = stringPreferencesKey("emoji_favorites")
        val EMOJI_TONES = stringPreferencesKey("emoji_tones")
        val MATH_RESULTS = booleanPreferencesKey("math_results")
        val GLOBE_OFFSET = floatPreferencesKey("globe_offset_dp")
        val HIDE_BUTTON = stringPreferencesKey("hide_button_mode")
        val BOTTOM_RAISE = floatPreferencesKey("bottom_raise_dp")
        val BOTTOM_MANUAL = booleanPreferencesKey("bottom_manual_pos")
        val AUTO_FIT = booleanPreferencesKey("auto_fit")
        val GLOBE_DX = floatPreferencesKey("globe_dx_dp")
        val GLOBE_DY = floatPreferencesKey("globe_dy_dp")
        val HIDE_DX = floatPreferencesKey("hide_dx_dp")
        val HIDE_DY = floatPreferencesKey("hide_dy_dp")
        val RECENT_EMOJIS = stringPreferencesKey("recent_emojis")
        val NEXT_WORD = booleanPreferencesKey("next_word")
        val SPELL_CHECK = booleanPreferencesKey("spell_check")
        val SUGGEST_EMOJIS = booleanPreferencesKey("suggest_emojis")
        val TEXT_SHORTCUTS = booleanPreferencesKey("text_shortcuts_enabled")
        val HOLD_DELAY = stringPreferencesKey("hold_delay")
        val BACKSPACE_SPEED = stringPreferencesKey("backspace_speed")
        val SPACE_ACTION = stringPreferencesKey("space_bar_action")
        val KEEP_SYMBOLS = booleanPreferencesKey("keep_symbol_panel")
        val KEY_SPACING = stringPreferencesKey("key_spacing")
        val NUM_KEY_TARGET = stringPreferencesKey("num_key_target")
        val TOOLBAR_ITEMS = stringPreferencesKey("toolbar_items")
        val ENABLED_LANGUAGES = stringPreferencesKey("enabled_languages")
        val KEYBOARD_SCALE = floatPreferencesKey("keyboard_scale")
        val THEME_DEPTH = intPreferencesKey("theme_depth")
        val THEME_KEY_TONE = intPreferencesKey("theme_key_tone")
        val THEME_HUE = intPreferencesKey("theme_hue")
        val THEME_TINT = intPreferencesKey("theme_tint")
        val ANIMATION_SPEED = stringPreferencesKey("animation_speed")
        val TRANSLATE_TARGET = stringPreferencesKey("translate_target")
        val TRANSLATE_RECENTS = stringPreferencesKey("translate_recents")
        val TOOLBAR_TRANSLATE_SEEN = booleanPreferencesKey("toolbar_translate_seen")
        val TRANSLATE_CONSENT = booleanPreferencesKey("translate_consent")
        val TOOLBAR_VOICE_SEEN = booleanPreferencesKey("toolbar_voice_seen")
        val HIDE_APP_ICON = booleanPreferencesKey("hide_app_icon")
    }

    val settings: Flow<SemoSettings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            SemoSettings(
                themeMode = p[Keys.THEME_MODE].toEnumOr(ThemeMode.SYSTEM),
                keyboardTheme = p[Keys.KEYBOARD_THEME].toEnumOr(KeyboardTheme.IOS),
                themeTweaks = ThemeTweaks(
                    depth = (p[Keys.THEME_DEPTH] ?: 0).coerceIn(-100, 100),
                    keyTone = (p[Keys.THEME_KEY_TONE] ?: 0).coerceIn(-100, 100),
                    hue = (p[Keys.THEME_HUE] ?: -1).coerceIn(-1, 359),
                    tint = (p[Keys.THEME_TINT] ?: 0).coerceIn(0, 100)
                ),
                appLanguage = p[Keys.APP_LANGUAGE].toEnumOr(AppLanguage.SYSTEM),
                autoCacheClear = p[Keys.AUTO_CACHE_CLEAR] ?: true,
                soundEnabled = p[Keys.SOUND] ?: true,
                soundVolume = (p[Keys.SOUND_VOLUME] ?: 0.5f).coerceIn(0f, 1f),
                hapticEnabled = p[Keys.HAPTIC] ?: true,
                numberRow = p[Keys.NUMBER_ROW] ?: false,
                language = p[Keys.LANGUAGE].toEnumOr(KeyboardLanguage.ENGLISH),
                onboardingCompleted = p[Keys.ONBOARDING] ?: false,
                englishLayout = p[Keys.ENGLISH_LAYOUT].toEnumOr(EnglishLayout.QWERTY),
                arabicLayout = p[Keys.ARABIC_LAYOUT].toEnumOr(ArabicLayout.STANDARD),
                style = p[Keys.STYLE].toEnumOr(KeyboardStyle.IOS18),
                size = p[Keys.SIZE].toEnumOr(KeyboardSize.MEDIUM),
                keySpacing = p[Keys.KEY_SPACING].toEnumOr(KeySpacing.NORMAL),
                numKeyTarget = p[Keys.NUM_KEY_TARGET].toEnumOr(NumKeyTarget.SYMBOLS),
                toolbarItems = decodeToolbar(p[Keys.TOOLBAR_ITEMS], p[Keys.TOOLBAR_TRANSLATE_SEEN] ?: false, p[Keys.TOOLBAR_VOICE_SEEN] ?: false),
                oneHand = p[Keys.ONE_HAND].toEnumOr(OneHandMode.OFF),
                suggestionsEnabled = p[Keys.SUGGESTIONS] ?: true,
                keyPreview = p[Keys.KEY_PREVIEW] ?: true,
                autoCapitalize = p[Keys.AUTO_CAPITALIZE] ?: true,
                doubleSpacePeriod = p[Keys.DOUBLE_SPACE] ?: true,
                clipboardEnabled = p[Keys.CLIPBOARD] ?: true,
                arabicDigits = p[Keys.ARABIC_DIGITS] ?: false,
                swipeTyping = p[Keys.SWIPE_TYPING] ?: true,
                autoCorrect = p[Keys.AUTO_CORRECT] ?: true,
                protectLearnedWords = p[Keys.PROTECT_LEARNED] ?: true,
                protectNames = p[Keys.PROTECT_NAMES] ?: true,
                autoCorrectLevel = p[Keys.AC_LEVEL].toEnumOr(AutoCorrectLevel.BALANCED),
                autoCorrectArabic = p[Keys.AC_ARABIC] ?: true,
                autoCorrectLatin = p[Keys.AC_LATIN] ?: true,
                autoCorrectMinLength = (p[Keys.AC_MIN_LEN] ?: 3).coerceIn(2, 6),
                correctOnPunctuation = p[Keys.AC_PUNCT] ?: true,
                learnWordsEnabled = p[Keys.LEARN_WORDS] ?: true,
                learnSpeed = p[Keys.LEARN_SPEED].toEnumOr(LearnSpeed.NORMAL),
                learnNextWords = p[Keys.LEARN_NEXT] ?: true,
                autoSentenceFix = p[Keys.AUTO_SENTENCE_FIX] ?: true,
                autoComplete = p[Keys.AUTO_COMPLETE] ?: true,
                smartWriting = p[Keys.SMART_WRITING] ?: true,
                autoPairs = p[Keys.AUTO_PAIRS] ?: false,
                smartPunctuation = p[Keys.SMART_PUNCTUATION] ?: true,
                layoutVariants = decodeVariants(p[Keys.LAYOUT_VARIANTS]),
                emojiFavorites = p[Keys.EMOJI_FAVORITES].orEmpty().split(' ').filter { it.isNotEmpty() },
                emojiTones = decodeTones(p[Keys.EMOJI_TONES]),
                mathResults = p[Keys.MATH_RESULTS] ?: true,
                globeOffsetDp = (p[Keys.GLOBE_OFFSET] ?: 0f).coerceIn(-16f, 16f),
                hideButtonMode = p[Keys.HIDE_BUTTON].toEnumOr(HideButtonMode.ARROW),
                bottomRaiseDp = (p[Keys.BOTTOM_RAISE] ?: 0f).coerceIn(0f, 40f),
                manualBottomPos = p[Keys.BOTTOM_MANUAL] ?: false,
                autoFit = p[Keys.AUTO_FIT] ?: true,
                globeDx = (p[Keys.GLOBE_DX] ?: 0f).coerceIn(0f, 40f),
                globeDy = (p[Keys.GLOBE_DY] ?: 0f).coerceIn(0f, 24f),
                hideDx = (p[Keys.HIDE_DX] ?: 0f).coerceIn(0f, 40f),
                hideDy = (p[Keys.HIDE_DY] ?: 0f).coerceIn(0f, 24f),
                nextWord = p[Keys.NEXT_WORD] ?: true,
                spellCheck = p[Keys.SPELL_CHECK] ?: true,
                suggestEmojis = p[Keys.SUGGEST_EMOJIS] ?: true,
                textShortcuts = p[Keys.TEXT_SHORTCUTS] ?: true,
                holdDelay = p[Keys.HOLD_DELAY].toEnumOr(HoldDelay.MEDIUM),
                backspaceSpeed = p[Keys.BACKSPACE_SPEED].toEnumOr(BackspaceSpeed.NORMAL),
                spaceBarAction = p[Keys.SPACE_ACTION].toEnumOr(SpaceBarAction.CURSOR),
                keepSymbolPanel = p[Keys.KEEP_SYMBOLS] ?: true,
                recentEmojis = p[Keys.RECENT_EMOJIS].orEmpty().split(' ').filter { it.isNotEmpty() },
                enabledLanguages = decodeLanguages(p[Keys.ENABLED_LANGUAGES]),
                keyboardScale = (p[Keys.KEYBOARD_SCALE] ?: 1f).coerceIn(0.8f, 1.3f),
                animationSpeed = p[Keys.ANIMATION_SPEED].toEnumOr(if (lowEnd) AnimationSpeed.FAST else AnimationSpeed.NORMAL),
                translateTarget = p[Keys.TRANSLATE_TARGET] ?: TranslateLanguages.defaultTarget(),
                translateRecents = p[Keys.TRANSLATE_RECENTS]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
                hideAppIcon = p[Keys.HIDE_APP_ICON] ?: false
            )
        }
        .distinctUntilChanged()

    suspend fun setThemeMode(mode: ThemeMode) { store.edit { it[Keys.THEME_MODE] = mode.name } }
    suspend fun setHideAppIcon(v: Boolean) {
        store.edit { it[Keys.HIDE_APP_ICON] = v }
        com.semo.keyboard.util.AppIconVisibility.setIconVisible(appCtx, !v)
    }

    suspend fun syncAppIcon() {
        val hide = store.data.first()[Keys.HIDE_APP_ICON] ?: false
        com.semo.keyboard.util.AppIconVisibility.setIconVisible(appCtx, !hide)
    }
    suspend fun translateConsentGiven(): Boolean = store.data.first()[Keys.TRANSLATE_CONSENT] ?: false
    suspend fun setTranslateConsent(v: Boolean) { store.edit { it[Keys.TRANSLATE_CONSENT] = v } }
    suspend fun setAppLanguage(language: AppLanguage) { store.edit { it[Keys.APP_LANGUAGE] = language.name } }
    suspend fun setAutoCacheClear(v: Boolean) { store.edit { it[Keys.AUTO_CACHE_CLEAR] = v } }
    suspend fun setKeyboardTheme(theme: KeyboardTheme) { store.edit { it[Keys.KEYBOARD_THEME] = theme.name } }
    suspend fun setThemeTweaks(v: ThemeTweaks) {
        store.edit {
            it[Keys.THEME_DEPTH] = v.depth.coerceIn(-100, 100)
            it[Keys.THEME_KEY_TONE] = v.keyTone.coerceIn(-100, 100)
            it[Keys.THEME_HUE] = v.hue.coerceIn(-1, 359)
            it[Keys.THEME_TINT] = v.tint.coerceIn(0, 100)
        }
    }
    suspend fun setSoundEnabled(v: Boolean) { store.edit { it[Keys.SOUND] = v } }
    suspend fun setSoundVolume(v: Float) { store.edit { it[Keys.SOUND_VOLUME] = v.coerceIn(0f, 1f) } }
    suspend fun setHapticEnabled(v: Boolean) { store.edit { it[Keys.HAPTIC] = v } }
    suspend fun setNumberRow(v: Boolean) { store.edit { it[Keys.NUMBER_ROW] = v } }
    suspend fun setLanguage(l: KeyboardLanguage) { store.edit { it[Keys.LANGUAGE] = l.name } }
    suspend fun setOnboardingCompleted(v: Boolean) { store.edit { it[Keys.ONBOARDING] = v } }
    suspend fun setEnglishLayout(v: EnglishLayout) { store.edit { it[Keys.ENGLISH_LAYOUT] = v.name } }
    suspend fun setArabicLayout(v: ArabicLayout) { store.edit { it[Keys.ARABIC_LAYOUT] = v.name } }
    suspend fun setSize(v: KeyboardSize) { store.edit { it[Keys.SIZE] = v.name } }
    suspend fun setKeySpacing(v: KeySpacing) { store.edit { it[Keys.KEY_SPACING] = v.name } }
    suspend fun setNumKeyTarget(v: NumKeyTarget) { store.edit { it[Keys.NUM_KEY_TARGET] = v.name } }
    suspend fun setToolbarItems(v: List<ToolbarItem>) {
        store.edit {
            it[Keys.TOOLBAR_ITEMS] = v.joinToString(",") { item -> item.name }
            it[Keys.TOOLBAR_TRANSLATE_SEEN] = true
            it[Keys.TOOLBAR_VOICE_SEEN] = true
        }
    }
    suspend fun setTranslateTarget(code: String) {
        store.edit {
            it[Keys.TRANSLATE_TARGET] = code
            val old = it[Keys.TRANSLATE_RECENTS]?.split(',')?.filter { c -> c.isNotBlank() && c != code } ?: emptyList()
            it[Keys.TRANSLATE_RECENTS] = (listOf(code) + old).take(6).joinToString(",")
        }
    }
    suspend fun setOneHand(v: OneHandMode) { store.edit { it[Keys.ONE_HAND] = v.name } }
    suspend fun setSuggestionsEnabled(v: Boolean) { store.edit { it[Keys.SUGGESTIONS] = v } }
    suspend fun setKeyPreview(v: Boolean) { store.edit { it[Keys.KEY_PREVIEW] = v } }
    suspend fun setAutoCapitalize(v: Boolean) { store.edit { it[Keys.AUTO_CAPITALIZE] = v } }
    suspend fun setDoubleSpacePeriod(v: Boolean) { store.edit { it[Keys.DOUBLE_SPACE] = v } }
    suspend fun setClipboardEnabled(v: Boolean) { store.edit { it[Keys.CLIPBOARD] = v } }
    suspend fun setArabicDigits(v: Boolean) { store.edit { it[Keys.ARABIC_DIGITS] = v } }
    suspend fun setSwipeTyping(v: Boolean) { store.edit { it[Keys.SWIPE_TYPING] = v } }
    suspend fun setAutoCorrect(v: Boolean) { store.edit { it[Keys.AUTO_CORRECT] = v } }
    suspend fun setProtectLearned(v: Boolean) { store.edit { it[Keys.PROTECT_LEARNED] = v } }
    suspend fun setProtectNames(v: Boolean) { store.edit { it[Keys.PROTECT_NAMES] = v } }
    suspend fun setAutoCorrectLevel(v: AutoCorrectLevel) { store.edit { it[Keys.AC_LEVEL] = v.name } }
    suspend fun setAutoCorrectArabic(v: Boolean) { store.edit { it[Keys.AC_ARABIC] = v } }
    suspend fun setAutoCorrectLatin(v: Boolean) { store.edit { it[Keys.AC_LATIN] = v } }
    suspend fun setAutoCorrectMinLength(v: Int) { store.edit { it[Keys.AC_MIN_LEN] = v.coerceIn(2, 6) } }
    suspend fun setCorrectOnPunctuation(v: Boolean) { store.edit { it[Keys.AC_PUNCT] = v } }
    suspend fun setLearnWords(v: Boolean) { store.edit { it[Keys.LEARN_WORDS] = v } }
    suspend fun setLearnSpeed(v: LearnSpeed) { store.edit { it[Keys.LEARN_SPEED] = v.name } }
    suspend fun setLearnNextWords(v: Boolean) { store.edit { it[Keys.LEARN_NEXT] = v } }
    suspend fun setAutoSentenceFix(v: Boolean) { store.edit { it[Keys.AUTO_SENTENCE_FIX] = v } }
    suspend fun setAutoComplete(v: Boolean) { store.edit { it[Keys.AUTO_COMPLETE] = v } }
    suspend fun setSmartWriting(v: Boolean) { store.edit { it[Keys.SMART_WRITING] = v } }
    suspend fun setAutoPairs(v: Boolean) { store.edit { it[Keys.AUTO_PAIRS] = v } }
    suspend fun setSmartPunctuation(v: Boolean) { store.edit { it[Keys.SMART_PUNCTUATION] = v } }
    suspend fun setEmojiFavorites(list: List<String>) { store.edit { it[Keys.EMOJI_FAVORITES] = list.joinToString(" ") } }
    suspend fun setEmojiTone(base: String, variant: String) {
        store.edit {
            val map = decodeTones(it[Keys.EMOJI_TONES]) + (base to variant)
            it[Keys.EMOJI_TONES] = map.entries.joinToString(" ") { e -> e.key + "=" + e.value }
        }
    }
    suspend fun setLayoutVariant(code: String, id: String) {
        store.edit {
            val map = decodeVariants(it[Keys.LAYOUT_VARIANTS]) + (code to id)
            it[Keys.LAYOUT_VARIANTS] = map.entries.joinToString(";") { e -> e.key + "=" + e.value }
        }
    }
    suspend fun setMathResults(v: Boolean) { store.edit { it[Keys.MATH_RESULTS] = v } }
    suspend fun setGlobeOffset(v: Float) { store.edit { it[Keys.GLOBE_OFFSET] = v.coerceIn(-16f, 16f) } }
    suspend fun setHideButtonMode(v: HideButtonMode) { store.edit { it[Keys.HIDE_BUTTON] = v.name } }
    suspend fun setManualBottomPos(v: Boolean) { store.edit { it[Keys.BOTTOM_MANUAL] = v } }
    suspend fun setAutoFit(v: Boolean) { store.edit { it[Keys.AUTO_FIT] = v } }

    suspend fun setBottomPositions(globeDx: Float, globeDy: Float, hideDx: Float, hideDy: Float) {
        store.edit {
            it[Keys.GLOBE_DX] = globeDx.coerceIn(0f, 40f)
            it[Keys.GLOBE_DY] = globeDy.coerceIn(0f, 24f)
            it[Keys.HIDE_DX] = hideDx.coerceIn(0f, 40f)
            it[Keys.HIDE_DY] = hideDy.coerceIn(0f, 24f)
        }
    }

    suspend fun setBottomRaise(v: Float) { store.edit { it[Keys.BOTTOM_RAISE] = v.coerceIn(0f, 40f) } }
    suspend fun setRecentEmojis(list: List<String>) { store.edit { it[Keys.RECENT_EMOJIS] = list.joinToString(" ") } }
    suspend fun setNextWord(v: Boolean) { store.edit { it[Keys.NEXT_WORD] = v } }
    suspend fun setSpellCheck(v: Boolean) { store.edit { it[Keys.SPELL_CHECK] = v } }
    suspend fun setSuggestEmojis(v: Boolean) { store.edit { it[Keys.SUGGEST_EMOJIS] = v } }
    suspend fun setTextShortcuts(v: Boolean) { store.edit { it[Keys.TEXT_SHORTCUTS] = v } }
    suspend fun setHoldDelay(v: HoldDelay) { store.edit { it[Keys.HOLD_DELAY] = v.name } }
    suspend fun setBackspaceSpeed(v: BackspaceSpeed) { store.edit { it[Keys.BACKSPACE_SPEED] = v.name } }
    suspend fun setSpaceBarAction(v: SpaceBarAction) { store.edit { it[Keys.SPACE_ACTION] = v.name } }
    suspend fun setKeepSymbolPanel(v: Boolean) { store.edit { it[Keys.KEEP_SYMBOLS] = v } }
    suspend fun setKeyboardScale(v: Float) { store.edit { it[Keys.KEYBOARD_SCALE] = v.coerceIn(0.8f, 1.3f) } }
    suspend fun setAnimationSpeed(v: AnimationSpeed) { store.edit { it[Keys.ANIMATION_SPEED] = v.name } }

    suspend fun setEnabledLanguages(v: List<KeyboardLanguage>) {
        val list = v.distinct().ifEmpty { listOf(KeyboardLanguage.ENGLISH) }
        store.edit { p ->
            p[Keys.ENABLED_LANGUAGES] = list.joinToString(",") { it.name }

            val current = p[Keys.LANGUAGE].toEnumOr(KeyboardLanguage.ENGLISH)
            if (current !in list) p[Keys.LANGUAGE] = list.first().name
        }
    }

    suspend fun resetToDefaults() {
        store.edit { p ->
            val onboarding = p[Keys.ONBOARDING]
            val language = p[Keys.LANGUAGE]
            val recent = p[Keys.RECENT_EMOJIS]
            val appLanguage = p[Keys.APP_LANGUAGE]
            val keep = KEEP_ON_RESET.mapNotNull { name -> p.asMap().entries.firstOrNull { it.key.name == name }?.let { it.key to it.value } }
            p.clear()
            for ((k, v) in keep) {
                @Suppress("UNCHECKED_CAST")
                p[k as Preferences.Key<Any>] = v
            }
            if (appLanguage != null) p[Keys.APP_LANGUAGE] = appLanguage
            if (onboarding != null) p[Keys.ONBOARDING] = onboarding
            if (language != null) p[Keys.LANGUAGE] = language
            if (recent != null) p[Keys.RECENT_EMOJIS] = recent
        }
    }

    private companion object {
        val KEEP_ON_RESET = setOf(
            "learned_words", "learned_bigrams", "ignored_corrections", "learned_fixes", "learn_candidates", "rank_choices", "rank_profiles", "blocked_words", "text_shortcuts", "clipboard_items", "last_cache_clear"
        )
    }
}
