package com.semo.keyboard.ui.keyboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.semo.keyboard.data.ClipboardRepository
import com.semo.keyboard.data.LearnedWordsRepository
import com.semo.keyboard.data.ShortcutsRepository
import com.semo.keyboard.data.SettingsRepository
import com.semo.keyboard.domain.logic.AutoCorrect
import com.semo.keyboard.domain.logic.BigDictionary
import com.semo.keyboard.domain.logic.NextWordModel
import com.semo.keyboard.domain.logic.NgramModel
import com.semo.keyboard.data.DictionaryManager
import com.semo.keyboard.domain.logic.EmojiSearch
import com.semo.keyboard.domain.logic.EmojiSuggestions
import com.semo.keyboard.domain.logic.MathEvaluator
import com.semo.keyboard.domain.logic.SuggestionEngine
import com.semo.keyboard.domain.logic.SwipeDecoder
import com.semo.keyboard.domain.logic.WordLists
import com.semo.keyboard.domain.logic.InputProfile
import com.semo.keyboard.domain.logic.LearnFilter
import com.semo.keyboard.domain.logic.PersonalRank
import com.semo.keyboard.domain.model.AutoCorrectLevel
import com.semo.keyboard.domain.model.LearnSpeed
import com.semo.keyboard.domain.model.ClipNotice
import com.semo.keyboard.domain.model.NoticeUi
import com.semo.keyboard.domain.model.StripUi
import com.semo.keyboard.domain.model.PanelDataUi
import com.semo.keyboard.domain.model.OverlayUi
import com.semo.keyboard.domain.model.clipFileLabel
import com.semo.keyboard.domain.model.clipFileMime
import com.semo.keyboard.domain.model.clipFileName
import com.semo.keyboard.domain.model.clipImageMime
import com.semo.keyboard.domain.model.clipImageName
import com.semo.keyboard.domain.model.clipLongPreview
import com.semo.keyboard.domain.model.isClipFile
import com.semo.keyboard.domain.model.clipDisplayText
import com.semo.keyboard.domain.model.isClipImage
import com.semo.keyboard.domain.model.isClipLong
import com.semo.keyboard.domain.model.NumKeyTarget
import com.semo.keyboard.domain.model.ClipEdit
import com.semo.keyboard.domain.model.ClipItem
import com.semo.keyboard.domain.model.EditAction
import com.semo.keyboard.domain.model.EnterKind
import com.semo.keyboard.domain.model.FieldKind
import com.semo.keyboard.domain.logic.ArabicText
import com.semo.keyboard.domain.logic.Arabizi
import com.semo.keyboard.domain.logic.SentenceRules
import com.semo.keyboard.domain.logic.LinkGuard
import com.semo.keyboard.domain.model.Script
import com.semo.keyboard.domain.model.KeyAction
import com.semo.keyboard.domain.model.KeyDefinition
import com.semo.keyboard.domain.model.KeyboardLanguage
import com.semo.keyboard.domain.model.KeyboardPage
import com.semo.keyboard.domain.model.KeyboardUiState
import com.semo.keyboard.domain.model.SuggestionUi
import com.semo.keyboard.domain.model.MathResult
import com.semo.keyboard.domain.model.OneHandMode
import com.semo.keyboard.domain.model.SemoSettings
import com.semo.keyboard.domain.model.ShiftState
import com.semo.keyboard.domain.model.TextShortcut
import com.semo.keyboard.domain.model.TranslateUi
import com.semo.keyboard.domain.model.ClipSearchUi
import com.semo.keyboard.domain.model.EmojiSearchUi
import com.semo.keyboard.domain.model.VoiceOptions
import com.semo.keyboard.domain.model.VoiceStatus
import com.semo.keyboard.domain.model.VoiceUi
import com.semo.keyboard.ime.VoiceLanguages
import com.semo.keyboard.domain.logic.TranslateEngine
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class KeyboardViewModel(
    private val settingsRepository: SettingsRepository,
    private val clipboardRepository: ClipboardRepository,
    private val learnedWordsRepository: LearnedWordsRepository,
    private val shortcutsRepository: ShortcutsRepository,
    private val hostBridge: InputBridge
) : ViewModel() {

    val calc = CalcSession()

    private val bridge: InputBridge = object : InputBridge by hostBridge {
        override fun commitText(text: String) {
            if (editing()) editSet(editText() + text) else hostBridge.commitText(text)
        }

        override fun deleteBackward() {
            if (editing()) {
                val t = editText()
                editSet(if (t.length >= 2 && t.last().isLowSurrogate() && t[t.length - 2].isHighSurrogate()) t.dropLast(2) else t.dropLast(1))
            } else hostBridge.deleteBackward()
        }

        override fun deleteSurrounding(count: Int) {
            if (editing()) editSet(editText().dropLast(count)) else hostBridge.deleteSurrounding(count)
        }

        override fun performEnter() {
            if (editing()) editSet(editText() + "\n") else hostBridge.performEnter()
        }

        override fun replaceBeforeCursor(deleteCount: Int, text: String) {
            if (editing()) editSet(editText().dropLast(deleteCount) + text) else hostBridge.replaceBeforeCursor(deleteCount, text)
        }

        override fun commitImage(fileName: String, mime: String): Boolean =
            if (editing()) false else hostBridge.commitImage(fileName, mime)

        override fun commitFile(fileName: String, mime: String, label: String): Boolean =
            if (editing()) false else hostBridge.commitFile(fileName, mime, label)

        override fun textBeforeCursor(length: Int): String =
            if (editing()) editText().takeLast(length) else hostBridge.textBeforeCursor(length)

        override fun textAfterCursor(length: Int): String =
            if (editing()) "" else hostBridge.textAfterCursor(length)

        override fun textBeforeCursorWithin(length: Int, timeoutMs: Long, skipIfSlow: Boolean): String? =
            if (editing()) editText().takeLast(length) else hostBridge.textBeforeCursorWithin(length, timeoutMs, skipIfSlow)

        override fun moveCursor(delta: Int) {
            if (!editing()) hostBridge.moveCursor(delta)
        }

        override fun moveCursorVertical(lines: Int) {
            if (!editing()) hostBridge.moveCursorVertical(lines)
        }

        override fun performEdit(action: EditAction) {
            if (!editing()) hostBridge.performEdit(action)
        }
    }

    @Volatile private var lastBefore = ""

    private val safeHandler = CoroutineExceptionHandler { _, _ -> }

    private fun launchSafe(block: suspend CoroutineScope.() -> Unit): Job =
        viewModelScope.launch(safeHandler, block = block)

    private var autoSpace = false
    private var bsRun = 0
    private var lastBsAt = 0L
    private var singleOpen = false

    private fun readBefore(length: Int): String =
        bridge.textBeforeCursorWithin(length, EDIT_READ_MS, false) ?: lastBefore.takeLast(length)

    private fun editing(): Boolean = transient.value.clipEdit != null
    private fun editText(): String = transient.value.clipEdit?.text ?: ""
    private fun editSet(text: String) {
        transient.update { st -> st.clipEdit?.let { st.copy(clipEdit = it.copy(text = text.takeLast(CLIP_EDIT_MAX))) } ?: st }
    }

    private data class LocalState(
        val page: KeyboardPage = KeyboardPage.LETTERS,
        val shift: ShiftState = ShiftState.OFF,
        val enterKind: EnterKind = EnterKind.RETURN,
        val fieldKind: FieldKind = FieldKind.TEXT,
        val alternates: List<String> = emptyList(),
        val suggestions: List<String> = emptyList(),
        val toolbarOpen: Boolean = false,
        val suggestionsAllowed: Boolean = true,
        /** false when the app asked for no personalized learning (incognito, secure chats): corrections and suggestions still work, but nothing is learned */
        val learningAllowed: Boolean = true,
        val recentEmojis: List<String> = emptyList(),
        val literal: String = "",
        val removedWord: String? = null,
        val mathResult: MathResult? = null,
        val swipeWord: String? = null,
        val swipeAlternates: List<String> = emptyList(),
        val freshClip: String? = null,
        val freshClipFromScreenshot: Boolean = false,
        val clipNotice: ClipNotice? = null,
        val learnedNotice: List<String>? = null,
        val pasteProgress: Float? = null,
        val clipEdit: ClipEdit? = null,
        val translate: TranslateUi? = null,
        val voice: VoiceUi? = null,
        val emojiSearch: EmojiSearchUi? = null,
        val clipSearch: ClipSearchUi? = null,
        val navSetting: Boolean = false,
        val navInset: Boolean = false
    )

    private data class Correction(val original: String, val fixed: String, val tail: String = " ")

    private var undo: Correction? = null
    private var punctUndo: Correction? = null
    private var lastShiftTap = 0L

    private val transient = MutableStateFlow(LocalState())

    private val learnedWords: StateFlow<List<String>> =
        learnedWordsRepository.words.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val learnedKeys: StateFlow<Set<String>> =
        learnedWordsRepository.trustedKeys
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val learnedBigrams: StateFlow<Map<String, List<String>>> =
        learnedWordsRepository.bigrams.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val ignoredCorrections: StateFlow<Set<String>> =
        learnedWordsRepository.ignoredCorrections.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val protectedKeys: StateFlow<Set<String>> =
        learnedWordsRepository.protectedKeys.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val sessionKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private val learnedFixes: StateFlow<Map<String, String>> =
        learnedWordsRepository.learnedFixes.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val wordScores: StateFlow<Map<String, Double>> =
        learnedWordsRepository.wordScores.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val rankData: StateFlow<LearnedWordsRepository.RankData?> =
        learnedWordsRepository.rankData.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val profileId = MutableStateFlow(InputProfile.GENERAL)

    private class RankSnapshot(
        override val version: Long,
        val scores: Map<String, Double>,
        val choices: Map<String, Double>,
        val profile: Map<String, Double>
    ) : PersonalRank {
        override fun boost(prefixKey: String, wordKey: String): Double {
            val strength = scores[wordKey] ?: 0.0
            val choice = choices["$prefixKey|$wordKey"] ?: 0.0
            val inProfile = profile[wordKey] ?: 0.0
            return strength * 30.0 + choice.coerceIn(-3.0, 4.0) * 22.0 + inProfile.coerceIn(0.0, 6.0) * 3.0
        }
    }

    @Volatile
    private var rankVersion = 0L

    private val rank: StateFlow<PersonalRank> =
        combine(wordScores, rankData, profileId) { scores, data, profile ->
            RankSnapshot(++rankVersion, scores, data?.choices ?: emptyMap(), data?.profiles?.get(profile) ?: emptyMap())
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, RankSnapshot(0L, emptyMap(), emptyMap(), emptyMap()))

    private val blockedKeys: StateFlow<Set<String>> =
        learnedWordsRepository.blocked
            .map { list ->
                val keys: Set<String> = list.mapTo(HashSet<String>()) { BigDictionary.key(it) }
                keys
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    @Volatile
    private var optimisticBlocked: Set<String> = emptySet()
    private val optimisticLock = Any()

    private fun optimisticAdd(key: String) {
        synchronized(optimisticLock) { optimisticBlocked = optimisticBlocked + key }
    }

    private fun optimisticRemove(key: String) {
        synchronized(optimisticLock) { optimisticBlocked = optimisticBlocked - key }
    }

    private var removedSnapshot: LearnedWordsRepository.BlockSnapshot? = null
    private var removedJob: Job? = null

    private fun allowed(text: String): Boolean {
        val blocked = blockedKeys.value
        val optimistic = optimisticBlocked
        if (blocked.isEmpty() && optimistic.isEmpty()) return true
        val k = BigDictionary.key(text.trim())
        if (k in blocked || k in optimistic) return false
        return k.split(' ').none { it.isNotEmpty() && (it in blocked || it in optimistic) }
    }

    fun removeSuggestion(raw: String) {
        val word = raw.trim().trim('\u201C', '\u201D', '"').trim()
        if (word.isEmpty() || word.none { it.isLetter() }) return
        val state = uiState.value
        if (state.hapticEnabled) bridge.keyFeedback(false, true, KeyFeedback.LONG_PRESS)
        val key = BigDictionary.key(word)
        optimisticAdd(key)
        synchronized(learnLock) { pendingWords.removeAll { BigDictionary.key(it) == key } }
        refreshSuggestions()
        viewModelScope.launch(Dispatchers.Default + safeHandler) {
            val snapshot = learnedWordsRepository.blockWord(word)
            if (snapshot == null) {
                optimisticRemove(key)
                return@launch
            }
            removedSnapshot = snapshot
            transient.update { it.copy(removedWord = word) }
            removedJob?.cancel()
            removedJob = launchSafe {
                delay(REMOVED_NOTICE_MS)
                dismissRemoved()
            }
        }
    }

    fun undoRemoveSuggestion() {
        val snapshot = removedSnapshot ?: return
        removedJob?.cancel()
        removedSnapshot = null
        val key = BigDictionary.key(snapshot.word)
        transient.update { it.copy(removedWord = null) }
        viewModelScope.launch(Dispatchers.Default + safeHandler) {
            learnedWordsRepository.restore(snapshot)
            optimisticRemove(key)
            refreshSuggestions()
        }
    }

    private fun dismissRemoved() {
        removedJob?.cancel()
        removedSnapshot = null
        if (transient.value.removedWord != null) transient.update { it.copy(removedWord = null) }
    }

    private val shortcuts: StateFlow<List<TextShortcut>> =
        shortcutsRepository.shortcuts.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val suggestionUi: StateFlow<SuggestionUi> =
        transient.map { SuggestionUi(it.suggestions, it.literal, it.mathResult) }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, SuggestionUi())

    val noticeUi: StateFlow<NoticeUi> =
        transient.map { NoticeUi(it.freshClip, it.freshClipFromScreenshot, it.clipNotice, it.learnedNotice, it.pasteProgress) }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, NoticeUi())

    val overlayUi: StateFlow<OverlayUi> =
        transient.map { OverlayUi(it.translate, it.voice, it.emojiSearch, it.clipEdit, it.clipSearch) }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, OverlayUi())

    val overlayMode: StateFlow<Int> =
        overlayUi.map {
            if (it.clipEdit != null) 1 else if (it.translate != null) 2 else if (it.voice != null) 3 else if (it.emojiSearch != null) 4 else if (it.clipSearch != null) 5 else 0
        }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val stripUi: StateFlow<StripUi> =
        transient.map { StripUi(it.alternates, it.removedWord, it.toolbarOpen) }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, StripUi())

    val alternatesOpen: StateFlow<Boolean> =
        stripUi.map { it.alternates.isNotEmpty() }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val panelData: StateFlow<PanelDataUi> =
        combine(settingsRepository.settings.distinctUntilChanged(), clipboardRepository.items) { s: SemoSettings, clips: List<ClipItem> ->
            PanelDataUi(clips, s.recentEmojis, s.emojiFavorites, s.emojiTones, s.translateTarget, s.translateRecents)
        }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, PanelDataUi())

    val pasteChipClip: StateFlow<String?> =
        combine(panelData, transient.map { it.suggestionsAllowed }.distinctUntilChanged()) { p: PanelDataUi, allowed: Boolean ->
            if (!allowed) null
            else p.clipItems.firstOrNull { !it.text.isClipImage() && !it.text.isClipFile() }?.text
        }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private data class UiLocal(
        val page: KeyboardPage,
        val shift: ShiftState,
        val enterKind: EnterKind,
        val fieldKind: FieldKind,
        val navButtons: Boolean
    )

    private val uiLocal: Flow<UiLocal> =
        transient.map {
            UiLocal(
                page = it.page,
                shift = it.shift,
                enterKind = it.enterKind,
                fieldKind = it.fieldKind,
                navButtons = it.navSetting || it.navInset
            )
        }.distinctUntilChanged()

    val uiState: StateFlow<KeyboardUiState> =
        combine(
            uiLocal,
            settingsRepository.settings.distinctUntilChanged()
        ) { t: UiLocal, s: SemoSettings ->
            KeyboardUiState(
                page = t.page,
                shiftState = if (s.language.cased) t.shift else ShiftState.OFF,
                language = s.language,
                themeMode = s.themeMode,
                keyboardTheme = s.keyboardTheme,
                themeTweaks = s.themeTweaks,
                soundEnabled = s.soundEnabled,
                soundVolume = s.soundVolume,
                hapticEnabled = s.hapticEnabled,
                numberRow = s.numberRow,
                enterKind = t.enterKind,
                fieldKind = t.fieldKind,
                englishLayout = s.englishLayout,
                arabicLayout = s.arabicLayout,
                style = s.style,
                size = s.size,
                keySpacing = s.keySpacing,
                numKeyTarget = s.numKeyTarget,
                toolbarItems = s.toolbarItems,
                oneHand = s.oneHand,
                suggestionsEnabled = s.suggestionsEnabled,
                keyPreview = s.keyPreview,
                autoCapitalize = s.autoCapitalize,
                doubleSpacePeriod = s.doubleSpacePeriod,
                clipboardEnabled = s.clipboardEnabled,
                arabicDigits = s.arabicDigits,
                swipeTyping = s.swipeTyping,
                autoCorrect = s.autoCorrect,
                autoSentenceFix = s.autoSentenceFix,
                autoComplete = s.autoComplete,
                protectLearnedWords = s.protectLearnedWords,
                protectNames = s.protectNames,
                autoCorrectLevel = s.autoCorrectLevel,
                autoCorrectArabic = s.autoCorrectArabic,
                autoCorrectLatin = s.autoCorrectLatin,
                autoCorrectMinLength = s.autoCorrectMinLength,
                correctOnPunctuation = s.correctOnPunctuation,
                learnWordsEnabled = s.learnWordsEnabled,
                learnSpeed = s.learnSpeed,
                learnNextWords = s.learnNextWords,
                smartWriting = s.smartWriting,
                autoPairs = s.autoPairs,
                smartPunctuation = s.smartPunctuation,
                layoutVariants = s.layoutVariants,
                mathResults = s.mathResults,
                globeOffsetDp = s.globeOffsetDp,
                hideButtonMode = s.hideButtonMode,
                bottomRaiseDp = s.bottomRaiseDp,
                manualBottomPos = s.manualBottomPos,
                autoFit = s.autoFit,
                globeDx = s.globeDx,
                globeDy = s.globeDy,
                hideDx = s.hideDx,
                hideDy = s.hideDy,
                nextWord = s.nextWord,
                spellCheck = s.spellCheck,
                suggestEmojis = s.suggestEmojis,
                textShortcuts = s.textShortcuts,
                holdDelay = s.holdDelay,
                backspaceSpeed = s.backspaceSpeed,
                spaceBarAction = s.spaceBarAction,
                keepSymbolPanel = s.keepSymbolPanel,
                enabledLanguages = s.enabledLanguages,
                keyboardScale = s.keyboardScale,
                animationSpeed = s.animationSpeed,
                navButtons = t.navButtons,
                ready = true
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, KeyboardUiState())

    fun onStartInput(
        page: KeyboardPage,
        capitalize: Boolean,
        enterKind: EnterKind,
        suggestionsAllowed: Boolean,
        fieldKind: FieldKind = FieldKind.TEXT,
        profile: String = InputProfile.GENERAL,
        learningAllowed: Boolean = true
    ) {
        if (profileId.value != profile) {
            flushLearning()
            profileId.value = profile
        }
        singleOpen = false
        val autoCap = uiState.value.autoCapitalize
        transient.update {
            it.copy(
                page = page,
                shift = if (capitalize && autoCap) ShiftState.ON else ShiftState.OFF,
                enterKind = enterKind,
                fieldKind = fieldKind,
                alternates = emptyList(),
                suggestions = emptyList(),
                literal = "",
                mathResult = null,
                swipeWord = null,
                swipeAlternates = emptyList(),
                toolbarOpen = false,
                clipEdit = null,
                clipSearch = null,
                translate = null,
                voice = null,
                suggestionsAllowed = suggestionsAllowed,
                learningAllowed = learningAllowed
            )
        }
        undo = null
        editWatch = null
        lastFinal = null
        dropTail()
        refreshSuggestions()

        launchSafe {
            delay(300)
            refreshSuggestions()
        }
    }

    fun onCursorMoved(capitalize: Boolean) {
        if (capitalize && uiState.value.autoCapitalize) {
            transient.update { if (it.shift == ShiftState.OFF) it.copy(shift = ShiftState.ON) else it }
        }
        refreshSuggestions()
        if (transient.value.translate != null) refreshTranslate(false)
    }

    fun onKeyPressed(action: KeyAction) = handleKey(action, feedback = true)

    fun onKeyTapped(action: KeyAction) = handleKey(action, feedback = false)

    fun onKeyDown(action: KeyAction) {
        val state = uiState.value
        if (!state.soundEnabled && !state.hapticEnabled) return
        bridge.keyFeedback(state.soundEnabled, state.hapticEnabled, feedbackKind(action), state.soundVolume)
    }

    fun onSelectionTick() {
        val state = uiState.value
        if (state.hapticEnabled) bridge.keyFeedback(false, true, KeyFeedback.SELECTION)
    }

    private fun feedbackKind(action: KeyAction): KeyFeedback = when (action) {
        is KeyAction.Character -> KeyFeedback.STANDARD
        KeyAction.Backspace -> KeyFeedback.DELETE
        KeyAction.Space -> KeyFeedback.SPACE
        KeyAction.Enter -> KeyFeedback.RETURN
        else -> KeyFeedback.MODIFIER
    }

    private fun handleKey(action: KeyAction, feedback: Boolean) {
        val state = uiState.value
        if (transient.value.removedWord != null) dismissRemoved()
        if (feedback) {
            bridge.keyFeedback(state.soundEnabled, state.hapticEnabled, feedbackKind(action), state.soundVolume)
        }
        if (transient.value.alternates.isNotEmpty()) dismissAlternates()
        if (transient.value.voice != null) closeVoice()
        if (transient.value.emojiSearch != null && handleEmojiSearchKey(action)) return
        if (transient.value.clipSearch != null && handleClipSearchKey(action)) return

        val pendingUndo = undo
        undo = null
        val pendingSentence = sentenceUndo
        sentenceUndo = null
        val pendingPair = pairJust
        pairJust = null
        val hadAutoSpace = autoSpace
        autoSpace = false
        val swipeWord = transient.value.swipeWord
        if (swipeWord != null && action != KeyAction.Shift) clearSwipe()

        when (action) {
            is KeyAction.Character -> {
                if (transient.value.freshClip != null) transient.update { it.copy(freshClip = null) }
                if (transient.value.learnedNotice != null) transient.update { it.copy(learnedNotice = null) }
                val ch = action.char.first()
                val smart = smartPunct(ch, state)
                if (smart != null && smart.first > 0) {
                    bridge.deleteSurrounding(smart.first)
                    bridge.commitText(smart.second)
                    consumeOneShotShift()
                    refreshSuggestions()
                    return
                }
                val typed = smart?.second ?: action.char
                if (state.autoPairs && tryAutoPair(action.char)) {
                    consumeOneShotShift()
                    refreshSuggestions()
                    return
                }
                if (hadAutoSpace && ch in AUTO_SPACE_PUNCT && readBefore(1) == " ") {
                    bridge.deleteSurrounding(1)
                    bridge.commitText(if (ch in SPACE_AFTER_PUNCT) "$ch " else action.char)
                    consumeOneShotShift()
                    if (ch in SENTENCE_END) autoCapitalize(state.language)
                    refreshSuggestions()
                    return
                }

                if (!ch.isLetter() && !ch.isDigit() && ch != '\'' && ch != '’' && ch !in NON_WORD_END_SYMBOLS) {

                    val before = bridge.textBeforeCursorWithin(40, WORD_END_READ_MS, true)
                    if (before != null) {
                        val punctFix = if (state.correctOnPunctuation && ch in AUTOCORRECT_TRIGGERS) applyAutoCorrect(before, strict = ch == '.' || ch == ':') else null
                        if (punctFix != null) {
                            editWatch = null
                            punctUndo = Correction(punctFix.original, punctFix.fixed, typed)
                        } else {
                            val typedWord = SuggestionEngine.currentWord(before)
                            finishEditWatch(before, typedWord)
                            if (!LinkGuard.endsInLink(before)) learnAsync { learnWord(typedWord, before) }
                            rememberFinal(before, typedWord)
                        }
                    } else {
                        learnFromFallback()
                    }
                }
                bridge.commitText(typed)
                noteTyped(typed)
                if (punctUndo != null) {
                    undo = punctUndo
                    punctUndo = null
                }
                consumeOneShotShift()

                val page = transient.value.page
                if (!state.keepSymbolPanel && (page == KeyboardPage.SYMBOLS_1 || page == KeyboardPage.SYMBOLS_2 || page == KeyboardPage.SYMBOLS_3)) {
                    setPage(KeyboardPage.LETTERS)
                }
                refreshSuggestions()
            }
            KeyAction.Space -> {
                val before = bridge.textBeforeCursorWithin(40, WORD_END_READ_MS, true)
                if (before == null) {
                    learnFromFallback()
                    handleSpace(state.language, state.doubleSpacePeriod, "")
                    noteTyped(" ")
                } else {
                    val corrected = applyAutoCorrect(before)
                    val finalWord = corrected?.fixed ?: SuggestionEngine.currentWord(before)
                    val learnedFrom = if (corrected == null) before else null
                    val learnedTyped = corrected?.original ?: finalWord
                    if (!LinkGuard.endsInLink(before)) {
                        learnAsync {
                            learnWord(finalWord, learnedFrom)
                            learnPair(before, learnedTyped, finalWord)
                        }
                    }
                    if (corrected == null) {
                        finishEditWatch(before, finalWord)
                        rememberFinal(before, finalWord)
                    } else editWatch = null
                    val tail = if (corrected == null) before else before.dropLast(corrected.original.length) + corrected.fixed
                    handleSpace(state.language, state.doubleSpacePeriod, tail.takeLast(2))
                    noteTyped(" ")
                    undo = corrected
                    if (state.autoSentenceFix && tail.lastOrNull()?.let { it in SENTENCE_END } == true) {
                        autoFixSentence(byEnter = false)?.let {
                            sentenceUndo = it
                            undo = null
                        }
                    }
                }
                refreshSuggestions()
            }
            KeyAction.Enter -> {
                val before = bridge.textBeforeCursorWithin(40, WORD_END_READ_MS, true)
                if (before != null) {
                    val corrected = applyAutoCorrect(before)
                    val finalWord = corrected?.fixed ?: SuggestionEngine.currentWord(before)
                    val learnedFrom = if (corrected == null) before else null
                    val learnedTyped = corrected?.original ?: finalWord
                    if (!LinkGuard.endsInLink(before)) {
                        learnAsync {
                            learnWord(finalWord, learnedFrom)
                            learnPair(before, learnedTyped, finalWord)
                        }
                    }
                    if (corrected == null) finishEditWatch(before, finalWord) else editWatch = null
                } else {
                    learnFromFallback()
                }
                dropTail()
                lastFinal = null
                if (state.autoSentenceFix) autoFixSentence(byEnter = true)
                bridge.performEnter()
                autoCapitalize(state.language)
                refreshSuggestions()
            }
            KeyAction.Backspace -> {
                val now = System.currentTimeMillis()
                bsRun = if (now - lastBsAt < BS_REPEAT_GAP_MS) bsRun + 1 else 0
                lastBsAt = now
                if (!(bsRun >= BS_WORD_AFTER && deleteWordBack())) {
                    if (pendingPair != null && bridge.deletePair(pendingPair)) {
                        if (pairStack.isNotEmpty()) pairStack.removeAt(pairStack.lastIndex)
                        dropTail()
                    } else if (!revertSentenceFix(pendingSentence)) {
                        handleBackspace(pendingUndo, swipeWord)
                    } else dropTail()
                } else dropTail()
                refreshSuggestions()
            }
            KeyAction.Shift -> toggleShift()
            KeyAction.SwitchToSymbols -> setPage(KeyboardPage.SYMBOLS_1)
            KeyAction.SwitchToSymbols2 -> setPage(KeyboardPage.SYMBOLS_2)
            KeyAction.SwitchToSymbols3 -> setPage(KeyboardPage.SYMBOLS_3)
            KeyAction.SwitchToLetters -> setPage(KeyboardPage.LETTERS)
            KeyAction.SwitchToNumbers ->
                setPage(if (state.numKeyTarget == NumKeyTarget.NUMPAD) KeyboardPage.NUMPAD else KeyboardPage.SYMBOLS_1)
            KeyAction.SwitchToNumpad -> setPage(KeyboardPage.NUMPAD)
            KeyAction.Emoji -> setPage(KeyboardPage.EMOJI)
            KeyAction.SwitchLanguage -> {

                val cycle = state.enabledLanguages.ifEmpty { listOf(KeyboardLanguage.ENGLISH, KeyboardLanguage.ARABIC) }
                val next = cycle[(cycle.indexOf(state.language) + 1) % cycle.size]
                setPage(KeyboardPage.LETTERS)
                launchSafe {

                    withContext(Dispatchers.IO) { DictionaryManager.ensureLoaded(next) }
                    settingsRepository.setLanguage(next)
                }
            }
            KeyAction.Globe -> bridge.switchKeyboard()
            KeyAction.Mic -> openVoice()
            KeyAction.HideKeyboard -> bridge.hideKeyboard()
            KeyAction.None -> Unit
        }
    }

    private fun handleBackspace(pendingUndo: Correction?, swipeWord: String?) {
        if (pendingUndo != null &&
            readBefore(pendingUndo.fixed.length + pendingUndo.tail.length) == pendingUndo.fixed + pendingUndo.tail
        ) {
            bridge.deleteSurrounding(pendingUndo.fixed.length + pendingUndo.tail.length)

            bridge.commitText(if (pendingUndo.tail == " ") pendingUndo.original else pendingUndo.original + pendingUndo.tail)
            retractPending(pendingUndo.fixed)
            learnStrong(pendingUndo.original)
            launchSafe {
                learnedWordsRepository.ignoreCorrection(pendingUndo.original)
                learnedWordsRepository.forgetFix(pendingUndo.original)
            }
            return
        }
        if (swipeWord != null && readBefore(swipeWord.length + 1) == "$swipeWord ") {
            bridge.deleteSurrounding(swipeWord.length + 1)
            return
        }
        trackEditStart()
        bridge.deleteBackward()
        noteDeleted()
    }

    private fun smartPunct(ch: Char, state: KeyboardUiState): Pair<Int, String>? {
        if (!state.smartPunctuation || !state.language.cased || state.fieldKind != FieldKind.TEXT) return null
        when (ch) {
            '"' -> {
                if (state.autoPairs) return null
                val prev = readBefore(1).lastOrNull()
                val open = prev == null || prev.isWhitespace() || prev in SMART_OPENERS
                return 0 to (if (open) "\u201C" else "\u201D")
            }
            '\'' -> {
                val prev = readBefore(1).lastOrNull()
                if (prev == null || prev.isWhitespace() || prev in SMART_OPENERS) {
                    singleOpen = true
                    return 0 to "\u2018"
                }
                if (singleOpen) {
                    singleOpen = false
                    return 0 to "\u2019"
                }
                return null
            }
            '-' -> if (readBefore(1) == "-" && !LinkGuard.endsInLink(readBefore(40))) return 1 to "\u2014"
            '.' -> if (readBefore(2) == ".." && !LinkGuard.endsInLink(readBefore(40))) return 2 to "\u2026"
        }
        return null
    }

    private val tailLock = Any()
    private val sinceRead = StringBuilder()
    @Volatile private var lastBeforeAt = 0L

    private fun noteTyped(text: String) {
        synchronized(tailLock) {
            sinceRead.append(text)
            if (sinceRead.length > FALLBACK_KEEP) sinceRead.delete(0, sinceRead.length - FALLBACK_KEEP)
        }
    }

    private fun noteDeleted() {
        synchronized(tailLock) {
            if (sinceRead.isNotEmpty()) sinceRead.setLength(sinceRead.length - 1)
            else if (lastBefore.isNotEmpty()) lastBefore = lastBefore.dropLast(1)
        }
    }

    private fun dropTail() {
        synchronized(tailLock) {
            sinceRead.setLength(0)
            lastBefore = ""
        }
        lastBeforeAt = 0L
    }

    private fun noteRead(text: String) {
        synchronized(tailLock) {
            lastBefore = text
            sinceRead.setLength(0)
        }
        lastBeforeAt = android.os.SystemClock.uptimeMillis()
    }

    /** Best effort text before the cursor when the host did not answer in time: last good read plus keys typed since. */
    private fun fallbackBefore(): String? {
        if (lastBeforeAt == 0L || android.os.SystemClock.uptimeMillis() - lastBeforeAt > FALLBACK_MAX_AGE_MS) return null
        synchronized(tailLock) { return (lastBefore + sinceRead.toString()).takeLast(40) }
    }

    /** Learning only, never a text replacement: used when the word end read timed out. */
    private fun learnFromFallback() {
        val fb = fallbackBefore() ?: return
        if (LinkGuard.endsInLink(fb)) return
        val word = SuggestionEngine.currentWord(fb)
        if (word.length < 2) return
        learnAsync {
            learnWord(word, fb)
            learnPair(fb, word, word)
        }
    }

    private fun deleteWordBack(): Boolean {
        val before = readBefore(48)
        if (before.isEmpty()) return false
        var i = before.length
        while (i > 0 && before[i - 1].isWhitespace()) i--
        while (i > 0 && !before[i - 1].isWhitespace()) i--
        val n = before.length - i
        if (n <= 0) return false
        bridge.deleteSurrounding(n)
        return true
    }

    private class EditWatch(val original: String, val prefix: String)

    private var editWatch: EditWatch? = null
    private var lastFinal: EditWatch? = null
    private var lastTrackAt = 0L

    private fun prefixOf(before: String, word: String): String = before.dropLast(word.length).takeLast(WATCH_PREFIX)

    private fun rememberFinal(before: String, word: String) {
        lastFinal = if (word.length >= 3) EditWatch(word, prefixOf(before, word)) else null
    }

    private fun trackEditStart() {
        if (editWatch != null || !canLearn() || !uiState.value.autoCorrect) return
        val now = System.currentTimeMillis()
        if (now - lastTrackAt < TRACK_GAP_MS) return
        lastTrackAt = now
        val before = readBefore(60)
        if (before.isEmpty()) return
        val word = SuggestionEngine.currentWord(before)
        if (word.isNotEmpty()) {
            if (word.length < 3) return
            val after = bridge.textAfterCursor(1)
            if (after.isNotEmpty() && after[0].isLetter()) return
            editWatch = EditWatch(word, prefixOf(before, word))
            return
        }
        val last = lastFinal ?: return
        if (before.endsWith(last.original + " ") &&
            before.dropLast(last.original.length + 1).takeLast(WATCH_PREFIX) == last.prefix
        ) {
            editWatch = last
            lastFinal = null
            retractPending(last.original)
        }
    }

    private fun finishEditWatch(before: String, finalWord: String) {
        val watch = editWatch ?: return
        editWatch = null
        if (finalWord.length < 3 || finalWord == watch.original) return
        if (prefixOf(before, finalWord) != watch.prefix) return
        launchSafe { learnedWordsRepository.weakenWord(watch.original) }
        learnManualEdit(watch.original, finalWord)
    }

    private fun learnManualEdit(original: String, edited: String) {
        if (original.length < 3 || edited.length < 3) return
        if (ArabicText.isArabicWord(original) != ArabicText.isArabicWord(edited)) return
        val o = original.lowercase()
        val e = edited.lowercase()
        if (o == e || e.startsWith(o)) return
        val limit = minOf(3, maxOf(2, minOf(o.length, e.length) / 3))
        if (editDistance(o, e) > limit) return
        if (!allowed(edited)) return
        val lang = SuggestionEngine.languageOf(original, uiState.value.language)
        if (SuggestionEngine.isKnown(original, lang, learnedKeys.value)) return

        if (!SuggestionEngine.isKnown(edited, lang, learnedKeys.value)) return
        launchSafe {
            learnedWordsRepository.learnFix(original, edited, MANUAL_FIX_WEIGHT)
            learnedWordsRepository.unignoreCorrection(original)
        }
        learnWord(edited)
    }

    private fun applyAutoCorrect(before: String, strict: Boolean = false): Correction? {
        if (!transient.value.suggestionsAllowed || transient.value.fieldKind == FieldKind.URL) return null
        if (LinkGuard.endsInLink(before)) return null
        val state = uiState.value
        val word = SuggestionEngine.currentWord(before)
        if (word.isEmpty()) return null
        var fixed: String? = null
        if (state.textShortcuts) {
            fixed = shortcuts.value.firstOrNull { it.abbr.equals(word, ignoreCase = true) }?.expansion?.let { expandTokens(it) }
        }
        val open = word.lowercase() !in ignoredCorrections.value && !isProtected(word) && languageAllowed(word)
        val isName = state.protectNames && LearnFilter.looksLikeName(word, before)
        if (fixed == null && state.autoCorrect && open) {
            fixed = correctWord(word, lastWords(before.dropLast(word.length), 1).lastOrNull().orEmpty(), isName, strict)
        }
        var completed = false
        if (fixed == null && state.autoComplete && open && !isName && !strict &&
            state.autoCorrectLevel != AutoCorrectLevel.LIGHT && word.length >= state.autoCorrectMinLength
        ) {
            fixed = completeWord(before, word)
            completed = fixed != null
        }
        val result = fixed ?: return null
        if (result == word) return null
        bridge.replaceBeforeCursor(word.length, result)
        if (completed) learnStrong(result)
        return Correction(word, result)
    }

    private fun languageAllowed(word: String): Boolean {
        val state = uiState.value
        return if (ArabicText.isArabicWord(word)) state.autoCorrectArabic else state.autoCorrectLatin
    }

    private fun isProtected(word: String): Boolean {
        if (!uiState.value.protectLearnedWords) return false
        val k = BigDictionary.key(word)
        if (k.isEmpty()) return false
        val keys = protectedKeys.value
        if (k in keys || k in sessionKeys) return true
        if (ArabicText.isArabicWord(word)) {
            val clitic = ArabicText.clitic(word.lowercase())
            if (clitic.isNotEmpty() && word.length - clitic.length >= 3) {
                val stem = BigDictionary.key(word.substring(clitic.length))
                if (stem in keys || stem in sessionKeys) return true
            }
        }
        return false
    }

    private fun rememberSession(word: String) {
        val k = BigDictionary.key(word)
        if (k.isEmpty()) return
        if (sessionKeys.size > 600) sessionKeys.clear()
        sessionKeys.add(k)
    }

    private fun correctWord(word: String, prev: String = "", isName: Boolean = false, strict: Boolean = false): String? {
        if (word.length < 2) return null
        val lower = word.lowercase()
        if (lower in ignoredCorrections.value) return null
        if (isProtected(word) || !languageAllowed(word)) return null
        val state = uiState.value
        var fixed: String? = learnedFixes.value[lower]?.let { caseLike(word, it) }?.takeIf { allowed(it) }
        if (fixed == null && ArabicText.isArabicWord(word)) fixed = learnedFixWithClitic(lower)
        if (fixed == null) fixed = AutoCorrect.fix(word)?.takeIf { allowed(it) }
        if (fixed == null && !strict && !isName && state.autoCorrectLevel != AutoCorrectLevel.LIGHT && word.length >= state.autoCorrectMinLength) {
            val language = SuggestionEngine.languageOf(word, state.language)
            fixed = SuggestionEngine.smartFix(
                word, language, learnedKeys.value, prev, state.autoCorrectLevel == AutoCorrectLevel.STRONG
            )?.takeIf { allowed(it) }
        }
        return fixed?.takeIf { it != word }
    }

    private fun nameInSentence(word: String, prev: String): Boolean {
        if (!uiState.value.protectNames || prev.isEmpty()) return false
        val first = word.firstOrNull() ?: return false
        return first.isUpperCase() && !ArabicText.isArabicWord(word) && word.drop(1).none { it.isUpperCase() }
    }

    private fun completeWord(before: String, word: String): String? {
        val state = uiState.value
        val language = SuggestionEngine.languageOf(word, state.language)
        val ctx = lastWords(before.dropLast(word.length), 2)
        val prev = ctx.lastOrNull().orEmpty()
        val prev2 = if (ctx.size >= 2) ctx[0] else ""
        return SuggestionEngine.autoComplete(
            word, language, learnedWords.value, learnedKeys.value,
            prev, prev2, learnedBigrams.value, rank.value
        )?.takeIf { allowed(it) && it != word }
    }

    private fun learnedFixWithClitic(lower: String): String? {
        val clitic = ArabicText.clitic(lower)
        if (clitic.isEmpty()) return null
        val hit = learnedFixes.value[lower.substring(clitic.length)] ?: return null
        return (clitic + hit).takeIf { allowed(it) }
    }

    private fun caseLike(word: String, fixed: String): String = when {
        word.length > 1 && word.all { !it.isLetter() || it.isUpperCase() } && word.any { it.isLetter() } -> fixed.uppercase()
        word.firstOrNull()?.isUpperCase() == true -> fixed.replaceFirstChar { it.uppercase() }
        else -> fixed
    }

    private fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    private fun recordFix(typed: String, chosen: String) {
        if (!canLearn() || !uiState.value.autoCorrect) return
        if (typed.length < 3 || chosen.length < 3 || typed.equals(chosen, ignoreCase = true)) return
        if (ArabicText.isArabicWord(typed) != ArabicText.isArabicWord(chosen)) return
        val lang = SuggestionEngine.languageOf(typed, uiState.value.language)
        if (SuggestionEngine.isKnown(typed, lang, learnedKeys.value)) return

        if (!SuggestionEngine.isKnown(chosen, lang, learnedKeys.value)) return
        if (editDistance(typed.lowercase(), chosen.lowercase()) > 2) return
        launchSafe { learnedWordsRepository.learnFix(typed, chosen) }
    }

    private val pairStack = ArrayList<String>()
    private var pairJust: String? = null
    private var sentenceUndo: Correction? = null
    private var sentenceSkip: String? = null

    /**
     * Automatic sentence correction. Runs after a sentence mark followed by space, or on Enter.
     * Returns the replacement made, or null when nothing changed.
     */
    private fun autoFixSentence(byEnter: Boolean): Correction? {
        val state = uiState.value
        val t = transient.value
        if (!state.autoSentenceFix || !t.suggestionsAllowed || t.fieldKind != FieldKind.TEXT) return null
        val text = bridge.textBeforeCursorWithin(SMART_FIX_WINDOW, HOT_READ_MS, true) ?: return null
        val body = text.trimEnd(' ', '\t')
        if (body.length < 3 || body.last() == '\n') return null
        val scanEnd = if (body.last() in SENTENCE_END) body.length - 1 else body.length
        val boundary = lastBoundary(body, scanEnd)
        val start: Int
        val atStart: Boolean
        if (boundary >= 0) {
            var s = boundary + 1
            while (s < text.length && text[s].isWhitespace() && text[s] != '\n') s++
            start = s
            atStart = true
        } else if (text.length < SMART_FIX_WINDOW) {
            start = 0
            atStart = true
        } else {
            val cut = text.indexOfFirst { it.isWhitespace() }
            if (cut < 0) return null
            start = cut + 1
            atStart = false
        }
        if (start >= text.length) return null
        val segment = text.substring(start)
        if (segment.isBlank() || segment == sentenceSkip) return null
        if (!byEnter && body.last() == '.') {
            val stem = body.substring(start.coerceAtMost(body.length)).substringAfterLast(' ').trimEnd('.')
            if (stem.contains('.') || stem.count { it.isLetter() } <= 2) return null
        }
        val guarded = LinkGuard.protect(segment)
        var fixed = smartFixSegment(guarded.first, atStart, state.autoCorrect, state.smartWriting)
        if (byEnter && state.smartWriting && !LinkGuard.endsInLink(segment.trimEnd())) fixed = SentenceRules.finishQuestion(fixed)
        fixed = LinkGuard.restore(fixed, guarded.second)
        if (fixed == segment) return null
        bridge.replaceBeforeCursor(segment.length, fixed)
        return Correction(segment, fixed)
    }

    private fun lastBoundary(body: String, end: Int): Int {
        var i = end - 1
        while (i >= 0) {
            val c = body[i]
            if (c == '\n') return i
            if (c in SENTENCE_BOUNDARY) {
                val next = body.getOrNull(i + 1)
                if (next == null || next.isWhitespace()) return i
            }
            i--
        }
        return -1
    }

    /** Auto-closing brackets and quotes. Returns true when the key was fully handled here. */
    private fun tryAutoPair(ch: String): Boolean {
        if (transient.value.fieldKind != FieldKind.TEXT) return false
        val top = pairStack.lastOrNull()
        if (top != null && ch == top) {
            pairStack.removeAt(pairStack.lastIndex)
            if (bridge.stepOverClosing(top)) return true
        }
        val close = PAIRS[ch] ?: return false
        if (ch == "\"") {
            val prev = readBefore(1)
            if (prev.isNotEmpty() && prev.last().isLetterOrDigit()) return false
        }
        bridge.commitPair(ch, close)
        if (pairStack.size >= MAX_OPEN_PAIRS) pairStack.removeAt(0)
        pairStack.add(close)
        pairJust = close
        return true
    }

    private fun expandTokens(text: String): String {
        if ('{' !in text) return text
        val now = java.util.Date()
        val locale = java.util.Locale.getDefault()
        val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, locale).format(now)
        val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, locale).format(now)
        val day = java.text.SimpleDateFormat("EEEE", locale).format(now)
        return text
            .replace("{datetime}", "$date $time")
            .replace("{date}", date)
            .replace("{time}", time)
            .replace("{day}", day)
    }

    private fun revertSentenceFix(pending: Correction?): Boolean {
        if (pending == null || readBefore(pending.fixed.length) != pending.fixed) return false
        bridge.replaceBeforeCursor(pending.fixed.length, pending.original.trimEnd())
        sentenceSkip = pending.original
        return true
    }

    private fun isGlued(segment: String, range: IntRange): Boolean {
        val prev = segment.getOrNull(range.first - 1)
        val next = segment.getOrNull(range.last + 1)
        if (prev != null && (prev.isDigit() || prev in GLUE_BEFORE)) return true
        if (next != null && (next.isDigit() || next in GLUE_AFTER)) return true
        return next == '.' && segment.getOrNull(range.last + 2)?.isLetter() == true
    }

    private fun smartFixSegment(segment: String, atStart: Boolean, fixWords: Boolean, smart: Boolean): String {
        var out = segment
        if (fixWords) {
            val source = SentenceRules.apply(out)
            val sb = StringBuilder(source.length + 8)
            var last = 0
            var prev = ""
            for (m in SMART_WORD_REGEX.findAll(source)) {
                val gap = source.substring(last, m.range.first)
                sb.append(gap)
                if (gap.isNotBlank()) prev = ""
                val fixed = if (isGlued(source, m.range)) m.value else correctWord(m.value, prev, nameInSentence(m.value, prev)) ?: m.value
                sb.append(fixed)
                prev = fixed
                last = m.range.last + 1
            }
            sb.append(source, last, source.length)
            out = sb.toString()
        }
        if (smart) {
            out = SentenceRules.dedupe(out)
            out = SentenceRules.spacing(out)
        }
        out = ARABIC_QUESTION_REGEX.replace(out, "\u061F")
        out = ARABIC_COMMA_REGEX.replace(out, "\u060C")
        out = MULTI_SPACE_REGEX.replace(out, " ")
        out = SPACE_BEFORE_PUNCT_REGEX.replace(out, "")
        out = CAPITAL_REGEX.replace(out) { m ->
            if (m.groupValues[1].isEmpty() && !atStart) m.value
            else m.groupValues[1] + m.groupValues[2].uppercase()
        }
        return out
    }

    fun onSwipeWord(path: List<String>) {
        val state = uiState.value
        val lang = state.language
        val dictionary = WordLists.forLanguage(lang)
        val learned = learnedWords.value.filter { SuggestionEngine.languageOf(it, lang) == lang }

        launchSafe {
            val candidates = withContext(Dispatchers.Default) {
                SwipeDecoder.decode(path, dictionary, learned, limit = 3 + SUGGEST_EXTRA, language = lang)
                    .filter { allowed(it) }
                    .take(3)
            }
            if (candidates.isNotEmpty()) commitSwipe(candidates)
        }
    }

    private fun commitSwipe(candidates: List<String>) {
        val state = uiState.value
        val lang = state.language
        bridge.keyFeedback(state.soundEnabled, state.hapticEnabled, volume = state.soundVolume)
        undo = null
        val shift = if (lang.cased) state.shiftState else ShiftState.OFF
        fun styled(w: String): String = when (shift) {
            ShiftState.OFF -> w
            ShiftState.ON -> w.replaceFirstChar { it.uppercase() }
            ShiftState.LOCKED -> w.uppercase()
        }
        val styledList = candidates.map { styled(it) }
        val word = styledList.first()

        val last = readBefore(1).lastOrNull()
        if (last != null && last.isLetterOrDigit()) bridge.commitText(" ")
        bridge.commitText("$word ")
        consumeOneShotShift()
        learnWord(word)
        transient.update { it.copy(swipeWord = word, swipeAlternates = styledList) }
        autoSpace = true
        refreshSuggestions()
    }

    private fun clearSwipe() {
        transient.update { it.copy(swipeWord = null, swipeAlternates = emptyList()) }
    }

    fun onKeyLongPressed(key: KeyDefinition) {
        if (key.longPressChars.isEmpty()) return
        val state = uiState.value
        bridge.keyFeedback(false, state.hapticEnabled, KeyFeedback.LONG_PRESS)
    }

    fun onAlternateChosen(char: String) {
        bridge.commitText(char)
        dismissAlternates()
        consumeOneShotShift()
        refreshSuggestions()
    }

    fun dismissAlternates() {
        transient.update { it.copy(alternates = emptyList()) }
    }

    fun onSuggestionChosen(suggestion: String) {
        dropTail()
        val state = uiState.value
        bridge.keyFeedback(state.soundEnabled, state.hapticEnabled, volume = state.soundVolume)
        undo = null
        val swipeWord = transient.value.swipeWord
        if (swipeWord != null && readBefore(swipeWord.length + 1) == "$swipeWord ") {
            clearSwipe()
            bridge.replaceBeforeCursor(swipeWord.length + 1, "$suggestion ")
        } else {
            val before = readBefore(40)
            var word = SuggestionEngine.currentWord(before)
            val token = Arabizi.trailingToken(before)
            if (token.length > word.length && state.smartWriting && ArabicText.isArabicWord(suggestion) && Arabizi.hasDigitSignal(token)) word = token
            learnPair(before, word, suggestion.substringBefore(' '))
            recordFix(word, suggestion.substringBefore(' '))
            if (word.isNotEmpty()) recordChoice(word, suggestion, transient.value.suggestions)
            bridge.replaceBeforeCursor(word.length, "$suggestion ")
        }

        val parts = suggestion.split(' ').filter { it.isNotEmpty() }
        parts.forEach { learnWord(it) }
        if (parts.size > 1 && canLearn() && uiState.value.learnNextWords) {
            for (i in 1 until parts.size) {
                if (parts[i].length >= 2) synchronized(learnLock) { pendingPairs.add(BigDictionary.key(parts[i - 1]) to normalizeForLearning(parts[i])) }
            }
            scheduleLearnFlush()
        }
        consumeOneShotShift()
        autoSpace = true
        refreshSuggestions()
    }

    fun onMathChosen() {
        val result = transient.value.mathResult ?: return
        val state = uiState.value
        bridge.keyFeedback(state.soundEnabled, state.hapticEnabled, volume = state.soundVolume)
        undo = null
        val before = readBefore(3).trimEnd(' ')
        bridge.commitText(if (before.endsWith("=")) result.value else "=" + result.value)
        refreshSuggestions()
    }

    val showTick = kotlinx.coroutines.flow.MutableStateFlow(0)

    fun onWindowShown() {
        showTick.value = showTick.value + 1
    }

    fun openEmojiSearch() {
        closeVoice()
        translateJob?.cancel()
        val recents = panelData.value.recentEmojis.take(EMOJI_RESULT_MAX)
        transient.update {
            it.copy(
                emojiSearch = EmojiSearchUi("", recents),
                translate = null,
                clipEdit = null,
                toolbarOpen = false,
                page = KeyboardPage.LETTERS,
                alternates = emptyList()
            )
        }
    }

    private fun searchClips(query: String): List<String> {
        val q = query.trim()
        return panelData.value.clipItems
            .asSequence()
            .map { it.text }
            .filter { !it.isClipImage() && !it.isClipFile() }
            .filter { q.isEmpty() || it.clipDisplayText().contains(q, ignoreCase = true) }
            .take(CLIP_SEARCH_MAX)
            .toList()
    }

    fun openClipSearch() {
        closeVoice()
        translateJob?.cancel()
        transient.update {
            it.copy(
                clipSearch = ClipSearchUi("", searchClips("")),
                emojiSearch = null,
                translate = null,
                clipEdit = null,
                toolbarOpen = false,
                page = KeyboardPage.LETTERS,
                alternates = emptyList()
            )
        }
    }

    fun closeClipSearch() {
        transient.update { if (it.clipSearch == null) it else it.copy(clipSearch = null, page = KeyboardPage.CLIPBOARD) }
    }

    fun pickClipSearch(stored: String) {
        transient.update { if (it.clipSearch == null) it else it.copy(clipSearch = null, page = KeyboardPage.LETTERS) }
        onClipPaste(stored)
    }

    private fun handleClipSearchKey(action: KeyAction): Boolean {
        val current = transient.value.clipSearch ?: return false
        val query = when (action) {
            is KeyAction.Character -> current.query + action.char
            KeyAction.Space -> current.query + " "
            KeyAction.Backspace -> {
                if (current.query.isEmpty()) {
                    closeClipSearch()
                    return true
                }
                current.query.dropLast(1)
            }
            KeyAction.Enter -> {
                closeClipSearch()
                return true
            }
            else -> return false
        }
        if (action is KeyAction.Character) consumeOneShotShift()
        val trimmed = query.take(CLIP_QUERY_MAX)
        transient.update { it.copy(clipSearch = ClipSearchUi(trimmed, searchClips(trimmed))) }
        return true
    }

    fun closeEmojiSearch() {
        transient.update { if (it.emojiSearch == null) it else it.copy(emojiSearch = null, page = KeyboardPage.LETTERS) }
    }

    private fun handleEmojiSearchKey(action: KeyAction): Boolean {
        val current = transient.value.emojiSearch ?: return false
        val query = when (action) {
            is KeyAction.Character -> current.query + action.char
            KeyAction.Space -> current.query + " "
            KeyAction.Backspace -> {
                if (current.query.isEmpty()) {
                    closeEmojiSearch()
                    return true
                }
                current.query.dropLast(1)
            }
            KeyAction.Enter -> {
                closeEmojiSearch()
                return true
            }
            else -> return false
        }
        if (action is KeyAction.Character) consumeOneShotShift()
        val trimmed = query.take(EMOJI_QUERY_MAX)
        val results = if (trimmed.isBlank()) panelData.value.recentEmojis.take(EMOJI_RESULT_MAX)
        else EmojiSearch.search(trimmed, EMOJI_RESULT_MAX)
        transient.update { it.copy(emojiSearch = EmojiSearchUi(trimmed, results)) }
        return true
    }

    fun toggleEmojiFavorite(emoji: String) {
        val base = toneBase(emoji)
        val current = panelData.value.emojiFavorites
        val updated = if (current.any { toneBase(it) == base }) current.filterNot { toneBase(it) == base }
        else (listOf(emoji) + current).take(MAX_FAVORITE_EMOJIS)
        launchSafe { settingsRepository.setEmojiFavorites(updated) }
    }

    fun chooseEmojiTone(base: String, variant: String) {
        launchSafe { settingsRepository.setEmojiTone(base, variant) }
        onEmojiPressed(variant)
    }

    fun onEmojiPressed(emoji: String) {
        val state = uiState.value
        bridge.keyFeedback(state.soundEnabled, state.hapticEnabled, volume = state.soundVolume)
        bridge.commitText(emoji)
        val updated = (listOf(emoji) + panelData.value.recentEmojis.filter { it != emoji }).take(MAX_RECENT_EMOJIS)
        launchSafe { settingsRepository.setRecentEmojis(updated) }
    }

    private var freshClipJob: Job? = null

    fun onClipboardCopied(stored: String, fromScreenshot: Boolean = false) {
        if (stored.isBlank()) return
        transient.update { it.copy(freshClip = stored, freshClipFromScreenshot = fromScreenshot) }
        freshClipJob?.cancel()
        freshClipJob = launchSafe {
            delay(FRESH_CLIP_MS)
            transient.update { if (it.freshClip == stored) it.copy(freshClip = null) else it }
        }
    }

    private var clipNoticeJob: Job? = null

    fun onClipFailed(notice: ClipNotice) {
        transient.update { it.copy(clipNotice = notice) }
        clipNoticeJob?.cancel()
        clipNoticeJob = launchSafe {
            delay(CLIP_NOTICE_MS)
            transient.update { it.copy(clipNotice = null) }
        }
    }

    fun dismissClipNotice() {
        clipNoticeJob?.cancel()
        if (transient.value.clipNotice != null) transient.update { it.copy(clipNotice = null) }
    }

    fun onPasteProgress(progress: Float?) {
        val current = transient.value.pasteProgress
        if (progress == null || current == null || kotlin.math.abs(progress - current) >= 0.02f) {
            transient.update { it.copy(pasteProgress = progress) }
        }
    }

    fun cancelPaste() = bridge.cancelPaste()

    fun onFreshClipPaste() {
        val stored = transient.value.freshClip ?: pasteChipClip.value ?: return
        val state = uiState.value
        bridge.keyFeedback(state.soundEnabled, state.hapticEnabled, KeyFeedback.MODIFIER, state.soundVolume)
        transient.update { it.copy(freshClip = null) }
        onClipPaste(stored)
    }

    // ---------- translation ----------

    val voiceLevel = MutableStateFlow(0f)

    fun setNavSetting(v: Boolean) {
        if (transient.value.navSetting != v) transient.update { it.copy(navSetting = v) }
    }

    fun setNavInset(v: Boolean) {
        if (transient.value.navInset != v) transient.update { it.copy(navInset = v) }
    }

    private fun voiceTag(): String {
        val state = uiState.value
        return VoiceLanguages.tagFor(state.language)
    }

    private fun voiceOptions(): VoiceOptions {
        val state = uiState.value
        val lang = state.language
        val keys = learnedKeys.value
        val bias = learnedWords.value.asReversed()
            .asSequence()
            .filter { it.length > 1 && SuggestionEngine.languageOf(it, lang) == lang }
            .take(VOICE_BIAS_MAX)
            .toList()
        val rank: (String) -> Double = { text ->
            val words = text.split(' ', '\n').filter { it.isNotBlank() }
            if (words.isEmpty()) 0.0
            else words.count { w ->
                w.any { c -> c.isDigit() } || SuggestionEngine.isKnown(w.trim(), lang, keys)
            }.toDouble() / words.size
        }
        return VoiceOptions(
            bias,
            rank,
            if (state.soundEnabled) state.soundVolume.coerceAtLeast(0.4f) else 0f
        )
    }

    fun openVoiceSettings() {
        closeVoice()
        bridge.openVoiceSettings()
    }

    fun openVoice() {
        transient.update {
            it.copy(
                voice = VoiceUi(VoiceStatus.STARTING),
                translate = null,
                clipEdit = null,
                toolbarOpen = false,
                page = KeyboardPage.LETTERS,
                alternates = emptyList()
            )
        }
        translateJob?.cancel()
        bridge.voiceStart(voiceTag(), voiceOptions())
    }

    fun closeVoice() {
        if (transient.value.voice == null) return
        bridge.voiceCancel()
        voiceLevel.value = 0f
        transient.update { it.copy(voice = null) }
    }

    fun toggleVoice() {
        val v = transient.value.voice ?: return
        when (v.status) {
            VoiceStatus.LISTENING, VoiceStatus.STARTING -> bridge.voiceFinish()
            else -> {
                transient.update { st -> st.voice?.let { st.copy(voice = it.copy(status = VoiceStatus.STARTING, text = "")) } ?: st }
                bridge.voiceStart(voiceTag(), voiceOptions())
            }
        }
    }

    fun onVoiceStatus(status: VoiceStatus) {
        if (status != VoiceStatus.LISTENING) voiceLevel.value = 0f
        transient.update { st ->
            st.voice?.let { st.copy(voice = it.copy(status = status, text = if (status == VoiceStatus.LISTENING) it.text else "")) } ?: st
        }
    }

    fun onVoicePartial(text: String) {
        transient.update { st -> st.voice?.let { if (it.text == text) st else st.copy(voice = it.copy(text = text)) } ?: st }
    }

    fun onVoiceLevel(level: Float) {
        voiceLevel.value = level
    }

    private var translateJob: Job? = null
    private var translateKey = ""

    fun openTranslate() {
        closeVoice()
        transient.update { it.copy(translate = TranslateUi(), toolbarOpen = false, page = KeyboardPage.LETTERS, alternates = emptyList()) }
        translateKey = ""
        refreshTranslate(true)
    }

    fun closeTranslate() {
        translateJob?.cancel()
        translateKey = ""
        transient.update {
            it.copy(translate = null, page = if (it.page == KeyboardPage.TRANSLATE) KeyboardPage.LETTERS else it.page)
        }
    }

    fun toggleTranslatePicker() {
        transient.update {
            it.copy(page = if (it.page == KeyboardPage.TRANSLATE) KeyboardPage.LETTERS else KeyboardPage.TRANSLATE, alternates = emptyList())
        }
    }

    fun setTranslateTarget(code: String) {
        launchSafe {
            settingsRepository.setTranslateTarget(code)
            transient.update { if (it.page == KeyboardPage.TRANSLATE) it.copy(page = KeyboardPage.LETTERS) else it }
            translateKey = ""
            refreshTranslate(true)
        }
    }

    fun allowTranslate() {
        launchSafe {
            settingsRepository.setTranslateConsent(true)
            translateKey = ""
            refreshTranslate(true)
        }
    }

    fun retryTranslate() {
        translateKey = ""
        refreshTranslate(true)
    }

    fun applyTranslation() {
        val ui = transient.value.translate ?: return
        if (ui.result.isEmpty() || ui.loading) return
        val state = uiState.value
        hostBridge.keyFeedback(state.soundEnabled, state.hapticEnabled, KeyFeedback.MODIFIER, state.soundVolume)
        hostBridge.replaceFieldText(ui.result)
        closeTranslate()
        refreshSuggestions()
    }

    private fun refreshTranslate(immediate: Boolean) {
        translateJob?.cancel()
        translateJob = launchSafe {
            if (!immediate) delay(350)
            if (transient.value.translate == null) return@launchSafe
            val target = panelData.value.translateTarget
            if (!transient.value.suggestionsAllowed || transient.value.fieldKind != FieldKind.TEXT) {
                translateKey = ""
                transient.update { st -> st.translate?.let { st.copy(translate = TranslateUi()) } ?: st }
                return@launchSafe
            }
            if (!settingsRepository.translateConsentGiven()) {
                translateKey = ""
                transient.update { st -> st.translate?.let { st.copy(translate = TranslateUi(needsConsent = true)) } ?: st }
                return@launchSafe
            }
            val text = withContext(suggestDispatcher) { hostBridge.fieldText() }.trim()
            val key = "$target|$text"
            if (key == translateKey && transient.value.translate?.error == false) return@launchSafe
            if (text.isEmpty()) {
                translateKey = key
                transient.update { st -> st.translate?.let { st.copy(translate = TranslateUi()) } ?: st }
                return@launchSafe
            }
            val cached = TranslateEngine.cached(text, target)
            if (cached != null) {
                translateKey = key
                transient.update { st -> st.translate?.let { st.copy(translate = TranslateUi(text, cached.text, cached.detected)) } ?: st }
                return@launchSafe
            }
            transient.update { st -> st.translate?.let { st.copy(translate = it.copy(source = text, loading = true, error = false)) } ?: st }
            val result = withContext(Dispatchers.IO) { TranslateEngine.translate(text, target) }
            if (transient.value.translate == null) return@launchSafe
            if (result == null) {
                transient.update { st -> st.translate?.let { st.copy(translate = it.copy(loading = false, error = true)) } ?: st }
            } else {
                translateKey = key
                transient.update { st -> st.copy(translate = TranslateUi(text, result.text, result.detected)) }
            }
        }
    }

    fun toggleToolbar() {
        transient.update { it.copy(toolbarOpen = !it.toolbarOpen) }
    }

    fun openPage(page: KeyboardPage) {
        if (page != KeyboardPage.LETTERS) closeVoice()
        transient.update { it.copy(page = page, alternates = emptyList(), emojiSearch = null, clipSearch = null) }
        if (page == KeyboardPage.CLIPBOARD) refreshFieldHasText()
    }

    fun cycleOneHand() {
        val next = when (uiState.value.oneHand) {
            OneHandMode.OFF -> OneHandMode.RIGHT
            OneHandMode.RIGHT -> OneHandMode.LEFT
            OneHandMode.LEFT -> OneHandMode.OFF
        }
        launchSafe { settingsRepository.setOneHand(next) }
    }

    fun setOneHand(mode: OneHandMode) {
        launchSafe { settingsRepository.setOneHand(mode) }
    }

    fun openSettings() = bridge.openSettings()

    fun onClipPaste(text: String) {
        when {
            text.isClipImage() -> bridge.commitImage(text.clipImageName(), text.clipImageMime())
            text.isClipFile() -> bridge.commitFile(text.clipFileName(), text.clipFileMime(), text.clipFileLabel())
            text.isClipLong() -> launchSafe {
                val full = clipboardRepository.fullText(text)?.takeIf { it.isNotEmpty() } ?: text.clipLongPreview()
                if (full.isNotEmpty()) {
                    bridge.commitText(full)
                    if (full.length <= LONG_PASTE_NO_SUGGEST) refreshSuggestions()
                }
            }
            else -> {
                bridge.commitText(text)
                refreshSuggestions()
            }
        }
    }

    fun onClipCopy(stored: String) {
        val state = uiState.value
        bridge.keyFeedback(state.soundEnabled, state.hapticEnabled, KeyFeedback.MODIFIER, state.soundVolume)
        when {
            stored.isClipImage() -> bridge.copyImageToClipboard(stored.clipImageName(), stored.clipImageMime())
            stored.isClipFile() -> bridge.copyFileToClipboard(stored.clipFileName(), stored.clipFileMime(), stored.clipFileLabel())
            stored.isClipLong() -> launchSafe {
                val full = clipboardRepository.fullText(stored)?.takeIf { it.isNotEmpty() } ?: stored.clipLongPreview()
                if (full.isNotEmpty()) bridge.copyLargeTextToClipboard(full)
            }
            else -> bridge.copyToClipboard(stored)
        }
    }

    fun onClipTogglePin(text: String) {
        launchSafe { clipboardRepository.togglePin(text) }
    }

    fun onClipDelete(text: String) {
        launchSafe { clipboardRepository.remove(text) }
    }

    fun onClipEditStart(stored: String) {
        if (stored.isClipImage() || stored.isClipFile()) return
        launchSafe {
            val full = clipboardRepository.fullText(stored) ?: return@launchSafe
            transient.update {
                it.copy(
                    clipEdit = ClipEdit(stored, full),
                    page = KeyboardPage.LETTERS,
                    toolbarOpen = false,
                    alternates = emptyList(),
                    suggestions = emptyList(),
                    literal = "",
                    mathResult = null,
                    freshClip = null
                )
            }
            refreshSuggestions()
        }
    }

    fun onClipEditSave() {
        val edit = transient.value.clipEdit ?: return
        transient.update { it.copy(clipEdit = null, page = KeyboardPage.CLIPBOARD, suggestions = emptyList(), literal = "", mathResult = null) }
        launchSafe { clipboardRepository.replace(edit.key, edit.text) }
    }

    fun onClipEditCancel() {
        transient.update { it.copy(clipEdit = null, page = KeyboardPage.CLIPBOARD, suggestions = emptyList(), literal = "", mathResult = null) }
    }

    fun onCalcTick(delete: Boolean = false) {
        val state = uiState.value
        bridge.keyFeedback(state.soundEnabled, state.hapticEnabled, if (delete) KeyFeedback.DELETE else KeyFeedback.STANDARD, state.soundVolume)
    }

    fun onCalcInsert(text: String) {
        if (text.isEmpty()) return
        val state = uiState.value
        bridge.keyFeedback(state.soundEnabled, state.hapticEnabled, KeyFeedback.MODIFIER, state.soundVolume)
        bridge.commitText(text)
        refreshSuggestions()
    }

    fun onClipClearUnpinned() {
        launchSafe { clipboardRepository.clearUnpinned() }
    }

    private val fieldHasTextFlow = MutableStateFlow(false)
    val fieldHasText: StateFlow<Boolean> = fieldHasTextFlow

    private val clearedFieldFlow = MutableStateFlow<String?>(null)
    val clearedField: StateFlow<String?> = clearedFieldFlow

    private var clearedJob: Job? = null

    fun refreshFieldHasText() {
        launchSafe {
            val has = transient.value.suggestionsAllowed &&
                withContext(Dispatchers.IO) { bridge.fieldText().isNotEmpty() }
            fieldHasTextFlow.value = has
        }
    }

    fun onClearFieldText() {
        launchSafe {
            val current = withContext(Dispatchers.IO) { bridge.fieldText() }
            if (current.isEmpty()) {
                fieldHasTextFlow.value = false
                return@launchSafe
            }
            val state = uiState.value
            bridge.keyFeedback(false, state.hapticEnabled, KeyFeedback.LONG_PRESS)
            clearedFieldFlow.value = current
            bridge.replaceFieldText("")
            lastBefore = ""
            fieldHasTextFlow.value = false
            refreshSuggestions()
            clearedJob?.cancel()
            clearedJob = launchSafe {
                delay(6000L)
                clearedFieldFlow.value = null
            }
        }
    }

    fun onCutFieldText() {
        launchSafe {
            val current = withContext(Dispatchers.IO) { bridge.fieldText() }
            if (current.isEmpty()) return@launchSafe
            clipboardRepository.add(current)
            onClearFieldText()
        }
    }

    fun onUndoClearField() {
        val saved = clearedFieldFlow.value ?: return
        clearedJob?.cancel()
        clearedFieldFlow.value = null
        bridge.replaceFieldText(saved)
        fieldHasTextFlow.value = true
        refreshSuggestions()
    }

    fun onEditAction(action: EditAction) {
        val state = uiState.value
        bridge.keyFeedback(state.soundEnabled, state.hapticEnabled, volume = state.soundVolume)
        bridge.performEdit(action)
    }

    fun onCursorMove(dx: Int, dy: Int) {
        if (dx != 0) bridge.moveCursor(dx)
        if (dy != 0) bridge.moveCursorVertical(dy)
    }

    fun onTrackpadStart() {
        dropTail()
        val state = uiState.value
        bridge.keyFeedback(false, state.hapticEnabled, KeyFeedback.LONG_PRESS)
    }

    private fun setPage(page: KeyboardPage) = transient.update { it.copy(page = page) }

    private fun handleSpace(language: KeyboardLanguage, doubleSpacePeriod: Boolean, before: String) {
        if (doubleSpacePeriod && before.length == 2 && before[1] == ' ' && before[0].isLetterOrDigit()) {
            bridge.deleteBackward()
            bridge.commitText(". ")
            autoCapitalize(language)
        } else {
            bridge.commitText(" ")
            val last = before.lastOrNull()
            if (last != null && last in SENTENCE_END) autoCapitalize(language)
        }
    }

    private fun autoCapitalize(language: KeyboardLanguage) {
        if (!language.cased || !uiState.value.autoCapitalize) return
        transient.update { if (it.shift == ShiftState.OFF) it.copy(shift = ShiftState.ON) else it }
    }

    private fun toggleShift() {
        val now = System.currentTimeMillis()
        val quick = now - lastShiftTap < DOUBLE_TAP_MS
        lastShiftTap = now
        transient.update {
            it.copy(
                shift = when (it.shift) {
                    ShiftState.OFF -> ShiftState.ON
                    ShiftState.ON -> if (quick) ShiftState.LOCKED else ShiftState.OFF
                    ShiftState.LOCKED -> ShiftState.OFF
                }
            )
        }
    }

    private fun consumeOneShotShift() {
        transient.update { if (it.shift == ShiftState.ON) it.copy(shift = ShiftState.OFF) else it }
    }

    private fun canLearn(): Boolean =
        uiState.value.suggestionsEnabled && uiState.value.learnWordsEnabled && transient.value.suggestionsAllowed && transient.value.learningAllowed && transient.value.fieldKind != FieldKind.URL

    private fun normalizeForLearning(word: String): String =
        if (word.firstOrNull()?.code?.let { it < 0x0600 } == true) word.lowercase() else word

    private val learnLock = Any()
    private val pendingWords = ArrayList<String>()
    private val pendingStrong = ArrayList<String>()
    private val pendingSuspects = ArrayList<String>()
    private val pendingPairs = ArrayList<Pair<String, String>>()
    private val pendingChoices = ArrayList<Triple<String, String, Double>>()
    private val pendingProfileWords = ArrayList<String>()
    private val topShown = ConcurrentHashMap<String, String>()
    private var learnFlushJob: Job? = null
    private var learnedNoticeJob: Job? = null

    private fun learnAsync(block: () -> Unit) {
        runCatching { suggestExecutor.execute { runCatching { synchronized(learnLock) { block() } } } }
    }

    private fun scheduleLearnFlush() {
        synchronized(learnLock) {
            learnFlushJob?.cancel()
            learnFlushJob = launchSafe {
                delay(6_000)
                flushLearning()
            }
        }
    }

    fun flushLearning() {
        val words: List<String>
        val strong: List<String>
        val suspects: List<String>
        val pairs: List<Pair<String, String>>
        val choices: List<Triple<String, String, Double>>
        val profileWords: List<String>
        val profile = profileId.value
        synchronized(learnLock) {
            learnFlushJob?.cancel()
            if (pendingWords.isEmpty() && pendingStrong.isEmpty() && pendingSuspects.isEmpty() &&
                pendingPairs.isEmpty() && pendingChoices.isEmpty() && pendingProfileWords.isEmpty()
            ) return
            words = pendingWords.toList()
            strong = pendingStrong.toList()
            suspects = pendingSuspects.toList()
            pairs = pendingPairs.toList()
            choices = pendingChoices.toList()
            profileWords = pendingProfileWords.toList()
            pendingWords.clear()
            pendingStrong.clear()
            pendingSuspects.clear()
            pendingPairs.clear()
            pendingChoices.clear()
            pendingProfileWords.clear()
        }
        viewModelScope.launch(Dispatchers.Default + safeHandler) {
            val fresh = learnedWordsRepository.learnAndRank(words, pairs, strong, suspects, choices, profile, profileWords)
            if (fresh.isNotEmpty()) showLearned(fresh)
        }
    }

    private fun showLearned(words: List<String>) {
        transient.update { it.copy(learnedNotice = words.take(LEARNED_NOTICE_MAX)) }
        learnedNoticeJob?.cancel()
        learnedNoticeJob = launchSafe {
            delay(LEARNED_NOTICE_MS)
            transient.update { it.copy(learnedNotice = null) }
        }
    }

    fun undoLearned() {
        val words = transient.value.learnedNotice ?: return
        learnedNoticeJob?.cancel()
        transient.update { it.copy(learnedNotice = null) }
        viewModelScope.launch(Dispatchers.Default + safeHandler) { learnedWordsRepository.removeWords(words) }
    }

    private fun scriptCodeOf(script: Script): Int = when (script) {
        Script.ARABIC -> 1
        Script.LATIN -> 2
        else -> 0
    }

    private fun isTypoLike(word: String, lang: KeyboardLanguage): Boolean {
        val lower = word.lowercase()
        return SuggestionEngine.corrections(word, lang, learnedKeys.value, limit = 2, context = "").any {
            val c = it.lowercase()
            c != lower && kotlin.math.abs(c.length - lower.length) <= 1 && editDistance(lower, c) <= 1
        }
    }

    private fun retractPending(word: String) {
        val n = normalizeForLearning(word)
        synchronized(learnLock) {
            pendingWords.removeAll { it == n }
            pendingStrong.removeAll { it == n || it == word }
            pendingSuspects.removeAll { it == n }
            pendingPairs.removeAll { it.second == n }
            pendingProfileWords.removeAll { it == word }
        }
    }

    private fun learnStrong(word: String) {
        if (!canLearn() || !LearnFilter.acceptable(word)) return
        rememberSession(word)
        synchronized(learnLock) { pendingStrong.add(word) }
        flushLearning()
    }

    private fun settleChoice(finalWord: String) {
        if (topShown.isEmpty()) return
        val finalKey = BigDictionary.key(finalWord)
        val entries = topShown.entries.map { it.key to it.value }.sortedBy { it.first.length }
        topShown.clear()
        val first = entries.firstOrNull { it.first.length >= 2 && finalKey.startsWith(it.first) } ?: return
        if (first.second != finalKey) {
            synchronized(learnLock) {
                pendingChoices.add(Triple(first.first, first.second, -0.5))
                pendingChoices.add(Triple(first.first, finalKey, 0.5))
            }
        }
    }

    private fun recordChoice(prefix: String, chosen: String, shown: List<String>) {
        val prefixKey = BigDictionary.key(prefix)
        val chosenKey = BigDictionary.key(chosen.substringBefore(' '))
        topShown.clear()
        if (prefixKey.isEmpty() || chosenKey.isEmpty() || !chosenKey.startsWith(prefixKey)) return
        synchronized(learnLock) {
            pendingChoices.add(Triple(prefixKey, chosenKey, 1.0))
            val index = shown.indexOf(chosen)
            for (i in 0 until index) {
                val other = shown[i]
                if (other.contains(' ')) continue
                val otherKey = BigDictionary.key(other)
                if (otherKey.isNotEmpty() && otherKey != chosenKey && otherKey.startsWith(prefixKey)) {
                    pendingChoices.add(Triple(prefixKey, otherKey, -0.5))
                }
            }
        }
        scheduleLearnFlush()
    }

    private fun learnWord(word: String, before: String? = null) {
        if (!canLearn()) return
        if (word.length == 2) {
            val shortLang = SuggestionEngine.languageOf(word, uiState.value.language)
            if (LearnFilter.scriptOfWord(word) == 1 && SuggestionEngine.isKnown(word, shortLang, learnedKeys.value)) {
                settleChoice(word)
                synchronized(learnLock) { pendingProfileWords.add(word) }
                scheduleLearnFlush()
            }
            return
        }
        if (word.length < 3) return
        settleChoice(word)
        if (!LearnFilter.acceptable(word)) return
        synchronized(learnLock) { pendingProfileWords.add(word) }
        if (before != null && LearnFilter.looksLikeName(word, before)) {
            rememberSession(word)
            synchronized(learnLock) { pendingStrong.add(word) }
            flushLearning()
            return
        }
        val normalized = normalizeForLearning(word)
        val lang = SuggestionEngine.languageOf(word, uiState.value.language)
        val speed = uiState.value.learnSpeed
        when {
            !BigDictionary.isLoaded(lang) -> {
                if (speed == LearnSpeed.FAST) {
                    synchronized(learnLock) { pendingStrong.add(normalized) }
                    rememberSession(word)
                } else synchronized(learnLock) { pendingWords.add(normalized) }
            }
            SuggestionEngine.isKnown(word, lang, learnedKeys.value) -> synchronized(learnLock) { pendingWords.add(normalized) }
            speed == LearnSpeed.FAST -> {
                synchronized(learnLock) { pendingStrong.add(normalized) }
                rememberSession(word)
            }
            isTypoLike(word, lang) || speed == LearnSpeed.CAREFUL -> synchronized(learnLock) { pendingSuspects.add(normalized) }
            else -> {
                synchronized(learnLock) { pendingStrong.add(normalized) }
                rememberSession(word)
            }
        }
        scheduleLearnFlush()
    }

    private fun learnPair(before: String, typed: String, word: String) {
        if (!canLearn() || !uiState.value.learnNextWords || word.length < 2) return
        val rest = before.dropLast(typed.length)
        if (!rest.endsWith(' ')) return
        val prev = SuggestionEngine.currentWord(rest.trimEnd(' '))
        if (prev.isEmpty()) return
        val next = normalizeForLearning(word)
        val before2 = rest.trimEnd(' ').dropLast(prev.length)
        val prev2 = if (before2.endsWith(' ')) SuggestionEngine.currentWord(before2.trimEnd(' ')) else ""
        synchronized(learnLock) {
            pendingPairs.add(prev to next)
            if (prev2.isNotEmpty()) pendingPairs.add("${BigDictionary.key(prev2)} ${BigDictionary.key(prev)}" to next)
            if (prev2.isNotEmpty()) {
                val before3 = before2.trimEnd(' ').dropLast(prev2.length)
                val prev3 = if (before3.endsWith(' ')) SuggestionEngine.currentWord(before3.trimEnd(' ')) else ""
                if (prev3.isNotEmpty()) {
                    pendingPairs.add("${BigDictionary.key(prev3)} ${BigDictionary.key(prev2)} ${BigDictionary.key(prev)}" to next)
                }
            }
        }
        scheduleLearnFlush()
    }

    private fun setSuggestions(list: List<String>, literal: String, math: MathResult?) {
        transient.update {
            if (it.suggestions == list && it.literal == literal && it.mathResult == math) it
            else it.copy(suggestions = list, literal = literal, mathResult = math)
        }
    }

    private var refreshJob: Job? = null
    private var lastRefreshRequest = 0L

    private val suggestExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "semo-suggest").apply { priority = Thread.NORM_PRIORITY - 1 }
    }
    private val suggestDispatcher = suggestExecutor.asCoroutineDispatcher()

    init {
        com.semo.keyboard.domain.logic.NeuralLm.onResult = { launchSafe { refreshSuggestions() } }
    }

    override fun onCleared() {
        com.semo.keyboard.domain.logic.NeuralLm.onResult = null
        suggestExecutor.shutdown()
        super.onCleared()
    }

    private fun refreshSuggestions() {
        refreshJob?.cancel()
        val now = android.os.SystemClock.uptimeMillis()
        val burst = now - lastRefreshRequest < 70L
        lastRefreshRequest = now
        refreshJob = launchSafe {
            delay(if (burst) 55L else 30L)
            val state = uiState.value
            val t = transient.value
            if (!t.suggestionsAllowed || (!state.suggestionsEnabled && !state.mathResults)) {
                setSuggestions(emptyList(), "", null)
                return@launchSafe
            }

            val result = withContext(suggestDispatcher) { computeSuggestions(state, t) } ?: return@launchSafe
            if (result.clearSwipe) clearSwipe()
            setSuggestions(result.list, result.literal, result.math)
        }
    }

    private class SuggestionResult(
        val list: List<String>,
        val literal: String,
        val math: MathResult?,
        val clearSwipe: Boolean
    )

    private fun computeSuggestions(state: KeyboardUiState, t: LocalState): SuggestionResult? {
        val before = bridge.textBeforeCursorWithin(80, SUGGEST_READ_MS, false) ?: return null
        noteRead(before)

        if (state.mathResults) {
            val math = MathEvaluator.detect(before)
            if (math != null) return SuggestionResult(emptyList(), "", math, false)
        }
        if (!state.suggestionsEnabled) return SuggestionResult(emptyList(), "", null, false)

        var clear = false
        val swipe = t.swipeWord
        if (swipe != null) {
            if (before.endsWith("$swipe ")) return SuggestionResult(t.swipeAlternates.filter { allowed(it) }, "", null, false)
            clear = true
        }

        val word = SuggestionEngine.currentWord(before)
        if (word.isNotEmpty() && LinkGuard.endsInLink(before)) return SuggestionResult(emptyList(), "", null, clear)
        if (state.smartWriting && KeyboardLanguage.ARABIC in state.enabledLanguages) {
            val token = Arabizi.trailingToken(before)
            if (token.isNotEmpty() && token.length > word.length && Arabizi.hasDigitSignal(token)) {
                if (!BigDictionary.isLoaded(KeyboardLanguage.ARABIC)) DictionaryManager.ensureLoaded(KeyboardLanguage.ARABIC)
                val ar = Arabizi.candidates(token, 3).filter { allowed(it) }
                if (ar.isNotEmpty()) return SuggestionResult(ar, token, null, clear)
            }
        }
        if (word.isEmpty()) {
            val trimmed = before.trimEnd()
            val atStart = trimmed.isEmpty() || trimmed.last() in SENTENCE_END

            val prevWord = if (!atStart && before.endsWith(" ")) SuggestionEngine.currentWord(trimmed) else ""
            val emoji = if (state.suggestEmojis && prevWord.isNotEmpty()) EmojiSuggestions.forWord(prevWord) else null
            val base = when {
                atStart -> {
                    val lang = state.language
                    (NgramModel.starters(lang, 3 + SUGGEST_EXTRA) + SuggestionEngine.starters(lang))
                        .distinctBy { it.lowercase() }.filter { allowed(it) }.take(3)
                }
                state.nextWord -> {
                    val lang = if (prevWord.isNotEmpty()) SuggestionEngine.languageOf(prevWord, state.language) else state.language
                    if (prevWord.isNotEmpty()) {
                        val ctx = lastWords(trimmed, 3)
                        val prev2 = if (ctx.size >= 2) ctx[ctx.size - 2] else ""
                        val prev3 = if (ctx.size >= 3) ctx[ctx.size - 3] else ""
                        val words = NextWordModel.predict(prevWord, lang, learnedBigrams.value, 3 + SUGGEST_EXTRA, prev2, prev3)
                            .filter { allowed(it) }.take(3)
                        val withPhrase = if (words.isNotEmpty()) {
                            val phrase = fitPhrase(NextWordModel.phrase(lang, learnedBigrams.value, ctx, words[0], 4))
                                ?.takeIf { allowed(it) }
                            if (phrase != null) listOfNotNull(words[0], phrase, words.getOrNull(1)) else words
                        } else words
                        withPhrase.ifEmpty { SuggestionEngine.starters(lang).filter { allowed(it) } }
                    } else SuggestionEngine.starters(lang).filter { allowed(it) }
                }
                else -> emptyList()
            }
            topShown.clear()
            val scoped = LearnFilter.keepSameScript(base, prevWord.ifEmpty { null }, scriptCodeOf(state.language.script))
            return SuggestionResult(if (emoji != null) listOf(emoji) + scoped.take(2) else scoped.take(3), "", null, clear)
        }
        val language = SuggestionEngine.languageOf(word, state.language)
        val ctxWords = lastWords(before.dropLast(word.length), 2)
        val ctxPrev = ctxWords.lastOrNull() ?: ""
        val ctxPrev2 = if (ctxWords.size >= 2) ctxWords[0] else ""
        var completions = SuggestionEngine.suggest(
            word, language, learnedWords.value, limit = 3 + SUGGEST_EXTRA,
            context = ctxPrev, bigrams = learnedBigrams.value, context2 = ctxPrev2, rank = rank.value
        ).filter { !it.equals(word, ignoreCase = true) && allowed(it) }.take(3)
        if (word.length >= 2 && completions.isNotEmpty()) topShown[BigDictionary.key(word)] = BigDictionary.key(completions[0])

        if (completions.size < 2 && state.spellCheck) {
            completions = (completions + SuggestionEngine.corrections(word, language, learnedKeys.value, limit = 2 + SUGGEST_EXTRA, context = ctxPrev)
                .filter { allowed(it) })
                .distinctBy { it.lowercase() }
        }
        val learnedFix = learnedFixes.value[word.lowercase()]?.let { caseLike(word, it) }?.takeIf { it != word && allowed(it) }
        if (learnedFix != null) completions = (listOf(learnedFix) + completions).distinctBy { it.lowercase() }
        completions = LearnFilter.keepSameScript(completions, word, 0)

        var list = completions.take(2)
        if (completions.isNotEmpty() && state.nextWord) {
            val phrase = fitPhrase(NextWordModel.phrase(language, learnedBigrams.value, ctxWords, completions[0], 4))
                ?.takeIf { allowed(it) }
            if (phrase != null) list = listOf(completions[0], phrase)
        }
        if (state.smartWriting && language.script == Script.LATIN &&
            KeyboardLanguage.ARABIC in state.enabledLanguages && Arabizi.looksArabizi(word)
        ) {
            val signal = Arabizi.hasDigitSignal(word)
            if (signal || !SuggestionEngine.isKnown(word, language, learnedKeys.value)) {
                if (!BigDictionary.isLoaded(KeyboardLanguage.ARABIC)) DictionaryManager.ensureLoaded(KeyboardLanguage.ARABIC)
                val ar = Arabizi.candidates(word, 2).filter { allowed(it) }
                if (ar.isNotEmpty()) {
                    list = if (signal) ar.take(1) + list.take(1) else if (list.size < 2) list + ar.take(1) else list
                }
            }
        }
        val emoji = if (state.suggestEmojis) EmojiSuggestions.forWord(word) else null
        return SuggestionResult(if (emoji != null) list.take(1) + emoji else list, word, null, clear)
    }

    private fun lastWords(text: String, n: Int): List<String> {
        val out = ArrayList<String>()
        var rest = text.trimEnd(' ')
        while (out.size < n && rest.isNotEmpty()) {
            val w = SuggestionEngine.currentWord(rest)
            if (w.isEmpty()) break
            out.add(0, w)
            rest = rest.dropLast(w.length).trimEnd(' ')
        }
        return out
    }

    private fun fitPhrase(words: List<String>): String? {
        val out = StringBuilder()
        var count = 0
        for (w in words) {
            val add = if (out.isEmpty()) w.length else w.length + 1
            if (out.length + add > 24) break
            if (out.isNotEmpty()) out.append(' ')
            out.append(w)
            count++
        }
        return if (count >= 2) out.toString() else null
    }

    private companion object {
        const val SMART_FIX_WINDOW = 400
        const val FALLBACK_KEEP = 80
        const val FALLBACK_MAX_AGE_MS = 6000L
        const val WATCH_PREFIX = 12
        const val BS_REPEAT_GAP_MS = 120L
        const val BS_WORD_AFTER = 22
        const val SMART_OPENERS = "([{<\u201C\u2018\u2013\u2014"
        const val TRACK_GAP_MS = 250L
        const val MANUAL_FIX_WEIGHT = 2
        val SMART_WORD_REGEX = Regex("[\\p{L}\\p{M}'\u2019]+")
        val SENTENCE_BOUNDARY = charArrayOf('.', '!', '?', '\u061F', '\n')
        const val GLUE_BEFORE = "@#/_:.-"
        const val GLUE_AFTER = "@/_:"
        val ARABIC_QUESTION_REGEX = Regex("(?<=[\\u0600-\\u06FF])\\?")
        val ARABIC_COMMA_REGEX = Regex("(?<=[\\u0600-\\u06FF]),")
        val MULTI_SPACE_REGEX = Regex("[ \\t]{2,}")
        val SPACE_BEFORE_PUNCT_REGEX = Regex("[ \\t]+(?=[.,!?\u061F\u060C])")
        val CAPITAL_REGEX = Regex("(^|[.!?]\\s+)(\\p{Ll})(?=[\\p{Ll}'\u2019]*(?:[^\\p{L}\\p{N}'\u2019.@/:_]|$))")
        val SENTENCE_END = setOf('.', '!', '?', '؟')
        const val AUTO_SPACE_PUNCT = ".,!?;:،؛؟"
        const val SPACE_AFTER_PUNCT = ".,!?،؟"
        const val AUTOCORRECT_TRIGGERS = ".,!?;:)\"؟،"
        const val NON_WORD_END_SYMBOLS = "+×÷=*%^<>~|#"
        const val MAX_RECENT_EMOJIS = 32
        const val MAX_OPEN_PAIRS = 8
        val PAIRS = mapOf("(" to ")", "[" to "]", "{" to "}", "\"" to "\"")
        const val MAX_FAVORITE_EMOJIS = 60
        const val EMOJI_RESULT_MAX = 48
        const val EMOJI_QUERY_MAX = 24
        const val CLIP_SEARCH_MAX = 30
        const val CLIP_QUERY_MAX = 40
        const val HOT_READ_MS = 80L
        const val WORD_END_READ_MS = 120L
        const val EDIT_READ_MS = 120L
        const val SUGGEST_READ_MS = 400L
        const val FRESH_CLIP_MS = 180_000L
        const val CLIP_NOTICE_MS = 7_000L
        const val LEARNED_NOTICE_MS = 4_000L
        const val LEARNED_NOTICE_MAX = 4
        const val LONG_PASTE_NO_SUGGEST = 4_000
        const val CLIP_EDIT_MAX = 1_000_000
        const val VOICE_BIAS_MAX = 120
        const val DOUBLE_TAP_MS = 350L
        const val SUGGEST_EXTRA = 3
        const val REMOVED_NOTICE_MS = 4000L
    }
}

class KeyboardViewModelFactory(
    private val settingsRepository: SettingsRepository,
    private val clipboardRepository: ClipboardRepository,
    private val learnedWordsRepository: LearnedWordsRepository,
    private val shortcutsRepository: ShortcutsRepository,
    private val bridge: InputBridge
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        KeyboardViewModel(settingsRepository, clipboardRepository, learnedWordsRepository, shortcutsRepository, bridge) as T
}
