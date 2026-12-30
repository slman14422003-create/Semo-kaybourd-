---
name: semo-keyboard
description: Working notes for the Semo Keyboard Android project (Kotlin, Compose, IME). Read before changing keyboard UI, toolbar, settings or suggestions.
---

# Project
- Package com.semo.keyboard, IME service in ime/SemoKeyboardService.kt, UI in ui/keyboard (KeyboardScreen, Panels, CalcPanel, TranslatePanel), state in ui/keyboard/KeyboardViewModel.kt, models in domain/model/KeyModels.kt, prefs in data/SettingsRepository.kt.
- Full history of earlier tasks is in TASKS_LOG.md.
- Rules from the owner: never create README.md; code files contain code only, no Arabic text or comments; UI text goes through string resources (values and values-ar).

# Task log
## Translation feature (v3.3.0, versionCode 24)
- Translate via Google endpoint (translate.googleapis.com gtx, fallback clients5.google.com), auto-detect source, any target from a 100+ language list: domain/logic/TranslateEngine.kt (TranslateEngine, TranslateLanguages), 64-entry LRU cache.
- New ToolbarItem.TRANSLATE and KeyboardPage.TRANSLATE (language picker). Toolbar item is appended once for existing users via TOOLBAR_TRANSLATE_SEEN.
- Translate bar replaces the top strip while active: target-language chip (opens picker), translated text pill (tap to replace field text), close button. Defined in ui/keyboard/TranslatePanel.kt, shown by the strip Crossfade in KeyboardScreen.
- ViewModel: openTranslate, closeTranslate, toggleTranslatePicker, setTranslateTarget, retryTranslate, applyTranslation, refreshTranslate (350ms debounce, triggered from onCursorMoved). Disabled in password, email and URL fields (suggestionsAllowed false) so text is never sent.
- InputBridge gained fieldText() and replaceFieldText(); implemented in the service with batch edit.
- Settings keys: translate_target, translate_recents (max 6), toolbar_translate_seen. Icon: drawable/ic_tool_translate.xml.
- Not yet verified by a Gradle build; check CI output first if something fails.

## Lag fixes (v3.3.1, versionCode 25)
- Picking a suggestion word from the strip froze the UI: explicit field reads on the main thread waited up to 1200ms. Now EXPLICIT_READ_MS is 250ms, the ViewModel uses readBefore() (120ms read, falls back to the last text computed by computeSuggestions via lastBefore).
- Suggestion pick and auto-correct now use InputBridge.replaceBeforeCursor(deleteCount, text): one batch edit instead of separate delete and commit calls.
- Translation field replace runs on ioHandler; fieldText() read uses its own 1500ms budget on a background dispatcher.
- Checked and left as is: clipboard capture, screenshot capture and ClipboardRepository.prepare already run off the main thread.

## iOS motion pass (v3.4.0, versionCode 26)
- Motion tokens in ui/anim/AnimScale.kt: IosEaseInOut, IosEaseOut, IosPush (cubic-bezier 0.32,0.72,0,1), damping constants. scaledTween default easing is now IosEaseInOut.
- Springs retuned with little or no overshoot (damping 0.72 to 1.0): key preview, alternates bubble, toolbar icon pop, press scale (0.9), emoji panel, calc pulse and keys, language switch slide.
- Page transitions in the keyboard use IosPush slides plus IosEaseOut fades; emoji category scroll 450ms IosPush.
- Settings navigation: 480ms IosPush push/pop with 30% parallax on the page underneath.
- ui/anim/IosControls.kt: IosIndication (gray press highlight that fades out, replaces Material ripple app-wide via SemoAppTheme) and IosSwitch (51x31 track, spring thumb with press stretch) used by SwitchRow and toolbar rows.
- Not yet verified by a Gradle build.

## Prediction, Arabic autocorrect and themes (v3.5.0, versionCode 27)
- domain/logic/ArabicText.kt: ModelVersion (bumped when dictionaries or n-gram models load), LruCache, Arabic clitic and suffix stripping (stems), canonicalHamza (restores hamza forms of common dictionary words, length 4+).
- SuggestionEngine: suggest/corrections/smartFix are wrapped by LRU caches keyed by language, text, context, ModelVersion and identity of learned collections. Arabic: completion with attached prefixes (و ف ب ل ك ال وال بال ...), isKnown understands prefixes and pronoun suffixes (fewer false corrections), smartFix fixes the stem under a prefix and restores hamza, ending ه offers the ة variant as a suggestion only.
- NextWordModel.predict is cached the same way.
- AutoCorrect table: about 40 more Arabic entries (hamza forms, common typos, set phrases).
- Themes: KeyboardTheme enum (IOS, MIDNIGHT, OCEAN, FOREST, ROSE, SUNSET, LAVENDER, GRAPHITE, MINT), each with light and dark palette in ui/theme/SemoTheme.kt via semoColors(style, dark, theme). Stored as keyboard_theme. Picker with live preview and cards in ui/settings/ThemePicker.kt, shown first in the Appearance page; the old light/dark selector is labelled as mode.
- Not yet verified by a Gradle build.

## App language, cache cycle, backup, smoother pages (v3.6.0, versionCode 28)
- App language (Arabic, English, System): AppLanguage enum, stored as app_language. ui/AppStrings.kt: AppLang (state, loads assets/strings_en.json), L(arabicText) returns the English text when the app language is English, appString(resId) reads a string resource in the chosen app language. All Arabic literals in settings, onboarding, MainActivity and UpdateManager are wrapped with L(); template strings wrap each Arabic chunk. To add a new UI string: use string resources (values and values-ar) with appString, or wrap an Arabic literal with L() and add the English line to assets/strings_en.json. Layout direction follows the language (Ltr for English).
- Language picker: AppLanguageBlock in ui/settings/AppSettingsExtras.kt (three tiles), first section on the home page.
- Cache: data/CacheCleaner.kt clears in-memory caches (suggestions, corrections, next word, translation) and files in cacheDir/externalCacheDir older than 30 minutes every 6 hours, driven by SemoKeyboardService.startCacheCycle using last_cache_clear. Toggle auto_cache_clear and a clear-now button are in Appearance, section Performance. User data is never touched.
- Backup: data/BackupManager.kt exports and imports the whole DataStore as JSON (settings, learned words and pairs, ignored corrections, shortcuts); excludes clipboard history, onboarding flag and cache timestamp. UI in the About page (BackupBlock) using the system file picker.
- Fixed: resetToDefaults used to wipe learned words, shortcuts and clipboard because they live in the same DataStore; it now keeps them (KEEP_ON_RESET) plus app language.
- Keyboard page transitions use one timing family (fade 240ms, slide 360ms IosPush, exit fade 100ms); emoji font-support list is prewarmed on a background thread at service start to avoid a hitch on first open.
- Not yet verified by a Gradle build.

## Voice typing: dialects, offline packs, better capture (v3.8.0, versionCode 30)
- VoiceDialect enum (KeyModels.kt) with Arabic region tags; settings keys voice_dialect and voice_offline_first. VoiceLanguages.tagFor takes the dialect (AUTO follows device region).
- VoiceOptions (offlineFirst, bias words, rank function) is passed through InputBridge.voiceStart. The view model builds bias strings from learned words and a rank function from SuggestionEngine.isKnown.
- VoiceInput: asks for 8 alternatives, re-ranks them by recognizer confidence plus dictionary match, sends EXTRA_BIASING_STRINGS, can use the on-device recognizer first and falls back to online (and the reverse on network errors).
- Settings page SettingsPage.VOICE (ui/settings/VoiceSettings.kt): dialect list, prefer-offline switch, per-language pack status and download. The voice bar opens it on NETWORK or UNAVAILABLE via InputBridge.openVoiceSettings and SettingsDeepLink.
- Navigation-buttons mode: height and inset math in KeyboardScreen made non-throwing. Root cause of the reported crash not reproduced without a stack trace.
- Not yet verified by a Gradle build.

## Built-in Arabic voice engine, navigation mode detection, bigger Arabic autocorrect (v3.9.0, versionCode 31)
- Problem: Google offline Arabic pack shows "not available on this device" (ar-SY) on some phones, and the system recognizer cannot be forced to install it.
- Fix: ime/VoskModelManager.kt downloads the open-source Vosk Arabic model vosk-model-ar-mgb2-0.4 (Apache 2.0, about 333 MB zip) from https://alphacephei.com/vosk/models/ with resume, unpacks it to filesDir/vosk/ar (zip-slip guarded, .ready marker) and exposes StateFlow<VoskState>. The process-level scope keeps downloading when the settings screen closes.
- ime/VoskVoice.kt records with AudioRecord (16 kHz mono, VOICE_RECOGNITION), feeds org.vosk.Recognizer, posts partial/final text and mic level through VoiceInput.Callback. Model is released 90 s after the last use (VoskModelManager.idle).
- ime/VoiceInput.kt: for Arabic tags uses the built-in engine when the model is installed and (voice_builtin_first is on, or the system recognizer is unavailable, language unsupported, or network/offline failed). New setting voice_builtin_first (SemoSettings, KeyboardUiState, VoiceOptions.builtinFirst).
- Settings page Voice typing has a new section "Built-in Arabic engine" (download, cancel, delete, prefer switch); strings voice_builtin_* in values and values-ar.
- Dependency com.alphacephei:vosk-android:0.3.75 (pulls JNA). ProGuard keeps org.vosk and com.sun.jna.
- Limits: standard Arabic works best, dialects less; big model needs RAM and about 1 GB free storage; no checksum is enforced (size check plus structure check am/final.mdl).
- Navigation mode: util/NavigationMode.kt votes between Samsung navigation_bar_gesture_while_hidden, Settings.Secure navigation_mode and config_navBarInteractionMode; KeyboardScreen also treats tappable inset or an edge-to-edge nav inset of 40dp or more as button mode. In button mode the utility row (globe and hide button) is not drawn, the globe moves into the bottom letter row and the system back/hide arrow is the only hide control. Gesture mode is unchanged.
- Arabic autocorrect: the Arabic table moved out of code into assets/dict/ar_fix.txt (about 1,680 tab-separated pairs: hamza on alef, wrong hamza before forms VII to X, ta marbuta, alef maqsura, hamza on waw and ya, fixed phrases, thanks to the generator kept outside the project). AutoCorrect.attach(context) loads it from the service onCreate. Prefix handling (و ب ل ك, وب ول وك, لل) only for stems of 4 or more letters so valid words such as واحد, واضح, فاخر stay untouched.
- ArabicText.endingFix: dictionary-aware ه to ة (only when the ة form is more frequent than the stem) and ي to ى. SuggestionEngine.smartFix for Arabic is skipped until the dictionary has at least 3,000 words, to avoid false corrections with the tiny built-in list.
- Deliberately not mapped (ambiguous): انه انها انك انني, اعداد, احياء, اشكال, اشعار, امسك, انهار, and words whose ه form is a common pronoun form (عمله, دوره, كسره...).
- Not yet verified by a Gradle build; check CI output first if something fails.

## Clipboard fixes, voice cues, bar and toolbar design (v3.9.2, versionCode 33)
- Screenshots: MediaStore query uses a Bundle with QUERY_ARG_LIMIT (LIMIT inside sortOrder is rejected on Android 11+ and was swallowed by runCatching). ContentObserver on MediaStore.Images in SemoKeyboardService triggers captureScreenshot with retries; lastShotId is set only after a successful save.
- Clipboard capture: lastCapturedClip and lastClipTs are set only after ClipboardRepository.add succeeds; failure counter CLIP_MAX_FAILS; longer read retries. MAX_TEXT_LENGTH is 1,000,000. Long-text cards show a length badge.
- Voice cues: res/raw/voice_start, voice_end, voice_cancel; ime/VoiceCues.kt (VoiceCuePlayer, SystemBeepMuter). VoiceInput.beginWithCue delays recognition 170ms; cancelByUser plays the cancel cue; VoiceOptions.cueVolume comes from the key sound setting. SystemBeepMuter mutes only STREAM_MUSIC in short windows.
- UI: BarWidgets.kt has rememberBarEnter, barEntrance, BarCapsule, BarCloseButton shared by TranslateBar and VoiceBar. KeyboardScreen.StripIconButton takes tint and active; toolTint(item) holds the per-tool colors.
- Not yet verified by a Gradle build.

## Ideas for next steps
- Optional per-app or per-field source language override; swap button; translate selected text only.

## Icon hiding fix, permanent word removal from suggestions (v3.9.4, versionCode 35)
- Hide icon root cause: since Android 10 the launcher shows a synthesized icon (opens App info) for any non-system app that requests permissions and has a launcher activity enabled by default in the manifest, even if that activity is disabled at runtime. The LAUNCHER alias (.ui.MainActivityLauncher) is now android:enabled="false" in the manifest and is switched on at runtime only while the icon should show. AppIconVisibility.isIconVisible is true only for COMPONENT_ENABLED_STATE_ENABLED; setIconVisible skips no-op writes.
- MainActivity keeps MAIN + category INFO so the installer Open button and App info Open button still work without a launcher entry.
- SettingsRepository.syncAppIcon() applies the saved hide_app_icon value; called from MainActivity.onCreate and SemoKeyboardService.onCreate (background). setHideAppIcon applies the state immediately. The old LaunchedEffect in PrivacyPage was removed.
- Existing installs: after updating, an icon that was never hidden reappears once the app or the keyboard has started once. Some launchers need a restart to drop the old synthesized icon.
- Suggestion bar: long press on a suggestion or on the typed word removes it for good. LearnedWordsRepository gets blocked_words (blocked flow, blockWord returns a BlockSnapshot, restore, unblockWord, clearBlocked); blockWord deletes the word and its bigram pairs from learning, learnBatch skips blocked words. blocked_words is kept on reset and included in backup.
- KeyboardViewModel: blockedKeys + optimisticBlocked, allowed() filters starters, next-word, completions, corrections, phrases, swipe alternates and auto-correct targets; limits are raised by SUGGEST_EXTRA so the bar stays full. removeSuggestion, undoRemoveSuggestion, dismissRemoved; the notice auto-dismisses after 4 s or on the next key.
- Strip UI (KeyboardScreen): SuggestionCell with press highlight, tap and long press through detectTapGestures, font shrink for long phrases, accessibility long-click label; RemovedNotice (trash icon, message, Undo pill, countdown line) crossfades in place of the slots. Strings suggest_* and blocked_* in values and values-ar; keyboardString() picks the keyboard language.
- Settings, Dictionary page: new section listing removed words with Restore and Restore all.
- Not yet verified by a Gradle build.

## Memory trim, calmer animations, new icon (v3.9.5, versionCode 36)
- VoskModelManager: idle release 20s, busy flag, trim() called from SemoKeyboardService.onTrimMemory (UI_HIDDEN and above) together with CacheCleaner.clearMemory().
- TranslatePanel: language chip pulse only runs while loading. KeyboardScreen: key background color is read in the draw phase (drawBehind plus drawOutline).
- Icon: keycap with voice waveform and spacebar pill on a violet gradient; drawables ic_launcher_background, ic_launcher_foreground, ic_launcher_monochrome (outline keycap plus waveform) and ic_logo.
- Not yet verified by a Gradle build.

## Paste, clipboard and lifecycle fixes (v3.9.6, versionCode 37)
- Long paste: SemoKeyboardService.commitChunked runs under pasteMutex, always ends the batch edit in finally, and on failure sends only the unsent remainder through the clipboard.
- Clipboard capture: multi-item clips are joined, HTML conversion is size-guarded, U+FFFC is stripped, CRLF and CR become LF, duplicate key is FNV-64. Long items with a missing file paste their preview; editing keeps up to ClipboardRepository.MAX_TEXT_LENGTH.
- ClipboardRepository.pruneOrphans (with retain on both stores) runs from the cache cycle.
- onDestroy cancels clipJob and clears all mainHandler callbacks; MainActivity icon sync uses lifecycleScope.
- Removed unused code: dismissFreshClip, DictionaryManager.isAvailable/hasDownloaded, the voiceBuiltinFirst chain, VoiceOptions.builtinFirst, PasteGreen, two damping constants, ARABIC_LABEL, voice_builtin_pref strings, seven drawables, unused imports.
- Not yet verified by a Gradle build.

## Arabic correction, learning and smart writing (v3.17.0, versionCode 52)
- Spell stack: domain/logic/KeyProximity.kt (weighted edit cost), SpellIndex.kt (deletion index per language, built lazily and warmed in DictionaryManager.load), SpellFix.kt (rank and autoFix with previous-word context). SuggestionEngine.corrections and smartFix delegate to it.
- SentenceRules.kt reads assets/dict/ar_rules.txt (tab separated wrong and right phrases, up to 4 tokens) and also provides dedupe, spacing and finishQuestion. Attached in SemoKeyboardService next to AutoCorrect.attach.
- Manual-edit learning lives in KeyboardViewModel (EditWatch, trackEditStart, finishEditWatch, learnManualEdit). learnFix(weight = 2) makes it trusted at once. Throttled by TRACK_GAP_MS.
- Arabizi.kt turns Latin letters and digits 2 3 5 7 8 9 into Arabic suggestions using BigDictionary.hasPrefix; gated by the smartWriting setting (string resources smart_writing_*).
- DictionaryManager.BASE_URLS lists mirrors; assets/dict/ar_extra.txt is merged after ar_core.
- Not yet verified by a Gradle build.

## Clipboard rewrite: files, big text, faster paste (v3.21.0, versionCode 56)
- ClipboardRepository now sits on SQLite (data/ClipDb.kt, one row per item); public API and stored key formats unchanged; one-time migration from the old clipboard_items DataStore key. No Room on purpose (no new dependency or KSP).
- New item kind: file (domain/model/KeyModels.kt clipFileKey and helpers, ClipKind.FILE, data/ClipFileStore.kt). Any non-image, non-text content URI is copied to filesDir/clip_files. Paste uses commitContent when the field accepts the mime, else copies a FileProvider URI to the clipboard and toasts (clip_file_copied).
- Limits in data/ClipLimits.kt (SharedPreferences clip_limits): largest item (default 100 MB) and total budget (default 500 MB); trim() in the repository drops the oldest unpinned non-text items first, never the newest or pinned ones. UI in the Clipboard and privacy settings page.
- Capture: clipListener reads primaryClip immediately on the main thread and passes it to captureClipboard(early); image mime also sniffed from magic bytes (ClipFileStore.sniffImageMime); text-like files read by extension (ClipFileStore.TEXT_EXTENSIONS). ClipNotice (TOO_LARGE, EXPIRED, STORAGE_FULL) is shown on the suggestion strip and in the clipboard panel via KeyboardViewModel.onClipFailed.
- Long text: ClipTextStore writes gzip (.gz), reads both .gz and legacy .txt. InputBridge gained commitFile, copyFileToClipboard, copyLargeTextToClipboard (file URI above 150k chars) and cancelPaste. commitChunked adapts chunk size to the target app (45 ms goal) and reports progress through KeyboardViewModel.onPasteProgress (strip with cancel for texts of 40k chars or more).
- Settings page also has battery rows (ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS and app details) because Samsung kills the IME process in the background.
- Not yet verified by a Gradle build; check CI output first if something fails.

## Learning and suggestion quality (v3.22.0, versionCode 57)
- Why one use did not stick: a learned word is trusted (exempt from autocorrect) only at effective strength 0.7, which took about 3 uses. Unknown, non-typo-like words are now learned with weight 3 (trusted at once); known words keep weight 1.
- KeyboardViewModel.learnWord(word, before) classifies: name (LearnFilter.looksLikeName) or far-from-dictionary word -> pendingStrong (flushed at once for names), typo-like word (isTypoLike, edit distance 1 from a correction) -> pendingSuspects (promoted on second use via learn_candidates), known word -> pendingWords. LearnFilter.acceptable rejects digits, mixed scripts, repeats. Dictionary not loaded -> old behavior.
- Autocorrect undo (handleBackspace): retractPending(fixed), learnStrong(original), ignoreCorrection, forgetFix. First backspace into the last finished word retracts it from pending lists; replacing it calls weakenWord(original).
- LearnedEntry has uses (optional fifth field, estimated from strength for old data); ForgettingCurve.halfLifeHours doubles per use up to 5 doublings.
- Rank: PersonalRank (domain/logic/PersonalRank.kt) implemented by KeyboardViewModel.RankSnapshot from wordScores, rank_choices (prefix to word, 30 day half-life) and rank_profiles (per InputProfile). SuggestionEngine.suggest(rank = ...) adds boost and includes rank.version in the cache key. Service passes InputProfile.classify(packageName, search) to onStartInput.
- Learned notice: transient learnedNotice list shown on the strip with Undo (undoLearned), cleared on typing or after 4 s. Strings learned_one, learned_many, learned_undo.
- Script filter on next-word and completions: LearnFilter.keepSameScript.
- Not yet verified by a Gradle build; check CI output first if something fails.

## Plain line toolbar, bigger circles, Samsung emoji order (v3.23.0, versionCode 58)
- Top strip tools (KeyboardScreen StripIconButton): no colored tint, no gradient or border; plain outline icons (23dp) in the text color, only the active tool gets a soft chip background. toolTint removed.
- Bottom circles (globe and hide ring): 36dp to 44dp, icon 20dp to 24dp, container 42dp to 48dp with the same center (24dp constants in KeyboardScreen util row and globeMax).
- Emoji order: domain/logic/EmojiOrder.kt (generated from the Unicode CLDR order) regroups EmojiData plus EmojiExtra into 8 sections like Samsung: Smileys & People, Nature, Food, Activities, Travel, Objects, Symbols, Flags. Hearts and People are merged into the first section, skin tone and hair components are not shown as standalone emoji, anything missing from the order list is appended to its old group. Wired in KeyboardLayoutProvider.emojiCategories; icon map in Panels.emojiCategoryIcon accepts "Smileys & People".
- Not yet verified by a Gradle build; check CI output first if something fails.
- Perf pass: suggestions, literal and math result moved out of KeyboardUiState into SuggestionUi (KeyboardViewModel.suggestionUi), collected only by SuggestionSlots, so a suggestion update no longer re-emits uiState or recomposes the keyboard root. refreshSuggestions debounce is 30ms, 55ms during fast typing bursts (less cross-process text reads). Page-switch row stagger 22ms/340ms to 14ms/280ms.
- Not done: local text tracking to skip text reads (needs device testing), generated baseline profile (needs Macrobenchmark on a device).

## 3.25.0 (versionCode 60) - not built here, check CI
- Added KeyboardTheme.GLASS (SemoTheme.kt, ThemePicker.kt, theme_glass strings). Signing passwords can come from env vars SEMO_KS_PASS, SEMO_KS_ALIAS, SEMO_KS_KEY_PASS. Open items and what already existed are listed in TASKS_LOG.md under 3.25.0.

## 3.25.1 (versionCode 61) - not built here, check CI
- NgramModel.next uses interpolated trigram and bigram scores. See TASKS_LOG.md 3.25.1 for what was checked and what stays open.

## 3.26.0 (versionCode 62) - not built here, check CI
- NeuralLm (ONNX Runtime, ruq-5m) feeds Arabic next-word suggestions after personal words. Needs app/src/main/assets/ai/tokenizer.json (add it by hand). Details in TASKS_LOG.md 3.26.0.

## 3.29.1 (versionCode 69) - not built here, check CI
- Performance pass, details in TASKS_LOG.md 3.29.1. NeuralLm now loads on its own low-priority thread (semo-ai in SemoKeyboardService) and only once the keyboard language becomes Arabic; ioHandler no longer carries the 21 MB model copy. KeyboardUiState no longer holds freshClip, clipNotice, learnedNotice, pasteProgress: read them from KeyboardViewModel.noticeUi (NoticeUi in KeyModels.kt). uiState is built from a UiLocal projection so suggestion-only changes do not rebuild it.

## 3.29.2 (versionCode 70) - not built here, check CI
- KeyboardUiState was split into slices, details in TASKS_LOG.md 3.29.2. It now holds only settings plus page, shiftState, enterKind, fieldKind, navButtons. Read the rest from KeyboardViewModel flows: noticeUi (NoticeUi), overlayUi (OverlayUi: translate, voice, emojiSearch, clipEdit), overlayMode (Int 0..4), stripUi (StripUi: alternates, removedWord, toolbarOpen), alternatesOpen (Boolean), panelData (PanelDataUi: clipItems, recentEmojis, emojiFavorites, emojiTones, translateTarget, translateRecents). Non-UI code in the view model reads panelData.value, not uiState.value, for those fields. A composable that needs one of these collects the flow itself instead of reading state.

## 3.29.3 (versionCode 71) - not built here, check CI
- Performance pass 3, details in TASKS_LOG.md 3.29.3. NeuralLm: BEAMS 3, 90 ms budget per query (BUDGET_MS), a newer query aborts an older one (generation counter), partial or aborted results are never cached. The model has a fixed batch size of 1 (input_ids [1, seq]), so beams cannot be batched without re-exporting it. The service unloads the model after 5 minutes outside Arabic (NEURAL_IDLE_MS) and reloads on the next switch to Arabic. proguard-rules.pro no longer keeps all of ime.**; abiFilters are arm64-v8a and armeabi-v7a (no x86 builds); onnx assets are stored uncompressed; baseline-prof.txt only covers hot packages. tools/quantize_ruq.py makes an int8 model (not run here).

## 3.29.4 (versionCode 72) - not built here, check CI
- Toolchain bump, details in TASKS_LOG.md 3.29.4: Kotlin and the Compose compiler plugin 2.0.21 to 2.2.21, Compose BOM 2025.05.01 to 2025.08.00. kotlinOptions was replaced by the kotlin { compilerOptions } block at the end of app/build.gradle.kts because Kotlin 2.2 treats kotlinOptions as an error. If CI fails, revert this version first (the other 3.29.x changes do not depend on it).

## 3.29.5 (versionCode 73) - not built here, check CI
- Model and profile work moved to GitHub Actions, details in TASKS_LOG.md 3.29.5. Workflows (manual only): optimize-model.yml (tools/optimize_ruq.py: int8 and dynamic-batch variants, quality gates against the float model, optional PR that replaces assets/ai/ruq-5m.onnx) and baseline-profile.yml (tools/baseline/*: prepares a macrobenchmark module in the runner workspace, generates on a Gradle managed Pixel 6 API 34 emulator, optional PR that rewrites app/src/main/baseline-prof.txt). NeuralLm batches beams by itself when the model input batch axis is dynamic and re-copies the model when the asset size changes. Build property -PincludeX86 disables the ABI filter (used by the emulator job).

## 3.29.5 (versionCode 73) - not built here, check CI
- The open items now run from GitHub Actions, details in TASKS_LOG.md 3.29.5. Optimize model workflow (tools/optimize_ruq.py): builds batch, int8 and int8-batch variants of ruq-5m.onnx, scores them against the float model on the Arabic corpus, uploads them as an artifact and can open a PR with the best passing one. Baseline profile workflow (tools/baseline/): patches the build files only inside the CI checkout, runs a Macrobenchmark session on a Gradle managed emulator and can open a PR with app/src/main/baseline-prof.txt. NeuralLm uses a batched beam path automatically when the model input batch axis is dynamic, and re-copies the model when the asset size changes. -PincludeX86 turns off the ABI filter (needed by the emulator).

## Wide layout and bottom buttons (v3.30.3)
- Wide mode helpers live in domain/logic/AutoFit.kt (isWide, contentMaxWidth, edgeButtonCenter). KeyboardScreen wraps non-utility rows in a centered widthIn box; the utility row stays full width.
- Anything that maps touch x to keys (swipeTyping) must use the centered content origin and width.
- Bottom globe and hide buttons are plain icons drawn by CircleKeyVisual; their center from the screen edge comes from LocalEdgeCenter.
- Not built here; check CI first.

## Bottom row (v3.30.4)
- Bottom row is globe (left) and mic (right), both plain icons; the hide action is a long press on the mic. Do not re-add a hide button without being asked.
- Key label size is capped by LocalKeyHeight in KeyContent; landscape metrics are tightened in KeyboardScreen where metrics are computed.

## Entrance and RAM gate (v3.30.5)
- Panel entrance lives in KeyboardScreen (showSlide); keep it translation only.
- Accurate Arabic (ar-0.22-linto-1.1.0, 1.4 GB) must stay; RAM gate is VoskModels.MIN_RAM_BYTES (3 GB).

## Arabic voice model (v3.30.6)
- Accurate Arabic is ar-mgb2-0.4 (333 MB, 4 GB friendly). The 1.3 GB linto model was dropped on purpose; do not bring it back.

## Entrance rule (v3.30.7)
- Never reset the entrance animatable in an effect; create it with remember(showTick) so frame one is already hidden. Keep it a plain tween, translation only.

## Settings strings (v3.30.8)
- New settings rows use string resources (values and values-ar) through appString, never hardcoded text.

## Autocorrect (v3.30.9)
- English fixes: englishBase plus englishMore in AutoCorrect.kt, then inflected() for suffix forms. Add new typos to englishMore. Never add a key that is a real word.
- Arabic fixes come from assets/dict/ar_fix.txt (tab separated).

## 3.31.1 (versionCode 85) - not built here, check CI
- Panel corners: the top clip of the keyboard panel (rounded 22dp, IOS27 only) was removed; the panel now clips with SemoShapes.panel (square) for every theme, so nothing shows the host app behind the corners.
- Tokens: ui/theme/SemoShapes.kt (panel, card 14dp, small 10dp, pill, circle) and SemoSpacing (edge, gap, fab 48dp, fabLift 12dp). KeyboardScreen and Panels use them in place of RoundedCornerShape literals (14, 10, 50) with unchanged values; other one-off radii (6, 9, 12, 16, 18) are still literals.
- Clipboard floating clear button (ClipClearFab in Panels.kt): circle at bottom center, raised by bottomInset + fabLift, visible only when the field has text and the field allows suggestions (not password). Tap clears the field (replaceFieldText empty), long press cuts the text into clipboard history then clears. An undo pill appears for 6 seconds. ViewModel: fieldHasText, clearedField, refreshFieldHasText (called on opening the clipboard page), onClearFieldText, onCutFieldText, onUndoClearField.
- Sensitive clips: domain/logic/SensitiveClip.kt (OTP with keyword, card-like numbers); ClipboardRepository.add schedules removal after 60 seconds unless the item is pinned. SensitiveClipTest added.
- Accessibility: content descriptions for the clipboard header icons and the new button (strings clip_field_clear, clip_field_undo, clip_cd_keyboard, clip_cd_pinned in values and values-ar).
- Not done in this pass: splitting KeyboardScreen, KeyboardViewModel and SemoKeyboardService into smaller files, Baseline Profile timing work, incognito switch, swipe-to-delete and date grouping in the clipboard grid, a theme-switch shortcut. CI already runs lintDebug and testDebugUnitTest.
- Static review only, no Gradle build or device run available here.

- Build fix 3.31.1: added missing import kotlinx.coroutines.launch in data/UserData.kt (sensitive clip sweeper).

## Performance pass 1: first open and word-end stalls (v3.31.2, versionCode 86)
- Device under test: Samsung A16 4G, 4 GB RAM. Reported: slow first open, jank when switching panels, late key feedback, lag in fast typing. Direction chosen by the owner: smoother animation while keeping the current look (not a strict iPhone clone).
- Word-end reads (ViewModel Character, Space, Enter): bridge.textBeforeCursorWithin(40, WORD_END_READ_MS, true). WORD_END_READ_MS is now 120ms (was 220ms) and the read is skipped while a previous read is still stuck (readHandler is a single thread, so queued reads used to block the main thread for the full timeout on every Space). Trade-off: autocorrect and learning at word end are skipped only while the host app is already slow to answer.
- First open: KeyboardUiState gained ready (false by default, true only when built from real settings). KeyboardScreen renders a 1dp spacer until ready, with a 450ms fallback, so the first composition no longer uses default settings and then recomposes with the real ones.
- Baseline profile: tools/baseline and the manual Baseline profile workflow already exist. Run it with open_pr = true and merge the generated app/src/main/baseline-prof.txt, then compare first-open time before and after.
- Not done yet (planned next, needs a device measurement first): one pointer handler for the whole key grid instead of one pointerInput per key, one shared key preview balloon instead of one per key (shadow plus Path.combine plus Text layout on every press), cheaper row entrance animation when switching pages (one graphicsLayer instead of one per row, springs instead of tweens), automatic low-end mode that turns off blur and glass, frame-time readout in the diagnostics page.
- Static review only, no Gradle build or device run available here.

## Performance pass 2: preview balloon, page transitions, low-end mode, frame timing (v3.32.0, versionCode 87)
- NOT built and NOT run on a device. Static review only (each edit re-read twice). Check CI output first if something fails.
- A. Single touch handler for the key grid: NOT implemented, stopped on purpose. Reasons: it would replace keyGestures, spaceGestures, alternatesKeyGestures, the Backspace repeat loop, the CURSOR trackpad, the language-switch long press and the multi-touch behaviour in one rewrite, and it has to merge with swipeTyping (which consumes events on the Initial pass and makes the per-key handlers cancel). Most letters carry alternates, so a letters-only phase 1 would cover little and leave two input systems running side by side. Needs a build and a device to do safely. Suggested split when it is done: phase 1 plain letters without alternates, phase 2 alternates, Space, Backspace, special keys; swipe typing last.
- B. Shared key preview balloon (ui/keyboard/KeyboardScreen.kt). New KeyPreviewHost (label, isTop, seq, down, visible) and KeyCoordsHolder (LayoutCoordinates kept in a plain field, no state). KeyButton no longer composes a balloon: letter keys call previewHost.press/release from their existing onPressedChange, and previewHost.cancel() when the alternates popup opens. SharedKeyPreview is one node placed after SwipeTrail in the grid box; its position is computed in the layout modifier from localPositionOf(key, Offset.Zero), the pop spring and the 90ms fade run from a snapshotFlow (no recomposition per press), only PreviewLabel recomposes when the letter changes. BalloonShape now caches one Outline per Size. Same geometry as before (inset 10dp, 40dp head on the top row, 56dp otherwise, 34sp text). Hidden when hideLabels (trackpad), preview setting off, popup open, or non-Character keys.
  - Risk: with several fingers down only the most recently pressed key shows a balloon (before, each key had its own). Position relies on onPlaced of the key box and of the grid box; if a balloon appears offset, check those two coordinates first.
  - Test on device: every row incl. top row, shifted letters, Arabic and English, keys with alternates (balloon must vanish when the popup opens), fast typing, trackpad on Space (no balloon), preview toggle in settings, one-handed mode, landscape.
- C. Page transitions. Rows now use one graphicsLayer on the Column (rowsProgress, one Animatable) instead of eight per-row layers, with a non-bouncy spring (stiffness 900) instead of the 280ms tween; the 14ms per-row stagger is gone (visible change, subtle). iosEnter uses a spring (stiffness 650) instead of a 360ms tween. showSlide went from 420ms to 250ms. The strip AnimatedContent uses `using null` (no SizeTransform) plus clipToBounds, so the slide is still clipped to the strip.
  - Not done: key(state.page) is still there. Removing it makes keys reuse slots, which would cross-fade key colours (animateColorAsState) between special and normal keys and could keep a stale popupOpen. Its cost is lower now because the per-key balloon composition, shape and effects are gone.
  - Test: LETTERS <-> SYMBOLS <-> SYMBOLS_3, language switch, emoji/clipboard/calc/translate open and close, overlay bars (clip edit, translate, voice, emoji search, clip search) in and out, animation speed OFF/FAST/SLOW.
- D. Adaptive low-end mode. util/DeviceTier.kt: low-end when ActivityManager.isLowRamDevice, or total RAM <= 4.6e9 bytes (a 4 GB phone reports about 3.7 to 3.9e9), or memoryClass <= 128. Applied only as defaults in SettingsRepository when the user has not stored a value: blurKeys defaults to !lowEnd, animationSpeed defaults to FAST (LocalAnimScale 0.55) instead of NORMAL. blurEnabled already defaults to false and glass/panel opacity default to 1, so blur and glass are off by default everywhere; nothing the user stored is overridden, and the blur options stay available. Whether blur is currently on for the owner is unknown from the code: check Settings, Appearance. FrostSpec caches the key sheen and border brushes (keySheenBrush(height), keyBorderBrush()), used by drawFrostKey, instead of building two Brush objects per key per draw.
  - Risk: users who already stored values keep them. A low-end user who never touched animation speed now gets FAST.
- E. Frame timing. util/FramePerf.kt records Window FrameMetrics (no new dependency) for the keyboard window: attached in onWindowShown, detached in onWindowHidden and onDestroy; ring of 1200 frames; avg, p95, slow frames (over the display deadline, DEADLINE on API 31+, refresh-rate budget before) and the first-draw frame time. DiagnosticsPage has a new section (refreshed every second, with reset). Strings diag_frames_* and diag_tier_* in values and values-ar. Same process as the IME, so the page sees the numbers. Note: the page must be opened after typing; the numbers cover only frames drawn while the keyboard was visible.
- F. First open. Checked onCreate: the only avoidable main-thread work was KeyClickPlayer (four SoundPool.load calls); it is now created on feedbackHandler (the thread that already plays and releases it). Everything else in onCreate is either a cheap binder call, already posted to loadHandler or aiHandler, or lazy (DictionaryManager, AutoCorrect, EmojiSearch, SentenceRules, Vosk cleanup, NeuralLm, syncAppIcon). The ViewModel init only starts flows with flowOn(Default). Emoji, clipboard, calc, translate and edit panels and all overlay bars are only composed when their page or overlay mode is active (the `when (shownPage)` and AnimatedContent branches). The ONNX model and dictionaries were not touched.
- Compare before and after with the new Diagnostics section: type for 30 seconds in a chat field, open Diagnostics, note avg, p95, slow count and first frame, reset, repeat on the old build.

## Startup stall fix (v3.32.1, versionCode 88)
- Reported: keyboard takes very long to appear on cold start (blank area under the field) and sometimes hangs. Not built, not run on a device; static review only. Check CI first.
- Suspected cause: everything heavy started at once in onCreate (dictionaries up to 250k words, n-gram model parse with millions of temporary objects, 21 MB ONNX session with ALL_OPT, emoji glyph probing twice) on a 4 GB phone, so heap pressure and GC pauses froze the UI thread.
- ime/SemoKeyboardService.kt: staged loading. AutoCorrect immediately; dictionaries after 700 ms (current language first, DictionaryManager.loadAll(context, preferred)); SentenceRules and EmojiSearch after 1.2 s; emoji glyph prewarm once after 3.5 s (the duplicate in KeyboardViewModel init is removed); Vosk leftovers cleanup and the cache cycle after 20 s, and the cache cycle now runs on Dispatchers.IO. Neural LM load waits 2.5 s and is skipped when available RAM is under about 380 MB or the system reports low memory (retried on the next window show).
- data/DictionaryManager.kt: downloaded word list is streamed and capped (150k words on low-end, 250k otherwise); n-gram trigram contexts capped (120k low-end, 400k otherwise); loadAll skips languages already loaded.
- domain/logic/NgramModel.kt: parse(lines, triLimit) rewritten without split/filter, with shared word strings, so far less garbage and heap. File format unchanged.
- domain/logic/NeuralLm.kt: ONNX graph optimization BASIC_OPT instead of ALL_OPT (faster, lighter load).
- ui/keyboard/KeyboardScreen.kt: settings wait fallback 450 ms to 180 ms.
- Test: force stop the app, open a chat field, time to first keys; repeat with Arabic as the current language; then check the Diagnostics page.

## UI interaction fixes, links, learning, clipboard, theme tweaks (v3.33.0, versionCode 89)
- Space bar (ui/keyboard/KeyboardScreen.kt, spaceGestures): moving the finger a few dp before the hold delay ended used to abandon the gesture (no tap, no cursor movement), so the press felt like it slipped away. Now a still press and release is a space, a hold starts the trackpad, and a move past max(1.6 x touchSlop, 12dp) starts the trackpad at once. Movement made before the trackpad started is counted, so the cursor does not lag behind the finger. onTrackpad(false) is only called when it was started.
- Links (domain/logic/LinkGuard.kt, new): isLinkLike recognises scheme links, www/ftp hosts, domains, paths, e-mail, @handles, #tags and snake_case; protect/restore swap link tokens for opaque placeholders. Used in KeyboardViewModel: applyAutoCorrect returns null inside a link, autoFixSentence protects links and no longer treats a dot inside a token as a sentence boundary (lastBoundary needs whitespace after the mark), finishQuestion is skipped when the sentence ends with a link, smart punctuation (-- and ...) is skipped inside links, suggestions are hidden while the current token is a link, learning skips link tokens. Root causes found: the sentence segment started after the dot inside github.com and was capitalised; SentenceRules.spacing added a space after ? and , between letters (broke query strings); ARABIC_QUESTION_REGEX changed ? after Arabic letters.
- Autocorrect on . and : (correctOnPunctuation) now runs in strict mode: explicit typo table and learned fixes only, no edit distance fixes and no completion, so domain names typed before a dot are not rewritten.
- Learning and prediction: when the word end read timed out (WORD_END_READ_MS 120ms or skipped while the host is slow) Space, Enter and punctuation skipped learning entirely. KeyboardViewModel now keeps the last good text read (noteRead from computeSuggestions) plus the keys typed since (noteTyped, noteDeleted, dropTail) and learnFromFallback() learns the word and the word pair from it. Fallback is learning only, never a text replacement, expires after FALLBACK_MAX_AGE_MS (6s) and is dropped on start input, trackpad, suggestion pick, Enter.
- Clipboard (SemoKeyboardService, UserData ClipboardRepository, ClipTextStore): a failed save used to stay silent until three failures of the same clip, and a forced capture only tried once. Saving now retries (300, 900, 2000ms) and then shows the notice immediately. Forced capture waits up to 4s for a slow system clipboard; if the system clip is text but cannot be read the TOO_LARGE notice is shown (Android limits one clip to about 1MB through Binder, larger text cannot arrive). Memory: sanitize does CRLF and separator cleanup in one pass, trimClip avoids copies, ClipTextStore.save streams gzip through a digest instead of building a byte array, OutOfMemoryError in prepare is caught.
- Theme tweaks: ThemeTweaks(depth, keyTone, hue, tint) in KeyModels, stored as theme_depth, theme_key_tone, theme_hue, theme_tint, applied by semoColors(style, dark, theme, tweaks) through applyTweaks in ui/theme/SemoTheme.kt on top of every theme (iOS 27 Original included). depth -100..100 (positive is deeper black, 100 is pure black panel), keyTone -100..100, hue 0..359 or -1 for the theme accent, tint 0..100. Settings > Appearance now has a pinned live keyboard preview (ThemeLivePreview, real key metrics and colours, updates while dragging) and sliders (ThemeTweaksBlock) with a reset action; changes are written after 120ms so the real keyboard follows without reopening. SubPage got an optional pinned slot.
- New strings in values and values-ar: tweaks_title, tweak_depth, tweak_key_tone, tweak_hue, tweak_hue_theme, tweak_tint, tweak_reset, tweak_hint, preview_*.
- Checked on a plain JVM: link detection rules. Not built with Gradle and not run on a device, check CI first.
