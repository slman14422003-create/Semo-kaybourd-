package com.semo.keyboard.domain.model

import androidx.compose.runtime.Immutable

sealed class KeyAction {
    data class Character(val char: String) : KeyAction()
    data object Shift : KeyAction()
    data object Backspace : KeyAction()
    data object Space : KeyAction()
    data object Enter : KeyAction()
    data object SwitchToSymbols : KeyAction()
    data object SwitchToSymbols2 : KeyAction()
    data object SwitchToSymbols3 : KeyAction()
    data object SwitchToLetters : KeyAction()
    data object SwitchToNumbers : KeyAction()
    data object SwitchToNumpad : KeyAction()
    data object SwitchLanguage : KeyAction()
    data object Emoji : KeyAction()
    data object Globe : KeyAction()
    data object Mic : KeyAction()
    data object HideKeyboard : KeyAction()
    data object None : KeyAction()
}

@Immutable
data class KeyDefinition(
    val label: String,
    val action: KeyAction,
    val weight: Float = 1f,
    val isAccent: Boolean = false,
    val longPressChars: List<String> = emptyList(),
    val textOnly: Boolean = false,
    val isSpacer: Boolean = false,
    val longPressAction: KeyAction? = null,
    val plain: Boolean = false,
    val badge: String = "",
    val ringOnly: Boolean = false,
    val special: Boolean = false
) {
    companion object {
        fun spacer(weight: Float) = KeyDefinition("", KeyAction.None, weight, isSpacer = true)
    }
}

enum class ShiftState { OFF, ON, LOCKED }
enum class KeyboardPage { LETTERS, SYMBOLS_1, SYMBOLS_2, SYMBOLS_3, NUMPAD, EMOJI, CLIPBOARD, EDIT, CALC, TRANSLATE }
enum class Script { LATIN, ARABIC, CYRILLIC }

enum class KeyboardLanguage(
    val code: String,
    val tatoeba: String,
    val nativeName: String,
    val badge: String,
    val script: Script,
    val spaceLabel: String,
    val returnLabel: String
) {
    ENGLISH("en", "eng", "English", "EN", Script.LATIN, "space", "return"),
    ARABIC("ar", "ara", "العربية", "ع", Script.ARABIC, "مسافة", "إدخال"),
    FRENCH("fr", "fra", "Français", "FR", Script.LATIN, "espace", "retour"),
    SPANISH("es", "spa", "Español", "ES", Script.LATIN, "espacio", "intro"),
    GERMAN("de", "deu", "Deutsch", "DE", Script.LATIN, "Leerzeichen", "Return"),
    TURKISH("tr", "tur", "Türkçe", "TR", Script.LATIN, "boşluk", "return"),
    RUSSIAN("ru", "rus", "Русский", "RU", Script.CYRILLIC, "пробел", "ввод"),
    PERSIAN("fa", "pes", "فارسی", "فا", Script.ARABIC, "فاصله", "ورود"),
    PORTUGUESE("pt", "por", "Português", "PT", Script.LATIN, "espaço", "retorno"),
    ITALIAN("it", "ita", "Italiano", "IT", Script.LATIN, "spazio", "invio"),
    INDONESIAN("id", "ind", "Indonesia", "ID", Script.LATIN, "spasi", "return"),
    DUTCH("nl", "nld", "Nederlands", "NL", Script.LATIN, "spatie", "return"),
    POLISH("pl", "pol", "Polski", "PL", Script.LATIN, "spacja", "enter"),
    UKRAINIAN("uk", "ukr", "Українська", "UK", Script.CYRILLIC, "пробіл", "ввід"),
    CZECH("cs", "ces", "Čeština", "CS", Script.LATIN, "mezera", "enter"),
    ROMANIAN("ro", "ron", "Română", "RO", Script.LATIN, "spațiu", "enter"),
    SWEDISH("sv", "swe", "Svenska", "SV", Script.LATIN, "mellanslag", "retur"),
    DANISH("da", "dan", "Dansk", "DA", Script.LATIN, "mellemrum", "retur"),
    NORWEGIAN("no", "nob", "Norsk", "NO", Script.LATIN, "mellomrom", "retur"),
    FINNISH("fi", "fin", "Suomi", "FI", Script.LATIN, "välilyönti", "enter"),
    HUNGARIAN("hu", "hun", "Magyar", "HU", Script.LATIN, "szóköz", "enter"),
    CATALAN("ca", "cat", "Català", "CA", Script.LATIN, "espai", "retorn");

    val builtIn: Boolean get() = this == ENGLISH || this == ARABIC

    val rtl: Boolean get() = script == Script.ARABIC

    val cased: Boolean get() = script != Script.ARABIC
}
enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class EnglishLayout { QWERTY, AZERTY, QWERTZ, DVORAK, COLEMAK }

enum class ArabicLayout { STANDARD, ALPHABETIC, QWERTY, GBOARD }

enum class FieldKind { TEXT, EMAIL, URL }

enum class KeyboardStyle { IOS18 }

enum class AppLanguage { SYSTEM, ARABIC, ENGLISH }

enum class AutoCorrectLevel { LIGHT, BALANCED, STRONG }

enum class LearnSpeed { CAREFUL, NORMAL, FAST }

enum class BlurPreset { CUSTOM, CLEAR, THIN, REGULAR, THICK }

enum class BlurTintMode { AUTO, ACCENT, LIGHTEN, DARKEN }

enum class BlurSource { WINDOW, IMAGE }

enum class BlurHighlight { WHITE, ACCENT, AUTO }

enum class KeyboardTheme { IOS, IOS27, MIDNIGHT, OCEAN, FOREST, ROSE, SUNSET, LAVENDER, GRAPHITE, MINT, GLASS }

enum class KeyboardSize { SMALL, MEDIUM, LARGE }

enum class KeySpacing(val horizontal: Float, val vertical: Float) {
    TIGHT(0.7f, 0.8f),
    NORMAL(1f, 1f),
    WIDE(1.35f, 1.15f)
}

enum class ToolbarItem { EMOJI, CLIPBOARD, NUMPAD, CALC, CURSOR, ONEHAND, SETTINGS, TRANSLATE, VOICE }

enum class NumKeyTarget { NUMPAD, SYMBOLS }

enum class OneHandMode { OFF, LEFT, RIGHT }

enum class HideButtonMode { RING, ARROW, OFF }

enum class HoldDelay(val millis: Long) { SHORT(200L), MEDIUM(300L), LONG(500L) }

enum class BackspaceSpeed(val firstDelay: Long, val slowRepeat: Long, val fastRepeat: Long) {
    SLOW(500L, 85L, 55L),
    NORMAL(400L, 55L, 32L),
    FAST(300L, 38L, 22L)
}

enum class SpaceBarAction { CURSOR, SWITCH_LANGUAGE, NONE }

enum class AnimationSpeed(val multiplier: Float, val label: String) {
    OFF(0f, "إيقاف"),
    FAST(0.55f, "سريعة"),
    NORMAL(1f, "عادية"),
    SLOW(1.7f, "بطيئة")
}

data class TextShortcut(val abbr: String, val expansion: String)

enum class EditAction { SELECT_ALL, CUT, COPY, PASTE, LEFT, RIGHT, UP, DOWN, HOME, END, UNDO, REDO }

enum class EnterKind { RETURN, SEARCH, SEND, GO, DONE, NEXT }

@Immutable
data class ClipItem(val text: String, val pinned: Boolean)

@Immutable
data class ClipEdit(val key: String, val text: String)

const val CLIP_IMAGE_PREFIX = "\u0002img|"

fun clipImageKey(fileName: String, mime: String): String = "$CLIP_IMAGE_PREFIX$fileName|$mime"
fun String.isClipImage(): Boolean = startsWith(CLIP_IMAGE_PREFIX)
fun String.clipImageName(): String = removePrefix(CLIP_IMAGE_PREFIX).substringBefore('|')
fun String.clipImageMime(): String = removePrefix(CLIP_IMAGE_PREFIX).substringAfter('|', "image/png")
val ClipItem.isImage: Boolean get() = text.isClipImage()

const val CLIP_LONG_PREFIX = "\u0003txt|"

fun clipLongKey(fileName: String, length: Int, preview: String): String = "$CLIP_LONG_PREFIX$fileName|$length|$preview"
fun String.isClipLong(): Boolean = startsWith(CLIP_LONG_PREFIX)
fun String.clipLongName(): String = removePrefix(CLIP_LONG_PREFIX).substringBefore('|')
fun String.clipLongLength(): Int = removePrefix(CLIP_LONG_PREFIX).substringAfter('|', "").substringBefore('|').toIntOrNull() ?: 0
fun String.clipLongPreview(): String = removePrefix(CLIP_LONG_PREFIX).substringAfter('|', "").substringAfter('|', "")
val ClipItem.isLongText: Boolean get() = text.isClipLong()

const val CLIP_FILE_PREFIX = "\u0004file|"

fun clipFileKey(fileName: String, mime: String, size: Long, label: String): String =
    "$CLIP_FILE_PREFIX$fileName|${mime.replace('|', ' ')}|$size|${label.replace('|', ' ')}"

fun String.isClipFile(): Boolean = startsWith(CLIP_FILE_PREFIX)
private fun String.clipFileParts(): List<String> = removePrefix(CLIP_FILE_PREFIX).split('|', limit = 4)
fun String.clipFileName(): String = clipFileParts().getOrElse(0) { "" }
fun String.clipFileMime(): String = clipFileParts().getOrElse(1) { "application/octet-stream" }
fun String.clipFileSize(): Long = clipFileParts().getOrElse(2) { "0" }.toLongOrNull() ?: 0L
fun String.clipFileLabel(): String = clipFileParts().getOrElse(3) { "" }
val ClipItem.isFile: Boolean get() = text.isClipFile()

enum class ClipNotice { TOO_LARGE, EXPIRED, STORAGE_FULL }

fun String.clipDisplayText(): String = when {
    isClipLong() -> clipLongPreview()
    isClipFile() -> clipFileLabel()
    else -> this
}

@Immutable
data class MathResult(val expression: String, val value: String)

data class SemoSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.5f,
    val hapticEnabled: Boolean = true,
    val numberRow: Boolean = false,
    val language: KeyboardLanguage = KeyboardLanguage.ENGLISH,
    val onboardingCompleted: Boolean = false,
    val englishLayout: EnglishLayout = EnglishLayout.QWERTY,
    val arabicLayout: ArabicLayout = ArabicLayout.STANDARD,
    val style: KeyboardStyle = KeyboardStyle.IOS18,
    val size: KeyboardSize = KeyboardSize.MEDIUM,
    val keySpacing: KeySpacing = KeySpacing.NORMAL,
    val numKeyTarget: NumKeyTarget = NumKeyTarget.SYMBOLS,
    val toolbarItems: List<ToolbarItem> = ToolbarItem.entries.toList(),
    val oneHand: OneHandMode = OneHandMode.OFF,
    val suggestionsEnabled: Boolean = true,
    val keyPreview: Boolean = true,
    val autoCapitalize: Boolean = true,
    val doubleSpacePeriod: Boolean = true,
    val clipboardEnabled: Boolean = true,
    val arabicDigits: Boolean = false,
    val swipeTyping: Boolean = true,
    val autoCorrect: Boolean = true,
    val autoSentenceFix: Boolean = true,
    val autoComplete: Boolean = true,
    val protectLearnedWords: Boolean = true,
    val protectNames: Boolean = true,
    val autoCorrectLevel: AutoCorrectLevel = AutoCorrectLevel.BALANCED,
    val autoCorrectArabic: Boolean = true,
    val autoCorrectLatin: Boolean = true,
    val autoCorrectMinLength: Int = 3,
    val correctOnPunctuation: Boolean = true,
    val learnWordsEnabled: Boolean = true,
    val learnSpeed: LearnSpeed = LearnSpeed.NORMAL,
    val learnNextWords: Boolean = true,
    val blurEnabled: Boolean = false,
    val blurPreset: BlurPreset = BlurPreset.REGULAR,
    val blurRadius: Int = 40,
    val blurTint: Float = 0.55f,
    val blurTintMode: BlurTintMode = BlurTintMode.AUTO,
    val blurKeys: Boolean = true,
    val blurBorder: Float = 0.5f,
    val blurSheen: Float = 0.3f,
    val blurFallbackSolid: Boolean = true,
    val blurSource: BlurSource = BlurSource.WINDOW,
    val blurImageStamp: Long = 0L,
    val blurImageRadius: Int = 20,
    val blurImageDim: Float = 0.1f,
    val blurImageSaturation: Float = 1.2f,
    val blurHighlight: BlurHighlight = BlurHighlight.WHITE,
    val blurEdgeWidth: Float = 1f,
    val smartWriting: Boolean = true,
    val autoPairs: Boolean = false,
    val smartPunctuation: Boolean = true,
    val layoutVariants: Map<String, String> = emptyMap(),
    val emojiFavorites: List<String> = emptyList(),
    val emojiTones: Map<String, String> = emptyMap(),
    val mathResults: Boolean = true,
    val globeOffsetDp: Float = 0f,
    val hideButtonMode: HideButtonMode = HideButtonMode.ARROW,
    val bottomRaiseDp: Float = 0f,
    val manualBottomPos: Boolean = false,
    val autoFit: Boolean = true,
    val globeDx: Float = 0f,
    val globeDy: Float = 0f,
    val hideDx: Float = 0f,
    val hideDy: Float = 0f,
    val nextWord: Boolean = true,
    val spellCheck: Boolean = true,
    val suggestEmojis: Boolean = true,
    val textShortcuts: Boolean = true,
    val holdDelay: HoldDelay = HoldDelay.MEDIUM,
    val backspaceSpeed: BackspaceSpeed = BackspaceSpeed.NORMAL,
    val spaceBarAction: SpaceBarAction = SpaceBarAction.CURSOR,
    val keepSymbolPanel: Boolean = true,
    val recentEmojis: List<String> = emptyList(),
    val enabledLanguages: List<KeyboardLanguage> = listOf(KeyboardLanguage.ENGLISH, KeyboardLanguage.ARABIC),
    val keyboardScale: Float = 1f,
    val glassOpacity: Float = 1f,
    val panelOpacity: Float = 1f,
    val animationSpeed: AnimationSpeed = AnimationSpeed.NORMAL,
    val translateTarget: String = "en",
    val translateRecents: List<String> = emptyList(),
    val keyboardTheme: KeyboardTheme = KeyboardTheme.IOS,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val autoCacheClear: Boolean = true,
    val hideAppIcon: Boolean = false
)

/** Fast-changing strip content, kept out of [KeyboardUiState] so a suggestion update does not recompose the whole keyboard. */
@Immutable
data class SuggestionUi(
    val suggestions: List<String> = emptyList(),
    val literal: String = "",
    val mathResult: MathResult? = null
)

@Immutable
data class NoticeUi(
    val freshClip: String? = null,
    val freshClipFromScreenshot: Boolean = false,
    val clipNotice: ClipNotice? = null,
    val learnedNotice: List<String>? = null,
    val pasteProgress: Float? = null
)

@Immutable
data class OverlayUi(
    val translate: TranslateUi? = null,
    val voice: VoiceUi? = null,
    val emojiSearch: EmojiSearchUi? = null,
    val clipEdit: ClipEdit? = null,
    val clipSearch: ClipSearchUi? = null
)

@Immutable
data class PanelDataUi(
    val clipItems: List<ClipItem> = emptyList(),
    val recentEmojis: List<String> = emptyList(),
    val emojiFavorites: List<String> = emptyList(),
    val emojiTones: Map<String, String> = emptyMap(),
    val translateTarget: String = "en",
    val translateRecents: List<String> = emptyList()
)

@Immutable
data class StripUi(
    val alternates: List<String> = emptyList(),
    val removedWord: String? = null,
    val toolbarOpen: Boolean = false
)

@Immutable
data class KeyboardUiState(
    val page: KeyboardPage = KeyboardPage.LETTERS,
    val shiftState: ShiftState = ShiftState.OFF,
    val language: KeyboardLanguage = KeyboardLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.5f,
    val hapticEnabled: Boolean = true,
    val numberRow: Boolean = false,
    val enterKind: EnterKind = EnterKind.RETURN,
    val fieldKind: FieldKind = FieldKind.TEXT,
    val englishLayout: EnglishLayout = EnglishLayout.QWERTY,
    val arabicLayout: ArabicLayout = ArabicLayout.STANDARD,
    val style: KeyboardStyle = KeyboardStyle.IOS18,
    val size: KeyboardSize = KeyboardSize.MEDIUM,
    val keySpacing: KeySpacing = KeySpacing.NORMAL,
    val numKeyTarget: NumKeyTarget = NumKeyTarget.SYMBOLS,
    val toolbarItems: List<ToolbarItem> = ToolbarItem.entries.toList(),
    val oneHand: OneHandMode = OneHandMode.OFF,
    val suggestionsEnabled: Boolean = true,
    val keyPreview: Boolean = true,
    val autoCapitalize: Boolean = true,
    val doubleSpacePeriod: Boolean = true,
    val clipboardEnabled: Boolean = true,
    val arabicDigits: Boolean = false,
    val swipeTyping: Boolean = true,
    val autoCorrect: Boolean = true,
    val autoSentenceFix: Boolean = true,
    val autoComplete: Boolean = true,
    val protectLearnedWords: Boolean = true,
    val protectNames: Boolean = true,
    val autoCorrectLevel: AutoCorrectLevel = AutoCorrectLevel.BALANCED,
    val autoCorrectArabic: Boolean = true,
    val autoCorrectLatin: Boolean = true,
    val autoCorrectMinLength: Int = 3,
    val correctOnPunctuation: Boolean = true,
    val learnWordsEnabled: Boolean = true,
    val learnSpeed: LearnSpeed = LearnSpeed.NORMAL,
    val learnNextWords: Boolean = true,
    val blurEnabled: Boolean = false,
    val blurPreset: BlurPreset = BlurPreset.REGULAR,
    val blurRadius: Int = 40,
    val blurTint: Float = 0.55f,
    val blurTintMode: BlurTintMode = BlurTintMode.AUTO,
    val blurKeys: Boolean = true,
    val blurBorder: Float = 0.5f,
    val blurSheen: Float = 0.3f,
    val blurFallbackSolid: Boolean = true,
    val blurSource: BlurSource = BlurSource.WINDOW,
    val blurImageStamp: Long = 0L,
    val blurImageRadius: Int = 20,
    val blurImageDim: Float = 0.1f,
    val blurImageSaturation: Float = 1.2f,
    val blurHighlight: BlurHighlight = BlurHighlight.WHITE,
    val blurEdgeWidth: Float = 1f,
    val smartWriting: Boolean = true,
    val autoPairs: Boolean = false,
    val smartPunctuation: Boolean = true,
    val layoutVariants: Map<String, String> = emptyMap(),
    val mathResults: Boolean = true,
    val globeOffsetDp: Float = 0f,
    val hideButtonMode: HideButtonMode = HideButtonMode.ARROW,
    val bottomRaiseDp: Float = 0f,
    val manualBottomPos: Boolean = false,
    val autoFit: Boolean = true,
    val globeDx: Float = 0f,
    val globeDy: Float = 0f,
    val hideDx: Float = 0f,
    val hideDy: Float = 0f,
    val nextWord: Boolean = true,
    val spellCheck: Boolean = true,
    val suggestEmojis: Boolean = true,
    val textShortcuts: Boolean = true,
    val holdDelay: HoldDelay = HoldDelay.MEDIUM,
    val backspaceSpeed: BackspaceSpeed = BackspaceSpeed.NORMAL,
    val spaceBarAction: SpaceBarAction = SpaceBarAction.CURSOR,
    val keepSymbolPanel: Boolean = true,
    val enabledLanguages: List<KeyboardLanguage> = listOf(KeyboardLanguage.ENGLISH, KeyboardLanguage.ARABIC),
    val keyboardScale: Float = 1f,
    val glassOpacity: Float = 1f,
    val panelOpacity: Float = 1f,
    val animationSpeed: AnimationSpeed = AnimationSpeed.NORMAL,
    val navButtons: Boolean = false,
    val keyboardTheme: KeyboardTheme = KeyboardTheme.IOS,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val autoCacheClear: Boolean = true,
    val ready: Boolean = false
)

@Immutable
data class TranslateUi(
    val source: String = "",
    val result: String = "",
    val detected: String = "",
    val loading: Boolean = false,
    val error: Boolean = false,
    val needsConsent: Boolean = false
)

enum class VoiceStatus { STARTING, LISTENING, PAUSED, NO_PERMISSION, UNAVAILABLE, NETWORK, FAILED }

@Immutable
data class ClipSearchUi(
    val query: String = "",
    val results: List<String> = emptyList()
)

@Immutable
data class EmojiSearchUi(
    val query: String = "",
    val results: List<String> = emptyList()
)

@Immutable
data class VoiceUi(
    val status: VoiceStatus = VoiceStatus.STARTING,
    val text: String = ""
)

class VoiceOptions(
    val bias: List<String> = emptyList(),
    val rank: ((String) -> Double)? = null,
    val cueVolume: Float = 0f
)
