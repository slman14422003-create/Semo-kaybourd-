# سجل المهام

## Task: "Optimize model" workflow failed (AttributeError: Tokenizer has no attribute encode)
- Cause: the workflow installed the newest tokenizers, which is now 1.0.1. In 1.x encode()/decode() moved to a compiled read-only tokenizer (tokenizer.compile()), and ids change in a few places. Separate from the app build; the APK workflows were not affected.
- Fix: .github/workflows/optimize-model.yml pins "tokenizers<1" (the model was trained and is shipped with the 0.x ids); tools/optimize_ruq.py also accepts 1.x (compiles first, reads .ids).
- Not run: the steps after the tokenizer (quantization and evaluation with onnx 1.24 / onnxruntime 1.32) have never executed in this CI image, so another failure further down is possible.

## Task: iOS 27 Original closer to the reference + opening gap
- Not compiled here; check CI first. Reference: the iOS 27 concept image (English) and the earlier Arabic photo.
- Theme IOS27_ORIGINAL only (other themes unchanged): a plain Return is now a grey key with the return arrow (before: blue key with the word "return"); Send/Search/Go/Done/Next stay blue with text. Space bar has no centred name, only a small language mark (KeyDefinition.cornerLabel = language badge) at the bottom-right. One enabled language: bottom row [123][space][return] and the emoji key under the keys (left) with the mic (right); several languages: [123][emoji][space][return] and the globe under the keys, so one-tap language switching is kept.
- KeyboardScreen: the layout memo key now includes keyboardTheme and enabledLanguages (before, changing the theme did not rebuild the rows until something else changed).
- Opening gap: the IME window is transparent, so before Compose draws its first frame the app behind shows through. SemoKeyboardService now paints the last panel colour (SharedPreferences semo_chrome/panel, written in applyChrome) on the ComposeView at creation and removes it 250 ms after the first applyChrome. This hides the gap; it does not make composition faster. Real speed needs measurements (Diagnostics page, FramePerf).
- Likely causes of a slow first open that are NOT code: installing the debug APK (CI publishes both; install SemoKeyboard-release-apk), the first minutes after any install (JIT, baseline profile not yet compiled), and data lost by the one-time uninstall (downloaded dictionaries and models must be downloaded again).

## Note: CI error "Unresolved reference AutoCorrect" (DiagEngines, SemoKeyboardService, KeyboardViewModel)
- Not caused by the glass removal: domain/logic/AutoCorrect.kt (object AutoCorrect) is untouched and present in the project zip. The CI checkout lacked that object, most likely because the repo file was overwritten when AutoCorrectPage was added (similar names). Two different files: domain/logic/AutoCorrect.kt = engine (package com.semo.keyboard.domain.logic, object AutoCorrect); ui/settings/AutoCorrectPage.kt = settings screen (package com.semo.keyboard.ui.settings, fun AutoCorrectPage). Each must exist exactly once.

## Task: CI fix after the glass removal ("Unresolved reference AutoCorrectPage")
- SmartBlurPages.kt held three composables: AutoCorrectPage, BlurPage, BlurPreview. Deleting the whole file also deleted AutoCorrectPage, which SettingsScreen.kt still uses (first CI run, line 177). Restored it unchanged as ui/settings/AutoCorrectPage.kt; BlurPage and BlurPreview stay deleted.
- Lesson: before deleting a file, list ALL its top-level declarations and check each against the rest of the code.
- Checked again after the fix: every com.semo.keyboard import resolves to a declared symbol and nothing references the removed glass API. Still not compiled locally; the next CI run is the test.

## Task: Fix "different signature" on every update
- Cause: app/build.gradle.kts only used the fixed key when app/semo-release.p12 existed and SEMO_KS_PASS was set. The p12 was never in the repo (.gitignore had *.p12) and the fallback was the auto-generated debug key, which is new on every GitHub runner, so every build had another signature and Android refused to update over the previous one (in-app updater included).
- Fix: app/semo-release.p12 is now in the repo (new key, alias semo, PKCS12, valid 100 years); .gitignore un-ignores exactly that file; the gradle config always uses it for release AND debug (same package name, so they can replace each other). Built-in password, overridable by env SEMO_SIGN_PASS. The old SEMO_KS_* secrets are no longer read, so an old secret cannot break the build.
- Guard: build.yml and release.yml have a step "Verify signing certificate" that runs apksigner on the APKs and fails the build when the certificate SHA-256 is not the one in app/semo-release.sha256 (29c18e85284a086e65183ee82488e0e8cc02624f619d8cd33e806989a01a3786). A wrong key can no longer reach a release silently.
- One-time cost: builds signed before this change have unrelated keys, so the phone needs the old app uninstalled once (export settings from the backup section first). After that every build updates normally, release over debug and debug over release.
- Never regenerate or replace app/semo-release.p12 and never change the alias or the keystore type: that is what breaks updates. Also keep versionCode increasing (the release workflow does that).
- Security note: the password is in the repo, so if the repo is public anyone could sign a fake update. Make the repo private, or re-encrypt the p12 with a new password (same key, same signature, so updates keep working) and set it as the secret SEMO_SIGN_PASS.
- Not built here; the p12 opens with keytool and the fingerprint above is from it, but the CI run is the real test.

## Task: Remove all glass/blur, new theme "iOS 27 Original" (KeyboardTheme.IOS27_ORIGINAL)
- Not built, not run on a device (no Gradle in the sandbox): build in CI first and fix compile errors before anything else.
- Removed everywhere: themes GLASS (and the unreleased LIQUID), the whole Smart Blur settings page (SmartBlurPages.kt), FrostImage, BlurSupport, StackBlur, Frost.kt (FrostSpec, frostPanel, drawFrostKey), window blur in SemoKeyboardService (applyBlur, BlurSupport attach/detach), key/panel opacity sliders, blur presets, the "glass mode" buttons, the search entries, every blur*/glassOpacity/panelOpacity field in SemoSettings, KeyboardUiState, SettingsRepository (keys, mapping, setters, applyBlurPreset) and KeyboardViewModel. SettingsPage.BLUR is gone. Old stored values for those DataStore keys are simply ignored; a stored GLASS theme falls back to IOS through toEnumOr.
- KeyboardScreen now paints a plain colour panel (Modifier.background(colors.panel)); the window background stays transparent.
- iOS 27 (KeyboardTheme.IOS27) colours now come from the reference photo: dark panel #232527, all keys #454749 (special keys too), flat keys (shadow = panel colour), pressed #6A6C6F, muted glyphs #8E9093, bubble #67696B. Light uses iOS-style values (panel #D2D4DA, white keys). Geometry of IOS27 is unchanged.
- New theme IOS27_ORIGINAL: same colours, plus geometry measured on the photo: key height = 1.5 x key width (others 1.27), corner radius 0.26 x key width, panel with rounded top corners (16 dp) in KeyboardScreen (panelShape). Names: theme_ios27_original (en: iOS 27 Original, ar: iOS 27 الأصلي).
- Not replicated (needs layout/logic work, not colours): dimmed return key when the field is empty, the dotted-circle diacritics key, the language letter on the space bar. AutoFit may still override key height (AutoFit.keyHeight); turn "auto fit" off to see the exact 1.5 ratio.
- Test: Settings > Appearance > themes (iOS 27 and iOS 27 Original, light and dark); Appearance page has no opacity/blur/glass rows; Diagnostics page theme check; type in Arabic and English; one-hand mode.

## Task: Startup stall fix (v3.32.1, versionCode 88)
- Reported: keyboard takes very long to appear on cold start (blank area under the field) and sometimes hangs. Not built, not run on a device; static review only. Check CI first.
- Suspected cause: everything heavy started at once in onCreate (dictionaries up to 250k words, n-gram model parse with millions of temporary objects, 21 MB ONNX session with ALL_OPT, emoji glyph probing twice) on a 4 GB phone, so heap pressure and GC pauses froze the UI thread.
- ime/SemoKeyboardService.kt: staged loading. AutoCorrect immediately; dictionaries after 700 ms (current language first, DictionaryManager.loadAll(context, preferred)); SentenceRules and EmojiSearch after 1.2 s; emoji glyph prewarm once after 3.5 s (the duplicate in KeyboardViewModel init is removed); Vosk leftovers cleanup and the cache cycle after 20 s, and the cache cycle now runs on Dispatchers.IO. Neural LM load waits 2.5 s and is skipped when available RAM is under about 380 MB or the system reports low memory (retried on the next window show).
- data/DictionaryManager.kt: downloaded word list is streamed and capped (150k words on low-end, 250k otherwise); n-gram trigram contexts capped (120k low-end, 400k otherwise); loadAll skips languages already loaded.
- domain/logic/NgramModel.kt: parse(lines, triLimit) rewritten without split/filter, with shared word strings, so far less garbage and heap. File format unchanged.
- domain/logic/NeuralLm.kt: ONNX graph optimization BASIC_OPT instead of ALL_OPT (faster, lighter load).
- ui/keyboard/KeyboardScreen.kt: settings wait fallback 450 ms to 180 ms.
- Test: force stop the app, open a chat field, time to first keys; repeat with Arabic as the current language; then check the Diagnostics page.

## Task: Performance pass 2 (v3.32.0, versionCode 87)
- Shared key preview balloon (one node, layout-phase positioning, cached outlines), single graphicsLayer for rows with spring instead of tween, showSlide 420ms to 250ms, strip AnimatedContent without SizeTransform, low-end defaults (blurKeys off, animation FAST) via util/DeviceTier.kt, cached key glass brushes, frame timing (util/FramePerf.kt) in the Diagnostics page, KeyClickPlayer created off the main thread.
- Not done: single touch handler for the key grid (too risky without a build and a device), removal of key(state.page) (colour cross-fade and stale popup state risk). Details and manual test list in SKILL.md.
- Not yet verified by a Gradle build; check CI output first if something fails.

## مهمة: ثيم iOS 27 + تنظيف + خصوصية (v3.31.0، versionCode 84)
- ثيم جديد KeyboardTheme.IOS27 (فاتح وداكن) بأرقام مفاتيح أكثر استدارة (keyMetrics يأخذ theme)، وشريط الأدوات العلوي بشكل حبّة لهذا الثيم فقط. لم يتغير موضع زر اللغة ولا الصوت ولا أي صف سفلي.
- موافقة الترجمة: أول استعمال يعرض رسالة «الترجمة ترسل نصك إلى جوجل» ولا يُرسل شيء قبل الضغط للسماح (translate_consent بالإعدادات، TranslateUi.needsConsent).
- النسخ الاحتياطي: استُثنيت قواعد البيانات (سجل الحافظة SQLite) وclip_files من النسخ السحابي ونقل الجهاز.
- أيقونات شريط الأدوات صار لها contentDescription (نصوص cd_* بـ values وvalues-ar).
- استطلاع لقطات الشاشة صار كل 5 دورات بدل 2 (المراقب ContentObserver يبقى الأساس).
- حُذفت التعليقات العربية من ملفات الكود (النصوص المعروضة عبر L() ومحارف الأحرف لم تُمس)، و.values() صارت .entries، وحُذف README.md.
- لم يُجرَ: تغيير ملف التوقيع، تقسيم الملفات الكبيرة، اختبارات جديدة. Not yet verified by a Gradle build.

## مهمة: بحث الإيموجي بالعربي + أنميشن الظهور + رموز إضافية
- assets/emoji/ar_keywords.txt كان مفقودًا فبحث العربي ما يرجّع شيء (مثل صنم/حجر). أُضيف قاموس عربي لأكثر من 1300 إيموجي (الصيغة: إيموجي ثم tab ثم كلمات مفصولة بفاصلة). EmojiSearch صار يتجاهل «ال» التعريف ويدعم كلمتين فأكثر ويطابق جزءًا من الكلمة من حرفين.
- زر X بشريط البحث (وEnter وحذف الحقل الفارغ) يرجع للحروف بدل لوحة الإيموجي (KeyboardViewModel.closeEmojiSearch).
- ظهور اللوحة مثل آيفون: انزلاق من الأسفل 340ms بمنحنى IosPush عند كل إظهار (showTick من onWindowShown)، وأُلغي أنميشن نافذة النظام كي لا يتداخل. يحترم إعداد سرعة الحركة (0 = فوري).
- سلاسة الضغط: تلاشي لون المفتاح 120ms بمنحنى IosEaseOut، فقاعة المعاينة أسرع، ونابض أخف للأزرار الدائرية وأزرار الشريط وخلايا الاقتراحات.
- رموز: صفحة ثالثة SYMBOLS_3 (مفتاح ⋯ بصفحة #+= ، والرجوع بمفتاح #+=)، وبدائل بالضغط المطوّل لأغلب الرموز والأرقام (عملات، أسهم، كسور، أعلى/أسفل السطر، أقواس، علامات عربية).
- Not yet verified by a Gradle build; check CI output first if something fails.

## مهمة: التعلّم التلقائي وجودة الاقتراحات (v3.22.0، versionCode 57)
- سبب «ما بتتعلم من أول مرة»: الكلمة المتعلَّمة ما تُعدّ موثوقة (فلا تُصحَّح تلقائيًا) إلا بعد نحو 3 استخدامات (WORD_TRUST 0.7 والكسب 0.4 للمرة). الآن الكلمات غير المعروفة وغير الشبيهة بخطأ مطبعي تُتعلَّم بوزن 3 فتصير موثوقة من أول مرة.
- التعلّم عند الرجوع عن التصحيح التلقائي: Backspace مباشرة بعد التصحيح يتعلّم الكلمة الأصلية فورًا (learnStrong) ويتجاهل تصحيحها ويشطب التصحيح المتعلَّم، ويسحب من قائمة الانتظار الكلمة التي كانت اللوحة ستعلّمها خطأً (retractPending).
- كلمة كُتبت ثم حُذفت: أول Backspace داخل آخر كلمة منتهية يسحبها من القوائم المنتظرة (قبل الكتابة بعد 6 ثوان). وعند استبدالها بكلمة ثانية يُخفَّف وزن الأصلية للنصف (LearnedWordsRepository.weakenWord).
- قاعدة الضربتين: كلمة غير معروفة وتبعد حرفًا واحدًا عن كلمة معروفة (isTypoLike) تدخل قائمة مرشّحين learn_candidates (14 يومًا، حد 300) ولا تُتعلَّم إلا عند استخدامها ثانيةً (learnBatch يرقّيها بوزن 3). لو القاموس غير محمّل تُعامل كالسابق بوزن 1.
- الأسماء: حرف كبير وسط الجملة (لاتيني) أو كلمة بعد يا وأستاذ ودكتور وأبو وأم... (قائمة بمعرّفات \u في LearnFilter) تُتعلَّم فورًا بوزن 3 وتُحفظ بحالة الأحرف التي كتبتها.
- فلترة: LearnFilter.acceptable يرفض الأرقام والخلط بين لغتين وتكرار الحرف 3 مرات أو أكثر ووحدات متكررة (هاها...) وما طوله خارج 3-30.
- نسيان أذكى: LearnedEntry صار فيه uses (حقل خامس اختياري بالترميز، ويُقدَّر من القوة للبيانات القديمة). نصف العمر 48 ساعة × 2^(uses-1) حتى 5 مضاعفات، فالمرة الواحدة تزول بنحو أسبوع والخمس مرات تدوم شهورًا.
- إشعار «تعلّمت «كلمة» · تراجع» بشريط الاقتراحات لـ 4 ثوان للكلمات التي صارت موثوقة للتو؛ يختفي عند الكتابة. التراجع يحذف الكلمات وأزواجها (undoLearned).
- ذاكرة الاختيار حسب البداية: rank_choices (بداية ← كلمة، نصف عمر 30 يومًا). اختيار اقتراح يرفع الكلمة +1 ويخفض الأعلى منها -0.5؛ وكتابة كلمة كاملة بدل الاقتراح الأول تخفضه -0.5 وترفع المكتوبة +0.5 (topShown وsettleChoice وrecordChoice).
- ترتيب مركّب: PersonalRank (SuggestionEngine.suggest يأخذ rank) يضيف للدرجة: قوة الكلمة المتعلَّمة×30 + ذاكرة الاختيار×22 + كلمات الملف الحالي×3. مفتاح الكاش يتضمن رقم نسخة الترتيب.
- ملف حسب التطبيق: InputProfile.classify (chat، mail، search، general) من اسم الحزمة ونوع زر الإدخال؛ rank_profiles يحفظ كلمات كل ملف ويُرفع ترتيبها فيه فقط. onStartInput أخذ معامل profile.
- عدم خلط اللغات: LearnFilter.keepSameScript على توقّع الكلمة التالية (بحسب لغة الكلمة السابقة) وعلى الإكمالات، مع رجوع للقائمة كاملة لو صارت فارغة. الأرابيزي مستثنى.
- أسلوب الكتابة (ة/ه مثلًا): يغطيه الرجوع عن التصحيح (تجاهل عام للكلمة)؛ ليس لكل حقل على حدة.
- مفاتيح جديدة ضمن KEEP_ON_RESET: learn_candidates وrank_choices وrank_profiles، ويمسحها clear().
- Not yet verified by a Gradle build; check CI output first if something fails.

## مهمة: تطوير الحافظة (ملفات، صور، نصوص ضخمة، سرعة) (v3.21.0، versionCode 56)
- التخزين: ClipboardRepository صار فوق SQLite (data/ClipDb.kt: صف لكل عنصر بفهرس زمني) بدل نص واحد بمفتاح DataStore يُعاد ترميزه كله مع كل نسخة. الواجهة العامة نفسها (items, add, replace, fullText, togglePin, remove, clearUnpinned, pruneOrphans, clearAll) وأشكال المفاتيح نفسها. ترحيل تلقائي لمرة واحدة من مفتاح clipboard_items القديم ثم يُحذف. اخترنا SQLite المدمج بدل Room كي لا نضيف تبعية ولا KSP.
- الحدود: عدد العناصر لكل نوع (نص 100، طويل 30، صور 25، ملفات 25) + سقف مساحة كلية قابل للضبط (ClipLimits، افتراضي 500MB) يحذف أقدم الصور والملفات والنصوص الطويلة غير المثبّتة أولًا ولا يمسّ المثبّت ولا الأحدث. أكبر ملف أو صورة: افتراضي 100MB (خيارات 25/100/250/500) بصفحة الحافظة والخصوصية.
- الملفات: عنصر جديد من نوع ملف (data/ClipFileStore.kt، مفتاح بادئته \u0004file|، ClipKind.FILE) لأي رابط content غير الصور والنصوص (PDF، فيديو، zip...) يُنسخ لتخزين التطبيق باسم بصمة المحتوى. اللصق عبر commitContent لو الحقل يقبل نوعه وإلا يوضع بالحافظة كرابط FileProvider مع تنبيه. المسارات clip_files وclip_share أضيفت لـ clip_file_paths.xml.
- القراءة الفورية: مستمع الحافظة يقرأ primaryClip بنفس اللحظة على الخيط الرئيسي (يُثبّت منح صلاحية الرابط) ثم تُنسخ البيانات بالخلفية؛ المحاولة الأولى تستعمل هذا المقطع مباشرة. فحص نوع الصورة صار يشمل بصمة البايتات (PNG, JPEG, GIF, WEBP, BMP, HEIC, AVIF) لما يعلن المزوّد نوعًا عامًا. ملفات نص بامتدادات معروفة (txt, log, md, csv, json, كود...) تُقرأ كنص حتى لو النوع عام.
- النص الضخم: ClipTextStore يضغط gzip (ملفات .gz الجديدة، القراءة تدعم .txt القديمة). نسخ نص أطول من 150 ألف حرف يتم كملف text/plain عبر FileProvider بدل setPrimaryClip بنص مباشر (حدّ Binder نحو 1MB). النص فوق MAX_TEXT_LENGTH يظهر له تنبيه بدل الرفض الصامت.
- اللصق: حجم الدفعة يتكيّف مع سرعة التطبيق الهدف (هدف 45ms للدفعة، بين 2k و64k حرف)، وللنص من 40 ألف حرف فأكثر يظهر شريط تقدّم مع زر إلغاء (بالشريط العلوي وبلوحة الحافظة)، ولا تُحدَّث الاقتراحات بعد لصق أطول من 4000 حرف.
- أسباب عدم الحفظ: ClipNotice (TOO_LARGE, EXPIRED, STORAGE_FULL) يظهر بالشريط العلوي ولوحة الحافظة لمدة 7 ثوان (نصوص بملفات values وvalues-ar).
- البطارية: صفّان بصفحة الحافظة والخصوصية يفتحان قائمة استثناء البطارية وإعدادات التطبيق مع شرح لمستخدمي سامسونج.
- الأسباب المرجّحة لفشل النسخ مقابل لوحتي سامسونج وجوجل: الملفات لم تكن مدعومة أصلًا، صلاحية الروابط المؤقتة كانت تُقرأ متأخرة، حد 64MB ثابت، وقتل النظام للعملية بالخلفية. التأكد من الأخيرة يحتاج logcat من الجهاز.
- Not yet verified by a Gradle build; check CI output first if something fails.

## مهمة: تحسين التصحيح العربي + قاموس أكبر + تعلّم من التعديل اليدوي + ذكاء محلي (v3.17.0، versionCode 52)
- تنزيل القاموس: DictionaryManager صار يجرّب مرايا jsDelivr الثلاث ثم raw.githubusercontent (القائمة الكاملة ثم 50k لكل مرآة) لأن GitHub محجوب بسوريا. DATA_VERSION صار 3 فيُعاد تنزيل القاموس تلقائيًا مرة واحدة من MainActivity (autoDownloadArabicDictionary) لمن عنده قاموس قديم.
- قاموس مدمج أكبر: assets/dict/ar_extra.txt (نحو 10 آلاف كلمة: تصريفات أفعال سليمة، أسماء وصفات بصيغها، مدن وبلدان، كلمات شامية ولهجات) يُدمج بعد ar_core عبر DictionaryManager.readCore.
- فهرس تدقيق جديد SpellIndex (حذف حرف واحد من الجهتين، LongArray مرتّب، حتى 90 ألف كلمة) وKeyProximity (كلفة تبديل بحسب جيران المفاتيح وتشابه الحروف ض/ظ، ت/ط، س/ص، ه/ة، ى/ي، ذ/ز/ظ...) وSpellFix (ترتيب المرشّحات بالكلفة والشيوع وسياق الكلمة السابقة من NgramModel). SuggestionEngine.corrections وsmartFix صارا يعتمدان عليه ويقبلان context؛ حد الاستبدال التلقائي للعربي 40 ألف رتبة لو القاموس كبير.
- قواعد الجملة: SentenceRules + assets/dict/ar_rules.txt (عبارات مثل انشاء الله ← إن شاء الله، على الاقل ← على الأقل، الى الان ← إلى الآن...). smartFixSegment يطبّق القواعد ثم يصحّح كل كلمة بسياق الكلمة التي قبلها.
- التعلّم من التعديل اليدوي: عند Backspace على كلمة (أو على المسافة بعدها) يبدأ EditWatch؛ عند إنهاء الكلمة بمسافة/ترقيم/Enter لو صارت كلمة مختلفة قريبة والأصلية غير معروفة يُحفظ الإصلاح بوزن 2 (LearnedWordsRepository.learnFix(weight)) فيُطبَّق تلقائيًا بالمرة التالية، وتُرفع الكلمة من قائمة المتجاهَلة (unignoreCorrection). الإصلاحات المتعلَّمة تُطبَّق أيضًا مع السوابق (و/ب/ل/ال) وتظهر أول اقتراح بالشريط. MAX_FIXES صار 2000. InputBridge.textAfterCursor جديدة (لتجاهل التعديل وسط الكلمة).
- الكتابة الذكية المحلية (إعداد جديد smartWriting، افتراضي مفعّل): Arabizi ← عربي (mar7aba ← مرحبا) باقتراح بالشريط عبر Arabizi.kt، إضافة علامة الاستفهام آخر الأسئلة عند Enter، حذف تكرار الكلمات الوظيفية (في في)، ومسافة بعد الفاصلة العربية وعلامات الترقيم.
- Not yet verified by a Gradle build.

## مهمة: التحكم بسرعة الأنيميشن + أداء الحافظة والكيبورد + تصحيح تلقائي يتعلم
- إعدادات ← المظهر والحجم ← «سرعة الحركة»: أربعة خيارات (إيقاف / سريعة / عادية / بطيئة) تتحكم بكل حركات اللوحة دفعة واحدة. AnimationSpeed enum جديد بمضاعِف لكل خيار، محفوظ بـ SettingsRepository ويمرّ عبر KeyboardUiState.
- ui/anim/AnimScale.kt جديد: LocalAnimScale (CompositionLocal) + scaledTween/scaledSpring تضرب أي مدة أو صلابة زنبرك بمضاعِف السرعة؛ «إيقاف» يُرجع مدة 0 (حركة فورية).
- طُبِّق المضاعِف على: تبديل صفحة المفاتيح (حروف/أرقام/رموز)، تبديل اللغة (الانزلاق والزنبرك)، صفحات الإيموجي/الحافظة/التحرير/الحاسبة (AnimatedContent)، شريط الاقتراحات/الأدوات (Crossfade)، أيقونات الشريط (ضغط/دوران/ظهور)، لون ضغط المفتاح، فقاعة معاينة الحرف وفقاعة الأحرف البديلة، فقاعة إجراءات الحافظة، وضغط إيموجي الكيبورد.
- إصلاح لاج تبديل 123↔ABC↔الرموز تحديدًا: كان التلاشي يبدأ من 0.35 بمدة 200ms؛ صار يبدأ من 0.55 بمدة 120ms (وبمضاعِف السرعة الجديد)، فصار شبه فوري بدل محسوس.
- الحافظة: محاولة القراءة الأولى عند النسخ صارت فورية (0ms بدل 90ms) بدل الانتظار قبل كل قراءة، وتقليل بقية مهلات إعادة المحاولة. فحص لقطات الشاشة (استعلام MediaStore الأثقل من فحص بصمة الحافظة) صار كل دورتين استطلاع بدل كل دورة، واستعلامه صار يطلب أحدث صورة فقط (LIMIT 1) بدل فرز كل النتائج المطابقة.
- تصحيح تلقائي يتعلم: SuggestionEngine.smartFix (كان مقتصرًا على الإنكليزية فقط) صار يعمل بأي لغة حُمِّل قاموسها (عربي، فرنسي، إسباني...) عبر alphabetOf الموجودة أصلًا. وLearnedWordsRepository.ignoredCorrections جديدة: لمّا يرجع المستخدم فورًا عن تصحيح تلقائي (Backspace)، تتذكّر اللوحة الكلمة ولا تصحّحها تلقائيًا مرة ثانية.


## مهمة: تطوير الذكاء المحلي + لغات + حجم الكيبورد + تصميم iOS داكن
- نموذج لغوي محلي جديد NgramModel (ثنائيات وثلاثيات + نهاية جملة) مع جمل مدمجة عربي/إنكليزي (assets/corpus).
- NextWordModel.predict يدمج: كلماتك المتعلَّمة ← النموذج ← القائمة المدمجة؛ NextWordModel.phrase يولّد تتمة الجملة (حتى 4 كلمات) بالقاموس والنموذج.
- SuggestionEngine.suggest: ترتيب الإكمال بدرجات من السياق والنموذج والمتعلَّم والقاموس؛ التصحيحات تكمّل الإكمالات.
- الشريط: خانة بعبارة كاملة (تتمة) وتعلّم كل كلمة وزوج عند اختيارها.
- 12 لغة جديدة (فرنسي، إسباني، ألماني، تركي، روسي، فارسي، برتغالي، إيطالي، إندونيسي، هولندي، بولندي، أوكراني): تخطيطات مدمجة وقاموس + جمل تُنزَّل من «مكتبة اللغات» (الإعدادات ← اللغات والتخطيط). BigDictionary صار لكل لغة، والكرة الأرضية تدور على اللغات المفعّلة.
- إعدادات ← المظهر: شريط «حجم الكيبورد» 80%–130%.
- ألوان الداكن أغمق 8% وتحجيم الخطوط والأيقونات مع الحجم.
- تبعية جديدة: commons-compress (فك bz2 لجمل Tatoeba) + قواعد proguard.
- الأصوات: استبدال الصوت المولَّد برمجيًا بملفات حقيقية (key_press_click/delete/modifier.wav في res/raw) عبر SoundPool؛ KeyClickPlayer صار يأخذ Context.
- الضغط المطوّل على الحروف المُشكَّلة: فقاعة عائمة (Popup) تظهر فوق المفتاح مباشرة (مثل iOS) بدل شريط الأعلى، وسحب الإصبع فوقها بدون رفعه ينقّل التحديد؛ دالة جديدة alternatesKeyGestures بـ KeyboardScreen.kt.
- أيقونات شريط الأدوات: توحيد سماكة الخط (1.6) بكل الأيقونات، numpad صار شبكة نقاط 3×3 (مثل circle.grid.3x3)، onehand صار رمز لوحة مفاتيح + سهم بدل شكل الهاتف.
- الحافظة: تصنيف LINK صار يلتقط روابط مرفقة بنص قصير حولها (مو بس رابط صافي)، readClip() صار يلتقط نص الرابط من ClipData.Item.uri غير content:// (حالة text/uri-list)، تقليل التأخير الأول للقراءة (0ms بدل 250ms) لمزامنة أسرع، وزر «فتح» جديد بقائمة بطاقة الحافظة للعناصر من نوع LINK (ClipClassifier.extractUrl + ic_clip_open_link.xml).
- ميزة تحديث التطبيق من ريليس جيتهاب: UpdateManager.kt جديد (فحص GitHub API + تنزيل APK بتقدّم + تثبيت عبر FileProvider)، صلاحية REQUEST_INSTALL_PACKAGES، مسار updates/ بـ clip_file_paths.xml، وواجهة فحص/تنزيل/تثبيت بصفحة «حول» بالإعدادات (UpdateDialog).
- إصلاح علم passwordField العالق: كان لا يُصفَّر بعد الخروج من حقل كلمة مرور، فيمنع التقاط نسخ من أي تطبيق ثاني لاحقًا حتى فتح حقل جديد؛ أضفنا onFinishInput() يصفّره.
- إدارة الكلمات المتعلَّمة: DictionaryPage صارت تعرض قائمة الكلمات (بحث + حذف كلمة واحدة بالضغط على 🗑) بدل مسح الكل فقط؛ LearnedWordsRepository.removeWord(word) جديدة تحذف الكلمة وأي زوج توقّع مرتبط فيها.

## مهمة: فقاعة الأحرف البديلة + لقطات الشاشة بالحافظة + أيقونات خطية + خطأ التحديثات
- فقاعة الضغط المطوّل (آ أ إ ...): استُبدل Popup (لا يظهر داخل نافذة الكيبورد) برسم الفقاعة داخل نفس التركيبة فوق المفتاح مع حصرها بحدود الشاشة، وإخفاء بالون المعاينة أثناء فتحها.
- الحافظة: التقاط لقطات الشاشة حتى لو رافقها نص/رابط، وفحص محتوى الملف لو المزوّد لم يُعلن نوعه؛ زر حذف ظاهر على بطاقة الصورة.
- أيقونات شريط الأدوات والحافظة والتطبيق بنمط خطي رفيع (سماكة 1.25)، ولوحة الأرقام دوائر مجوّفة 3×3.
- التحديثات: إصلاح "Cannot set request property after connection is made" (ضبط الترويسات قبل الاتصال بدل بعده) وتتبّع التحويلات يدويًا.

## مهمة: فقاعة الحافظة + تعديل العناصر + تبديل الإدخال/الحذف + لوحة الحاسبة العلمية
- الحافظة: الضغط المطوّل على بطاقة لم يعد يغطيها بزرّين فقط؛ صارت فقاعة بنمط قائمة iOS فوق خلفية معتمة: بطاقة معاينة العنصر بحدّ أزرق وتحتها فقاعة إجراءات (لصق، تعديل، فتح الرابط للروابط، تثبيت/إلغاء التثبيت، حذف). البطاقة المحددة تظهر بحدّ أزرق، والنقر خارج الفقاعة يغلقها (ClipActionBubble بـ Panels.kt).
- تعديل عنصر الحافظة: خيار «تعديل» يحمّل النص الكامل (حتى الطويل) ويحوّل الكتابة لنص تعديل داخلي بدل حقل التطبيق (KeyboardViewModel: جسر وسيط يحوّل commitText/deleteBackward/performEnter/textBeforeCursor لنص التعديل)، ويظهر مكان شريط الاقتراحات شريط تعديل (✕ إلغاء | النص | ✓ حفظ: ClipEditBar). الحفظ يستبدل العنصر بموضعه نفسه مع إبقاء التثبيت (ClipboardRepository.replace)، والصور غير قابلة للتعديل.
- لوحة الأرقام: تبديل مكان زر الإدخال والحذف (الإدخال صار بمكان الحذف في العمود الأيمن، والحذف بمكان الإدخال).
- لوحة الحاسبة العلمية جديدة (KeyboardPage.CALC + ToolbarItem.CALC + ic_tool_calc): مربع حساب بدل شريط الأدوات (التعبير + الناتج الحي + DEG/RAD + مؤشر 2nd) وشبكة 7×5: sin cos tan log ln √ x² xʸ π e x! Ans % ×10ˣ وأقواس وأرقام وعمليات و=، مع طبقة 2nd (sin⁻¹ cos⁻¹ tan⁻¹ 10ˣ eˣ ∛ x³ ʸ√x). محرك CalcEngine.kt بدقة BigDecimal (40 خانة داخليًا، عرض 15 خانة معنوية)، ضرب ضمني (2π، 3(4+5))، زوايا درجات/راديان مع قيم دقيقة (sin 30° = 0.5 و tan 90° خطأ رياضي)، أرقام عربية حسب الإعدادات. زر «إدراج الناتج» بالشريط السفلي (ضغطة = الناتج، مطوّلة = المعادلة = الناتج). حالة الحاسبة (CalcSession) تبقى عند التنقل بين الصفحات.
- الحاسبة تظهر تلقائيًا بشريط الأدوات لمن لم يحذف أي عنصر منه، ويمكن تفعيلها/ترتيبها من الإعدادات ← شريط الأدوات (decodeToolbar).

## مهمة: تنسيق وجمال إضافي + أنيميشن بنمط لوحة آيفون
- المفاتيح: الضغط لحظي واللون يتلاشى بسلاسة عند الرفع (140ms) مثل iOS؛ بالون معاينة الحرف يظهر بقفزة زنبركية من قاعدته، وفقاعة الأحرف البديلة تظهر بتكبير وتلاشٍ.
- الصفحات: لوحات الإيموجي/الحافظة/التحرير/الحاسبة تدخل بتلاشٍ مع انزلاق خفيف للأعلى (AnimatedContent بدون تحريك الحجم كي لا تهتز نافذة الكيبورد)، وتبديل حروف/أرقام/رموز أو اللغة بتلاشٍ سريع للمفاتيح.
- شريط الأدوات: تبديل الاقتراحات/الأدوات بتلاشٍ، أيقونات الأدوات تظهر بقفزة متتابعة، سهم الفتح يدور بسلاسة، وضغط الأيقونة ينكمش بنابض؛ شريط التعديل يتبادل مع الشريط بتلاشٍ (Crossfade).
- الحافظة: فقاعة الإجراءات تظهر بنابض (تكبير + تلاشي) مع تعتيم تدريجي، البطاقة تنكمش عند الضغط/التحديد، ظل سفلي للبطاقات، وحركة ترتيب عند الإضافة/الحذف (animateItem).
- الحاسبة: ضغط المفاتيح بانكماش ولون متلاشٍ مع ظل سفلي مثل مفاتيح الكيبورد، مفاتيح العمليات بلون أزرق خفيف، مربع الحساب بتدرّج لوني، ناتج = ينبض بنابض، والخطأ يهتزّ أفقيًا.
- تبعية جديدة: androidx.compose.animation:animation.


## مهمة: إصلاح بناء CalcPanel + الحافظة للنصوص الطويلة + تأخير النسخ + أيقونة جديدة
- CalcPanel: إضافة import remember، وإعادة تسمية المتغير المحلي size إلى labelSize (كان يحجب DrawScope.size).
- الحافظة: تنظيف النص الطويل وحساب بصمته بخيط خلفي، واللصق الطويل على دفعات مع yield بين كل دفعة.
- تأخير النسخ: الاستطلاع الدوري صار يقارن بصمة زمن الحافظة (خفيفة) بدل سحب النص الكامل كل 1.5 ثانية، وانتظار 90ms بعد إشعار النسخ.
- واجهة: عدد العناصر بعنوان الحافظة، وطول النص الطويل بشريحة اللصق السريع.
- أيقونة التطبيق جديدة (خلفية متدرجة زرقاء + لوحة مفاتيح بيضاء + نسخة monochrome).

## مهمة: سلاسة الأنيميشن + تصميم لوحة الإيموجي
- الإعدادات: انتقال دفع/رجوع بين الصفحات (AnimatedContent + slide/fade) وCrossfade بين الترحيب والإعدادات.
- صفحات اللوحة (إيموجي/حافظة/حاسبة/تعديل): fade + slide + scale بمنحنيات FastOutSlowIn.
- الإيموجي: تثبيت التمرير على أقرب عمود بنابض ناعم، تكبير نابض للإيموجي المضغوط، خط رفيع بعد عنوان القسم، وأيقونات الفئات بقرص مُلوَّن متحرك مع تكبير خفيف.

## مهمة: أنيميشن تبديل اللغة + إعادة تصميم الحاسبة
- تبديل اللغة: انزلاق المفاتيح (30dp) من جهة اتجاه الكتابة الجديدة مع تلاشٍ ونابض ناعم؛ تأثير الصفحات منفصل بمنحنى LinearOutSlowIn.
- الحاسبة: ارتفاعها صار نفس ارتفاع صفحة الحروف (لا يرتفع الكيبورد)، وتستعمل شكل/زوايا/تباعد مفاتيح اللوحة نفسها، ومربع الحساب مسطّح بلون chip بارتفاع 56dp، وخطوط أصغر.

## مهمة: تقليل التقطّع بالأنيميشن والاستقرار
- الإعدادات: انتقال انزلاق فقط بدون شفافية (طبقة GPU واحدة)، والصفحة الداخلة فوق عند الدخول وتحت عند الرجوع، وتعطيل أنيميشن الحجم.
- صفحات اللوحة: تأخير بسيط لبدء الظهور يخفي لحظة تركيب اللوحة الجديدة، وإزالة scaleIn الثقيل.
- الحاسبة: إزالة أنيميشن اللون من 35 مفتاحًا (بقي تصغير الضغط بطبقة الرسم).
- MainActivity: فحص حالة اللوحة (Binder) صار بخيط خلفي كل 900ms ويكتب الحالة عند التغيّر فقط، بدل الخيط الرئيسي كل 600ms.
- app/src/main/baseline-prof.txt: Baseline Profile يدوي لـ com.semo.keyboard وCompose لترجمة مسبقة عند التثبيت (يقلّل تقطّع أول فتح).

## مهمة: كراش وضع أزرار التنقل + الكتابة الصوتية بدون إنترنت وبلهجات
- تقوية حسابات الارتفاع والـ insets بوضع أزرار التنقل في KeyboardScreen (حدود آمنة بدل قيم سالبة، وقراءة tappableElement محمية).
- الكتابة الصوتية: خيار اللهجة (شامية بأنواعها، مصرية، خليجية، عراقية، مغاربية...) يغيّر وسم اللغة المرسل للتعرّف.
- تنزيل حزم الكلام بدون إنترنت من صفحة جديدة بالإعدادات (الكتابة الصوتية) عبر OfflineSpeech (أندرويد 13+)، مع زر فتح إعدادات النظام للأجهزة الأقدم، وتفضيل التعرّف المحلي اختياريًا.
- تحسين التقاط الكلمات: 8 بدائل من المحرّك، وإعادة ترتيبها بالثقة مع مطابقة القاموس والكلمات المتعلَّمة، وتمرير الكلمات المتعلَّمة كتلميح للمحرّك.
- شريط الصوت: عند «لا اتصال» أو «غير متاح» اللمس يفتح صفحة التنزيل.
- الإصدار 3.8.0 (versionCode 30). لم يُبنَ بـ Gradle بعد.



## مهمة: الكتابة الصوتية العربية المدمجة + كشف وضع التنقل + توسيع التصحيح العربي (3.9.0، versionCode 31)
- المشكلة: حزمة العربية بدون إنترنت تظهر «غير متاحة على هذا الجهاز» (ar-SY) ولا يمكن إجبار النظام على تنزيلها.
- الحل: محرك Vosk مفتوح المصدر (Apache 2.0) مع نموذج vosk-model-ar-mgb2-0.4 (حوالي 333 ميغابايت) يُنزَّل من alphacephei.com بدعم الاستئناف ويعمل على أي جهاز بدون إنترنت. يُستخدم تلقائيًا للعربية عند عدم توفر تعرّف النظام أو فشل الشبكة، أو دائمًا لو فُعّل خيار «المحرك المدمج أولًا». قسم جديد بصفحة الكتابة الصوتية (تنزيل/إلغاء/حذف).
- حدود: الفصحى أدق من اللهجات، والنموذج كبير ويحتاج ذاكرة ومساحة حوالي 1 غيغابايت، ولا يوجد فحص checksum.
- وضع التنقل: كشف أقوى بالتصويت بين مفتاح سامسونغ وnavigation_mode وإعداد النظام، مع احتياطي من قياس الـ inset. بوضع الأزرار الثلاثة لا يُرسم صف الكرة وزر الإخفاء (الكرة داخل صف الحروف السفلي وزر النظام يتولى الإخفاء)، وبوضع الإيماءات لا شيء يتغير.
- التصحيح العربي: جدول جديد assets/dict/ar_fix.txt (حوالي 1680 زوجًا: همزات، تاء مربوطة، ألف مقصورة، همزة على واو ونبرة، عبارات ثابتة)، مع دعم السوابق و ب ل ك ولل، وتصحيح ه←ة وي←ى حسب القاموس، ومنع التصحيح الاحتمالي عند قاموس صغير.
- لم يُبنَ بـ Gradle بعد.


## مهمة: إعادة تصميم شريطي الترجمة والصوت (3.9.1، versionCode 32)
- ui/keyboard/BarWidgets.kt جديد: LiveWave (موجة حية من مستوى الميكروفون مع تلاشي الحواف)، PulseRings (حلقات نبض حول الميكروفون)، Shimmer (لمعان أثناء الترجمة)، TypingDots، ورموز مرسومة (إغلاق، صح، سهم).
- TranslateBar: كبسولة لغة بتدرّج أزرق مع سهم يدور عند فتح القائمة، النتيجة تدخل بانزلاق وتلاشٍ، إطار يتلوّن حسب الحالة (تحميل/نجاح/خطأ)، زر ✓ يظهر بنابض لإدراج الترجمة.
- VoiceBar: ميكروفون نابض مع حلقات، موجة متحركة تعرض ما تنطقه، النص المباشر يتتبّع آخر الكلام مع تلاشي الحواف، ألوان حالة الخطأ.
- لم يُبنَ بـ Gradle بعد.


## مهمة: إصلاح الحافظة (لقطات الشاشة والنصوص الطويلة) + أصوات الكتابة الصوتية + تصميم الشريطين وأزرار الأدوات (3.9.2، versionCode 33)
- لقطات الشاشة: سبب عدم الالتقاط أن استعلام MediaStore كان يمرّر LIMIT داخل ترتيب الفرز وهذا يُرفض بأندرويد 11 وما فوق، والخطأ يُبتلع بصمت. صار الاستعلام عبر Bundle (QUERY_ARG_LIMIT وأعمدة الفرز). أُضيف ContentObserver على MediaStore.Images يلتقط اللقطة لحظة حفظها حتى لو اللوحة مخفية، مع إعادة محاولة (250 إلى 2600ms) لأن الملف قد يكون قيد الكتابة. المعرّف lastShotId يُسجَّل بعد نجاح الحفظ فقط، وفحص عند ظهور اللوحة، والاستطلاع كل 5 ثوانٍ بدل 10، ونافذة البحث 5 دقائق، وأسماء إضافية تبدأ بـ Screen.
- النصوص الطويلة: علامات «تم الالتقاط» (lastCapturedClip وlastClipTs) كانت تُسجَّل قبل نجاح الحفظ، فأي فشل عابر يمنع إعادة المحاولة نهائيًا. صارت تُسجَّل بعد النجاح، مع عدّاد فشل (3 محاولات) لتفادي الحلقات، ومحاولات قراءة أطول للأنظمة البطيئة (حتى 1.2 ثانية)، والنص الفارغ يُعتبر معالَجًا. حدّ النص المحفوظ صار مليون حرف. بطاقة الحافظة تعرض عدد أحرف النص الطويل (مثل 12K).
- الأصوات: res/raw/voice_start.wav وvoice_end.wav وvoice_cancel.wav (نغمتان صاعدتان للبدء، نازلتان للإنهاء، نغمة قصيرة هابطة للإلغاء). ime/VoiceCues.kt: VoiceCuePlayer (SoundPool) وSystemBeepMuter. VoiceInput يشغّل الصوت عند البدء (والتعرّف يبدأ بعد 170ms كي لا يلتقطه الميكروفون) وعند الإنهاء وعند إلغاء المستخدم (cancelByUser). الصوت يتبع إعداد صوت الضغط (VoiceOptions.cueVolume).
- كتم صوت محرك النظام: SystemBeepMuter يكتم STREAM_MUSIC فقط لفترات قصيرة حول startListening وstopListening وonEndOfSpeech والنتائج والأخطاء ثم يعيده (يُعاد أيضًا في release عند إنهاء الخدمة). لا نكتم قناة الرنين عمدًا كي لا يتغيّر وضع الرنين. لو كان صوت المحرك على قناة غير الوسائط فلن يُكتم؛ المحرك المدمج Vosk بلا أي صوت.
- الشريطان: BarWidgets.kt فيه rememberBarEnter وbarEntrance (دخول بنابض: انزلاق وتلاشٍ وتكبير)، BarCapsule (كبسولة موحّدة بتدرّج وحدّ متلوّن وتوهّج حسب الحالة)، BarCloseButton (انكماش ودوران عند الضغط). شريط الترجمة: توهّج أثناء الترجمة ونبض لشريحة اللغة. شريط الصوت: توهّج يتبع مستوى الصوت، وميكروفون بتدرّج.
- أزرار شريط الأدوات: لكل أداة لون خاص (تدرّج خفيف وحدّ رفيع وأيقونة بلون الأداة)، ضغط بنابض مرتد مع رفع الأيقونة، وحالة «نشط» متحرّكة للصفحة المفتوحة (إيموجي، حافظة، أرقام، حاسبة، تحرير).
- لم يُبنَ بـ Gradle بعد؛ راجع مخرجات البناء أولًا لو ظهر خطأ.

## إزالة صوت النظام نهائيًا، أيقونة جديدة، إخفاء الأيقونة (v3.9.3, versionCode 34)
- VoiceInput.start: builtinReady() صار كافيًا وحده لتشغيل المحرك المدمج (Vosk) فورًا، بدون أي شرط على voiceBuiltinFirst؛ العربية بعد تنزيل النموذج ما بتوصل أبدًا لمحرك النظام/جوجل (كانت تُستخدم أولاً بالوضع الافتراضي وتتحول للمدمج فقط عند فشلها). voice_builtin_pref switch بصفحة الصوت صار نص حالة ثابت (voice_builtin_always_on) بدل التبديل، لأنه صار سلوكًا إجباريًا.
- أيقونة التطبيق: إعادة رسم ic_launcher_background/foreground/monochrome (تدرّج أغنى، ظل طبقي، شارة بريق صغيرة)، نفس نظام adaptive icon الحالي.
- إخفاء الأيقونة: AndroidManifest فيه الآن activity-alias منفصل (.ui.MainActivityLauncher) حامل intent-filter الـ LAUNCHER بدل MainActivity نفسها؛ util/AppIconVisibility.kt يبدّل حالته (ENABLED/DISABLED) عبر PackageManager. SemoKeyboardService فيه الآن android:settingsActivity=".ui.MainActivity" (زر الإعدادات بقائمة لوحات المفاتيح بالنظام) كطريق رجوع مضمون حتى لو الأيقونة مخفية؛ وزر الإعدادات داخل شريط أدوات اللوحة (MainActivity::class.java صريح) يشتغل بنفس الطريقة بغض النظر عن حالة الـ alias.
- SemoSettings.hideAppIcon + Keys.HIDE_APP_ICON + setHideAppIcon؛ تبديل بصفحة "الحافظة والخصوصية" (SwitchRow) مع LaunchedEffect(settings.hideAppIcon) يطبّق الحالة الفعلية على الـ alias عند كل تحميل للصفحة (حماية من أي تعارض).
- لم يُبنَ بـ Gradle بعد؛ راجع مخرجات البناء أولًا لو ظهر خطأ.

## مهمة: إصلاح إخفاء الأيقونة + حذف الكلمات نهائيًا من شريط الاقتراحات (3.9.4، versionCode 35)
- سبب بقاء الأيقونة: من أندرويد 10 يعرض اللانشر أيقونة بديلة تفتح «معلومات التطبيق» لأي تطبيق غير نظامي يطلب أذونات وعنده نشاط إطلاق مفعّل افتراضيًا بالمانيفست، حتى لو عطّلناه وقت التشغيل. صار الـ alias غير مفعّل افتراضيًا بالمانيفست ويُفعَّل وقت التشغيل فقط لما تكون الأيقونة ظاهرة. MainActivity فيها فئة INFO فيبقى زر «فتح» بالمثبّت ومعلومات التطبيق شغّال.
- مزامنة الحالة من الإعداد المحفوظ عند فتح التطبيق وعند تشغيل خدمة اللوحة.
- الضغط المطوّل على أي كلمة بالشريط (أو الكلمة المكتوبة) يحذفها من الكلمات المتعلَّمة وأزواج التوقّع ويمنع ظهورها بالاقتراحات والتصحيحات والتتمة والسحب، ولا تُتعلَّم ثانيةً.
- شريط الاقتراحات: تظليل عند الضغط، تصغير الخط للعبارات الطويلة، إشعار حذف مع زر «تراجع» وخط عدّ تنازلي، ودعم الوصول (TalkBack).
- صفحة القاموس بالإعدادات: قسم «الكلمات المحذوفة من الاقتراحات» مع استعادة كلمة أو الكل.
- لم يُبنَ بـ Gradle بعد؛ راجع مخرجات البناء أولًا لو ظهر خطأ.

## مهمة: تخفيف استهلاك الذاكرة وسلاسة الواجهة + أيقونة جديدة (3.9.5، versionCode 36)
- نموذج Vosk (حجمه الكبير بالذاكرة) كان يبقى محمّلًا 90 ثانية بعد انتهاء الكتابة الصوتية فيضغط على عملية اللوحة كلها. صار التحرير بعد 20 ثانية من الخمول، ومع onTrimMemory (إخفاء الواجهة أو ضغط ذاكرة) يُحرَّر فورًا إن لم يكن قيد الاستخدام (VoskModelManager.trim مع علم busy)، وتُفرَّغ كاشات الاقتراحات والترجمة.
- شريط الترجمة: حركة نبض شريحة اللغة كانت تعمل بلا توقف حتى بدون تحميل (تُبقي الشاشة ترسم كل إطار)؛ صارت تُنشأ فقط أثناء الترجمة.
- خلفية المفاتيح: لون الخلفية المتحرك صار يُقرأ بمرحلة الرسم (drawBehind مع drawOutline) بدل background، فلا يعاد تركيب المفتاح عند كل إطار من حركة الضغط.
- الأيقونة: تصميم جديد، مفتاح لوحة أبيض ثلاثي الأبعاد على خلفية بنفسجية بتوهج وردي، عليه موجة صوت (عمود وسطي بتدرّج برتقالي-وردي) وزر مسافة صغير. تحديث ic_launcher_background وforeground وmonochrome (حدّ المفتاح وموجة الصوت لأيقونة الثيم) وic_logo المستخدم بالإعدادات والترحيب.
- لم يُبنَ بـ Gradle بعد؛ راجع مخرجات البناء أولًا لو ظهر خطأ.

## مهمة: إصلاح لصق النصوص الطويلة والمنسوخة من تطبيقات أخرى، دورة الحياة، وإزالة غير المستخدم (3.9.6، versionCode 37)
- لصق النص الطويل: عملية التحرير الدفعية كانت لا تُغلق (endBatchEdit) لو حصل استثناء بمنتصف الدفعات فيتجمّد الحقل؛ صار الإغلاق بـ finally. الدفعات تمرّ عبر Mutex بحيث لا تتداخل كتابة جديدة مع لصق جارٍ، وعند الفشل تُلصق بقية النص فقط عبر الحافظة بدل تكرار ما أُدرج.
- النسخ من تطبيقات أخرى: العناصر المتعددة بالمقطع الواحد تُجمع بأسطر بدل أخذ أول عنصر، وتحويل HTML محمي بحد حجم ومن الاستثناءات، وحذف رمز الاستبدال U+FFFC (صور داخل النص)، وتوحيد نهايات الأسطر CRLF وCR إلى LF قبل الحفظ.
- بصمة التكرار صارت FNV 64 بت مع الطول بدل hashCode وحده (تقليل تصادم النصوص الطويلة).
- عنصر الحافظة الطويل لو ملفه مفقود يُلصق بمعاينته بدل أن لا يحدث شيء. تعديل عنصر طويل كان يقصّ نصه إلى آخر 200 ألف حرف عند الحفظ؛ الحد صار نفس حد التخزين (مليون حرف).
- ClipTextStore: حذف الملف المؤقت عند فشل الكتابة، وتحديث وقت الملف الموجود. ClipboardRepository.pruneOrphans مع ClipTextStore.retain وClipImageStore.retain: يمسح ملفات نصوص وصور أيتام (عمرها 10 دقائق فأكثر وغير مرجعية بالسجل)، ويُستدعى من دورة التنظيف بالخدمة، ويتخطى السجل الفارغ احتياطًا.
- دورة الحياة: onDestroy يلغي clipJob ويمسح كل مهام mainHandler (كان pollTask يبقى مجدولًا)، وMainActivity يربط مزامنة الأيقونة بـ lifecycleScope بدل CoroutineScope يتيم.
- إزالة غير المستخدم: dismissFreshClip، DictionaryManager.isAvailable وhasDownloaded، setVoiceBuiltinFirst وكل سلسلة voiceBuiltinFirst وVoiceOptions.builtinFirst، PasteGreen، IosSnappyDamping وIosBouncyDamping، VoskModelManager.ARABIC_LABEL، نصان voice_builtin_pref_*، سبع أيقونات drawable غير مستعملة، و184 import زائدًا.
- لم يُبنَ بـ Gradle بعد (لا شبكة ببيئة التنفيذ)؛ راجع مخرجات البناء أولًا لو ظهر خطأ.

## مهمة: ميزة آيفون للترقيم + استقرار التطبيق (3.9.7، versionCode 38)
- ترقيم بنمط آيفون: بعد اختيار اقتراح أو كلمة من الكتابة بالسحب (تُضاف مسافة تلقائيًا)، كتابة علامة ترقيم (. , ! ? ; : ، ؛ ؟) تحذف تلك المسافة وتضع العلامة، ومع . , ! ? ، ؟ تضيف مسافة بعدها وتفعّل الحرف الكبير بعد نهاية الجملة. العلم autoSpace يُصفَّر مع أي ضغطة أخرى، ولا يعمل بحقول البريد والروابط وكلمات المرور لأن الاقتراحات معطّلة فيها.
- استقرار: كل launch بالـ ViewModel صار عبر launchSafe مع CoroutineExceptionHandler (استثناء بالخلفية لا يُسقط عملية اللوحة)، وبقية الـ launch الخلفية فيها المعالج نفسه. مخزن DataStore فيه ReplaceFileCorruptionHandler لتفادي كراش متكرر لو تلف ملف الإعدادات.
- لم يُبنَ بـ Gradle بعد.

## مهمة: تسهيل التحكم بلوحة حقول الروابط والبريد (3.9.8، versionCode 39)
- صف الأسفل بحقل الرابط (مثل شريط عنوان كروم): شريط المسافة أعرض (3.0 بدل 2.2، وبوضع الأزرار 2.4 بدل 1.8) لأن الكتابة العربية بالبحث تحتاجه، ومفتاح الإدخال أضيق قليلًا (2.0).
- ضغط مطوّل على النقطة: - _ ~، وعلى /: ? & = # :، وعلى .com: .net .org .sa .edu .io، وعلى @ بحقل البريد: _ - +.
- لم يُبنَ بـ Gradle بعد.

## مهمة: حذف ملف حزمة الصوت المضغوط بعد الاستخراج (3.9.9، versionCode 40)
- VoskModelManager.extract يحذف ملف ar.zip.part (حوالي 333 ميغابايت) فور انتهاء فك الضغط والتحقق من النموذج، قبل نقل المجلد، فينخفض الحد الأقصى لاستهلاك المساحة. يبقى المجلد المستخرج فقط.
- cleanLeftovers: يمسح بقايا ar.zip.part وar.tmp لو النموذج جاهز (تبقى لو انتهت العملية أثناء الاستخراج)، ويُستدعى من refresh عند فتح صفحة الصوت ومن onCreate بالخدمة. لا يمسح شيئًا أثناء تنزيل جارٍ أو لو النموذج غير جاهز (يبقى الملف للاستئناف).
- لم يُبنَ بـ Gradle بعد.

## مهمة: التنبؤ والتصحيح لا يعملان بحقول البحث (3.10.0، versionCode 41)
- السبب: الخدمة كانت تعطّل الاقتراحات والتصحيح بكل حقل نوعه URI، وشريط كروم وبحث قوقل ومتصفحات كثيرة تعلن حقل البحث بهذا النوع، فيبدو أن الميزتين لا تعملان بها.
- الحل: الاقتراحات والتنبؤ بالكلمة التالية تعمل الآن بحقول URI. التصحيح التلقائي وتعلّم الكلمات يبقيان معطّلين بها كي لا تتغير الروابط. حقول البريد وكلمات المرور وغير النصية بلا تغيير.
- لم يُبنَ بـ Gradle ولم يُجرَّب على جهاز.

## مهمة: توسيع التصحيح العربي، إصلاح التعلّم، شريط أدوات قابل للتمرير، وكتابة ذكية (3.11.0، versionCode 42)
- شريط الأدوات: لو عدد العناصر المفعّلة أكبر من عرض الشريط (46dp لكل عنصر) يصير الصف قابلًا للتمرير أفقيًا بدل أن تختفي الأزرار خلف الشاشة؛ وإن اتسعت يبقى التوزيع المتساوي القديم (BoxWithConstraints في TopStrip).
- إصلاح التعلّم: أي كلمة تُكتب مرة واحدة (حتى لو غلط) كانت تُحفظ فتصير «معروفة» للتدقيق الإملائي فلا تُصحَّح مرة ثانية. الآن التدقيق يعتمد فقط الكلمات التي تكررت 3 مرات فأكثر (LearnedWordsRepository.trustedWords)، أما الإكمال والتنبؤ فيستعملان كل الكلمات كما قبل.
- تعلّم من اختيارات المستخدم: لو كتب كلمة غير معروفة واختار تصحيحها من الاقتراحات (مسافة تعديل 2 أو أقل) تُسجَّل (learned_fixes)، وبعد تكرارها مرتين تُصحَّح تلقائيًا بنفسها. الرجوع بـ Backspace بعد تصحيح تلقائي ينسى هذا التصحيح ويضيف الكلمة لقائمة المرفوضات. المفتاح ضمن KEEP_ON_RESET ويُمسح مع مسح الكلمات المتعلَّمة.
- التصحيح العربي: AutoCorrect يختصر تمطيط الحروف (شكراااا ← شكرا، مرررة ← مرة) ويستثني الضحك والتعبير (ههههه، اااا، ححح)، ويفهم سوابق التعريف (وال، بال، كال، فال، وبال، وكال، وفال) مع جدول ar_fix.txt. أضيفت حوالي 110 زوجًا جديدًا للجدول (همزات، تاء مربوطة، ألف مقصورة، عبارات ملتصقة مثل الحمدلله وانشاءالله).
- زر «الكتابة الذكية» (ToolbarItem.SMARTFIX، أيقونة ic_tool_smartfix): يصحّح آخر 400 حرف قبل المؤشر دفعة واحدة (الإملاء والهمزات والتاء والتمطيط وتعلّمات المستخدم)، ويحوّل ? و , إلى ؟ و ، بعد حرف عربي، ويحذف المسافات المكررة وقبل الترقيم، ويكبّر أول الجمل اللاتينية. الضغط الثاني مباشرة يرجّع النص الأصلي. معطّل بحقول الروابط وكلمات المرور. يظهر مرة واحدة لمن عنده شريط محفوظ (TOOLBAR_SMARTFIX_SEEN) ثم يتحكم به المستخدم.
- لم يُبنَ بـ Gradle ولم يُجرَّب على جهاز؛ راجع مخرجات البناء أولًا لو ظهر خطأ.

## مهمة: تنزيل تلقائي لقاموس العربية (3.11.1، versionCode 43)
- السبب: التصحيح الإملائي الذكي بالعربي يبقى متوقفًا ما لم يتجاوز القاموس 3,000 كلمة (MIN_ARABIC_DICTIONARY)، والقاموس المدمج نحو 780 كلمة فقط، والتنزيل كان يدويًا من الإعدادات فمن لم ينزّله لا يعمل عنده.
- الحل: MainActivity.autoDownloadArabicDictionary ينزّل قاموس العربية (100 ألف كلمة) ونموذج الجمل تلقائيًا عند فتح التطبيق لو لم يكونا منزَّلين، وبمهلة 6 ساعات بين المحاولات الفاشلة (SharedPreferences dict_auto). الخدمة والتطبيق بنفس العملية فيُحمَّل القاموس للوحة فورًا.
- الجرد: ايسبل (Ayaspell/hunspell-ar) مرخّص GPL/LGPL/MPL لكنه مبني على معاجم تراثية وفيه كلمات غير مستعملة، ولم يُدمج.
- لم يُبنَ بـ Gradle ولم يُجرَّب على جهاز.

## مهمة: الكتابة الصوتية بمحرك Vosk فقط وبلا إيقاف تلقائي (3.12.0، versionCode 44)
- حذف كل مسار SpeechRecognizer (محرك جوجل/النظام) من ime/VoiceInput.kt: صار الصوت يعمل عبر VoskVoice فقط. لو نموذج Vosk غير منزَّل أو اللغة غير العربية تظهر حالة UNAVAILABLE (الشريط يفتح صفحة الصوت للتنزيل).
- السبب بتداخل الأصوات: مفتاح الميكروفون كان يبدّل إلى لوحة الصوت الخاصة بالنظام (جوجل) عبر startVoiceInput؛ صار يفتح شريط الصوت الداخلي (openVoice) مثل زر شريط الأدوات.
- التسجيل مستمر: حلقة Vosk لا تتوقف إلا بزر الإيقاف أو الإلغاء (انتهاء الصمت لا يوقفها)؛ زالت جولات الصمت (MAX_SILENT_ROUNDS) التي كانت توقف مسار جوجل.
- صفحة إعدادات الصوت: حذف قسمي اللهجة (لا يؤثر على Vosk) وحزم جوجل دون اتصال؛ بقي قسم تنزيل المحرك المدمج. ملف OfflineSpeech.kt وحقول VoiceOptions بقيت بلا استعمال.
- لم يُبنَ بـ Gradle ولم يُجرَّب على جهاز.

## مهمة: نماذج صوتية Vosk اختيارية لكل اللغات (3.13.0، versionCode 45)
- VoskModelManager صار متعدد اللغات: ملف لكل لغة تحت filesDir/vosk/<رمز اللغة> (العربي بنفس المسار القديم فتبقى التنزيلات الحالية)، وحالة كل لغة في StateFlow<Map> (states وstateOf)، وتنزيل واستئناف وحذف وإلغاء لكل لغة على حدة. نموذج واحد فقط يُحمَّل بالذاكرة (تحميل لغة أخرى يحرّر السابق).
- VoskModels: قائمة النماذج من model-list.json الرسمي: العربية vosk-model-ar-mgb2-0.4 (333 MB) والباقي small: en-us-0.15، fr-0.22، es-0.42، de-0.15، tr-0.3، ru-0.22، fa-0.42، pt-0.3، it-0.22، nl-0.22، pl-0.22، uk-v3-small (من 32 إلى 144 MB). الإندونيسية بلا نموذج رسمي فتظهر «لا يوجد نموذج».
- VoiceInput يختار النموذج من لغة الكيبورد الحالية (رمز الوسم)، وVoskVoice.start(code). بلا نموذج منزَّل = UNAVAILABLE فيفتح الشريط صفحة التنزيل.
- صفحة إعدادات الصوت: قائمة بكل لغات الكيبورد، لكل لغة الحجم والحالة وزر تنزيل/إلغاء/حذف.
- التحقق من اكتمال الملف صار بالحجم الرسمي لكل نموذج، وفحص بنية النموذج am/final.mdl أو conf/model.conf.
- لم يُبنَ بـ Gradle ولم يُجرَّب على جهاز.

## مهمة: تنزيل الصوت بلا ملف zip، صفحة التنزيلات والتخزين، وإصلاح الكاش (3.13.1، versionCode 46)
- حزم Vosk: صار التنزيل يفك الضغط مباشرة من الشبكة إلى مجلد مؤقت دون حفظ ملف zip على القرص إطلاقًا، فلا يتضاعف الحجم حتى لو انقطعت العملية. التحقق من اكتمال التنزيل بحجم المحتوى، وتصنيف الفشل (شبكة/مساحة/تالف). بقايا الإصدارات السابقة (zip.part وtmp) تُمسح تلقائيًا عند فتح الصفحة وعند تشغيل الخدمة وعند مسح الكاش. لا استئناف للتنزيل بعد انقطاعه (يبدأ من جديد).
- صفحة جديدة «التنزيلات والتخزين» بالإعدادات تجمع: المساحة المستعملة، حزم الصوت لكل لغة (مع حجمها)، قواميس ونماذج الجمل لكل لغة (تنزيل/تحديث/حذف)، والكاش. التحديثات بقيت بصفحة «حول». مكتبة اللغات بصفحة اللغات صارت للتفعيل فقط. حالة التنزيل تبقى صحيحة لو غادرت الصفحة وعدت (DictionaryManager.activeLanguage).
- الكاش: زر المسح اليدوي صار يمسح كل شيء فورًا (كان يتخطى أي ملف أحدث من 30 دقيقة)، ويمسح صور الإيموجي المخزنة بالذاكرة وبقايا التنزيلات، ويعرض الحجم القابل للمسح قبل الضغط وبعده. الدورة التلقائية بقيت بحماية 30 دقيقة ولا تمس تنزيلًا جاريًا.
- لم يُبنَ بـ Gradle ولم يُجرَّب على جهاز.

## مهمة: أحدث نماذج Vosk، قواميس أضخم، ونموذج جمل أكبر (3.14.0، versionCode 47)
- Vosk: الكتالوج من model-list.json الرسمي. لكل لغة خياران: «قياسي» (small) و«الأدق» (أحدث نموذج كبير أو lgraph): عربي ar-0.22-linto-1.1.0 (1.3 GB)، إنكليزي en-us-0.22-lgraph (124 MB)، فرنسي fr-0.22، إسباني es-0.42، ألماني de-0.21، روسي ru-0.42، فارسي fa-0.42، برتغالي pt-fb-pruned، إيطالي it-0.22، هولندي nl-spraakherkenning-0.6-lgraph، أوكراني uk-v3-lgraph. التركي والبولندي بلا نموذج أكبر رسمي. العربي القياسي صار small-ar-0.3 لأن ar-mgb2-0.4 صار قديمًا (obsolete) في القائمة الرسمية؛ من نزّله يظهر له «قديم» ويقدر يبدّل.
- معرّف النموذج المنزَّل يُحفظ داخل .ready (العلامة القديمة "1" تُفهم كالنموذج القديم). النماذج فوق 700 MB تُمنع على أجهزة ذاكرتها أقل من 5 GB لأن كالدي يحمّل النموذج كله بالذاكرة وقد تُغلق اللوحة. فحص المساحة صار 1.5× حجم الملف.
- القاموس: حتى 250 ألف كلمة (كان 100 ألف) من قائمة FrequencyWords الكاملة، مع حذف الكلمات التي ترددها أقل من 3 (أغلبها أخطاء إملائية)، وعلامة إصدار تعرض «تحديث» للقواميس القديمة؛ والعربي القديم يُحدَّث تلقائيًا عند فتح التطبيق.
- نموذج الجمل: حتى 300 ألف جملة من Tatoeba (كان 90 ألف) ومفردات حتى 80 ألف كلمة (كان 24 ألف)؛ مفاتيح الثنائيات والثلاثيات وُسّعت من 15 إلى 20 بت لاستيعاب ذلك. النموذج المخزَّن سابقًا يبقى متوافقًا لأن التنسيق النصي لم يتغير.
- لم يُبنَ بـ Gradle ولم يُجرَّب على جهاز. مصدر ليبزيغ (Leipzig) محجوب بتحقق بشري فلم يُعتمد.

## 3.15.0 (versionCode 48)
- تنظيف: حذف OfflineSpeech.kt وخيارات اللهجة والتفضيل دون اتصال غير المستخدمة، و~40 نصًا ميتًا، وأيقونة SMARTFIX، وثوابت وحقول غير مستعملة وImports زائدة.
- تصحيح الجملة صار تلقائيًا بدل أيقونة شريط الأدوات: يعمل بعد (. ! ؟ ?) ثم مسافة أو عند الإدخال، وله مفتاح تفعيل بإعدادات الكتابة (auto_sentence_fix، مفعّل افتراضيًا). زر الحذف مباشرة بعده يرجّع النص الأصلي. يتجاوز الروابط والإيميلات والاختصارات.
- الحافظة: لا إعادة كتابة عند نسخ العنصر الأول نفسه، وتجاهل تثبيت عنصر غير موجود، وسقف النصوص القصيرة 60.
- الاستقرار: @Immutable على حالات الواجهة (KeyboardUiState وغيرها) لتقليل إعادة الرسم.
- تخطيطات: وDvorak وColemak للإنجليزية، وخيار ترتيب لكل لغة (فرنسي/ألماني/تشيكي/مجري/تركي F)، ولغات جديدة: التشيكية، الرومانية، السويدية، الدنماركية، النرويجية، الفنلندية، المجرية، الكتالونية.
- الإيموجي: بحث بمفاتيح اللوحة نفسها (زر العدسة بالشريط السفلي)، قسم المفضلة (ضغطة مطولة ثم نجمة)، وحفظ درجة البشرة المختارة لكل إيموجي.
- لم يُبنَ المشروع هنا (لا Gradle)؛ يُراجع البناء من GitHub Actions.

## 3.15.1 (versionCode 49)
- الإيموجي: القائمة كاملة (حوالي 1900 إيموجي بلا درجات البشرة) مولَّدة من خط Noto 15.1 بعد استبعاد التسلسلات غير القياسية؛ تُضاف فوق الأقسام الحالية (EmojiExtra.kt) وتُفلتر وقت التشغيل بما يدعمه خط الجهاز. كل الأعلام (258 + إنجلترا واسكتلندا وويلز)، كل أزواج الجنس/المهن/العائلات/القلوب الجديدة.
- درجات البشرة صارت تعمل على كل التسلسلات المركبة (المهن، الجنس، الأزواج) عبر EmojiTones.kt بدل الإيموجي المفرد فقط.
- تصميم جديد: شريط أقسام علوي قابل للتمرير (القسم الحالي يظهر باسمه)، وشريط سفلي (ABC + كبسولة بحث + حذف)، ونافذة الضغط المطوّل تعرض معاينة الإيموجي مع الدرجات والنجمة.
- البحث بالاسم يشمل الآن كل الإيموجي (أسماء يونيكود وأسماء الدول بالعربية والإنجليزية).
- ذاكرة الصور: سقف 64MB وتحضير مسبق لأقرب 900 إيموجي فقط، وتسخين القوائم بالخلفية عند إنشاء اللوحة.

## 3.15.2 (versionCode 50)
- إرجاع تخطيط Gboard العربي إلى ترتيبه الأصلي (ذ بالصف الثالث) بعد أن استبدلته بالخطأ.

## 3.16.0 (versionCode 51)
- ميزة جديدة: إغلاق الأقواس والاقتباسات تلقائيًا ( [ { " (خيار بإعدادات الكتابة، مطفأ افتراضيًا). كتابة علامة الإغلاق تتخطاها، وزر الحذف مباشرة بعد الفتح يحذف الزوج. تعمل بحقول النص العادية فقط، وتتحقق من الحرف بعد المؤشر عبر InputConnection فلا تتأثر بالنص العربي (RTL).
- ميزة جديدة: متغيرات داخل الاختصارات النصية: {date} {time} {datetime} {day} تُملأ وقت الاستخدام.
- تنظيف: حذف متغيرين مكررين بمزوّد التخطيطات.
- مراجعة يدوية كاملة لكل تغييرات الإصدارات 3.15.x (لا Gradle هنا): تحقق من الحقول والـ Imports والأقواس.

## 3.18.0 (versionCode 53)
- Clipboard capture: web images copied with a link as text are stored as images; html with only an image stores the image address; text files copied as content URIs are read and stored whole; junk content:// strings are no longer saved as text; the first image URI among several items is used.
- Image store: concurrent saves no longer delete each other's temp files, more formats (bmp, heic, heif, avif, svg), limit 64 MB.
- Large text: stored limit raised from 1M to 10M characters, big pastes use larger chunks; keyboard edit limit unchanged (1M).
- History limits raised: 100 short, 30 long, 25 images.
- Clipboard panel: filter chips by kind (all, text, links, code, images) shown when more than one kind exists; new Copy action in the long-press menu for text, long text and images (InputBridge.copyToClipboard, copyImageToClipboard).
- Not built with Gradle here; check CI output first.

## 3.19.0 (versionCode 54)
- 123 and ABC switch: the old color fade is gone (keys are recreated per page, so no background color animation between key types); rows now rise in with a staggered iOS-style slide and soft fade (IosPush easing, row delay 22ms). Also plays when returning from emoji, clipboard, edit, calc or translate pages.
- Panel pages (emoji, clipboard, edit, calc, translate) enter with a slight rise and scale (iosEnter modifier in KeyboardScreen.kt); no change to panel height, so the keyboard window does not resize.
- Top strip mode switch (suggestions, translate, voice, clip edit, emoji search) uses vertical slide with fade instead of a cross fade; toolbar open and close uses scale with fade.
- App root (onboarding to settings) uses scale with fade, matching the iOS dissolve-zoom.
- All animations still follow the animation speed setting; speed 0 keeps them instant.
- Not built with Gradle here; check CI output first.

## 3.20.0 (versionCode 55) — لم يُبنَ هنا، راجع CI
- صوت النقر: ملفات WAV جديدة أطول وأنعم (16–30ms بدل 4–19ms) مع تلاشٍ بنهاية العينة، وصوت مستقل للمسافة (key_press_space)، وتنويع نغمة الحروف ±3% داخل KeyClickPlayer.
- KeyFeedback.SPACE: المسافة لها صوت واهتزاز خاصان (يطابق اهتزاز المفاتيح الوظيفية).
- التصحيح الإنجليزي: جدول أوسع (أخطاء شائعة واختصارات مثل thx/pls) + إصلاح Caps Lock العرضي (hELLO → Hello) بشرط أن تكون الكلمة صالحة بالقاموس.
- اختبارات: أُضيف app/src/test/.../AutoCorrectTest.kt وتبعية junit.
- التصحيح العربي: +227 زوجًا بجدول ar_fix.txt (لاكن/هاذا/ذالك، ظ↔ض، سؤال/مسؤول/شيء، تنوين خاطئ «شكرأ»، التصاق «لايوجد»/«صباحالخير»/«اللهيحفظك»، أشهر وأيام) و+10 عبارات بـ ar_rules.txt. رُفض أي مفتاح هو كلمة صحيحة بقاموس ar_core/ar_extra.
- tools/build_ar_fix.py: يولّد مرشّحي تصحيحات من قوائم تردّدات تنزّلها (FrequencyWords وغيرها) مع فلتر أمان؛ الناتج يُراجع يدويًا ثم يُلصق بـ ar_fix.txt.
- GitHub Action جديد (.github/workflows/update-ar-fix.yml): شهريًا أو يدويًا ينزّل قائمة تردّدات، يشغّل tools/build_ar_fix.py ثم tools/check_ar_fix.py، ويفتح PR يحدّث assets/dict/ar_fix_auto.txt للمراجعة. لا دمج تلقائي. يتطلب تفعيل «Allow GitHub Actions to create and approve pull requests» بإعدادات الريبو.
- AutoCorrect يحمّل ar_fix_auto.txt (المولَّد) ثم ar_fix.txt (اليدوي) فوقه، فيتغلّب اليدوي.
- ar_extra.txt: +76 كلمة لهجية (بدكم، قديش، شفيك، هالحين، معليش...) حتى لا تُعامَل كأخطاء ولا تُستبدل.

## 3.24.0 (versionCode 59) - not built here, check CI
- Auto fit to screen: new switch (default on) in Appearance. Key height is fitted to a share of screen height (portrait, landscape, tablet), and the globe and hide buttons get their raise and inward offset automatically from the display corner radius (API 31+) and the navigation style. Manual positions still take priority. Logic in domain/logic/AutoFit.kt.
- More Arabic dictionaries: Downloads page has a new section with five optional packs (Leipzig Wikipedia 1M, Leipzig news 1M, Ayaspell Hunspell, Arabic Wiktionary titles, Arabic Wikipedia titles). Words are stored as sorted 64-bit hashes (memory mapped, ExtraWords) used for spell checks and known-word tests; frequency packs also add their top 60k words to the Arabic suggestion dictionary. Code in data/ArabicPacks.kt.
- Sources and URLs could not be checked in this environment (no network).

## 3.25.0 (versionCode 60) - not built here, check CI
- Review of the suggestion list against the code: most items already existed (iOS-derived key metrics and radius, bottom shadow line on keys, balloon preview shape, spring and IosPush motion, IosSwitch, double-space period, emoji suggestions for the last word, password-field handling, pure black Midnight theme, 7-line wildcard baseline profile that already covers all app classes). runBlocking calls in the service and DictionaryManager run on background threads, so they were left alone.
- New theme GLASS (Glass): frosted blue-gray palette, dark and light, KeyboardTheme.GLASS in KeyModels.kt, colors in SemoTheme.kt, name mapping in ThemePicker.kt, strings theme_glass in values and values-ar. It is an opaque palette, not real blur (an IME window cannot blur what is behind it).
- Signing: app/build.gradle.kts reads SEMO_KS_PASS, SEMO_KS_ALIAS, SEMO_KS_KEY_PASS from the environment and falls back to the old values, so CI keeps working until the secrets are set. The keystore file is still inside the repo; moving it out is a manual step.
- Not done yet (needs design decisions or a real build to verify): binary mmap dictionary, splitting KeyboardScreen and KeyboardViewModel, uiState split, Kneser-Ney and 4-gram personal model, TFLite model, contact-name suggestions, emoji sticky headers, large-title collapse in settings.

## 3.25.1 (versionCode 61) - not built here, check CI
- NgramModel.next now blends trigram and bigram probabilities instead of listing trigram words first: weight 0.65 trigram / 0.35 bigram when the trigram context was seen at least twice, 0.35 / 0.65 when seen once, bigram only when absent. Words found in both are summed and sorted by score. Affects NextWordModel.predict and the suggestion strip through NgramModel.next.
- Checked and left as is: personal learning already stores 4-word contexts (prev3 prev2 prev) with a forgetting curve and per-app profiles; the emoji panel is a custom canvas pager with its own section headers, so sticky headers do not apply.
- Still open: binary mmap dictionary, splitting KeyboardScreen and KeyboardViewModel, uiState split, TFLite model (needs a trained model file), contact-name suggestions (needs READ_CONTACTS flow), large-title collapse in settings.

## 3.26.0 (versionCode 62) - not built here, check CI
- Added a small local neural language model for Arabic next-word suggestions: ruq-5m.onnx (21.6MB, input_ids [1,seq] int64 -> logits [1,8192], byte-level BPE). The model file is in app/src/main/assets/ai/. Checked with onnxruntime on desktop: loads and runs in about 6ms.
- NeuralLm.kt (domain/logic): loads model and tokenizer, byte-level BPE encoder written in Kotlin, beam of 5 first tokens with up to 3 greedy continuation tokens, results cached (64 contexts). Runs on the existing suggestion background dispatcher. Loaded at service start next to DictionaryManager.loadAll.
- NextWordModel.predictUncached: for ARABIC only, after the personal learned words and before NgramModel, up to the free slots are filled from NeuralLm. The cache key includes NeuralLm.ready.
- build.gradle.kts: added com.microsoft.onnxruntime:onnxruntime-android:1.19.2. proguard-rules.pro: keep ai.onnxruntime.
- REQUIRED STEP: tokenizer.json from the same Hugging Face repo (Ruqiya/ruqlm) must be placed at app/src/main/assets/ai/tokenizer.json. It was not on disk in the build container, so it is not in this zip. Without it the model stays off and nothing else changes.
- Not tested: tokenizer encode/decode against a real tokenizer.json, on-device latency, and suggestion quality. The model is Arabic only and generative, so quality needs a check on a real phone. No settings toggle yet (auto on when the files exist).

## 3.27.0 (versionCode 63) - not built here, check CI
- New full self-check tool: Settings home > "Full check" (diag_title, last row under About). Runs locally on a background thread, no network, about 1 to 3 seconds, and streams each result into the page. Buttons: copy log, share, run again; filter all / issues only; "clear recorded crashes".
- diag/DiagnosticsRunner.kt: Environment (build, device, memory, storage, bundled libraries), Keyboard service (enabled, selected, service declaration, InputMethodManager registration, activities and provider), Permissions and connectivity, Resources (string en/ar parity and placeholder match, every drawable and mipmap inflates, sound files readable), Assets (presence and size of every dict, corpus, ONNX model and tokenizer.json, tokenizer structure, strings_en.json, ar_fix.txt consistency), Data (settings store, backup export, clipboard DB integrity, cache size, downloaded dictionaries, Vosk models), History (process exit reasons incl. native crashes and ANRs, recorded Java crashes, logcat warnings and errors of this app).
- diag/DiagEngines.kt: dictionaries loaded, auto-correct, suggestions and spelling, next-word, neural LM load and latency, Arabizi, calculator expressions, inline math, clipboard classifier, emoji data and search, sentence rules, translate language list, all letter layouts (every language x shift state x number row), symbol and number pages, layout variants, theme palettes and contrast, suggestion and layout-build latency.
- diag/CrashLog.kt: installed from MainActivity.onCreate and SemoKeyboardService.onCreate; chains the previous uncaught-exception handler and keeps the last crash stack traces in filesDir/last_crash.txt (24k chars max). Included in the report.
- Report format (plain English text, copyable): header, summary counts, ISSUES section (FAIL then WARN, each with details and top stack frames), then FULL LOG grouped by area with timings. Capped at 90k chars.
- Levels: FAIL = something throws or is broken, WARN = suspicious or slow or an expected-output mismatch, INFO = facts, PASS = ok.
- UI: ui/settings/DiagnosticsPage.kt, SettingsPage.DIAGNOSTICS (also deep link "diagnostics"), icon drawable/ic_set_diag.xml, strings diag_* in values and values-ar.
- Nothing is uploaded; the only side effects are loading the dictionaries or the neural model if they were not loaded yet, and a temp backup file in cacheDir that is deleted right after.
- Not yet verified by a Gradle build. Expected-output assertions (calculator, auto-correct samples, suggestions) are WARN, so a wrong assumption in a test shows as a warning, not a failure.

## 3.27.1 (versionCode 64) - not built here, check CI
- Fixed from the first Full check report (3 FAIL, 4 WARN):
  - Bundled libraries FAIL was a false alarm: release builds are minified by R8, so Class.forName("androidx.datastore.core.DataStore") could not find the renamed class. The check now uses class literals.
  - Dictionaries loaded FAIL was a false alarm: the built-in English list is 562 words by design (en_valid.txt is the spell-check list). The minimum is now 500 for built-in only and 1000 once a dictionary is downloaded.
  - Neural LM FAIL, real bug: assets/ai/tokenizer.json is a 151643-token tokenizer (Qwen style), the model has 8192 tokens, so every query failed with "indices element out of data bounds" and no suggestion came out. NeuralLm.load now compares tokenizer size to the model output size and stays off with NeuralLm.loadError set (shown in the report) instead of erroring on every query. STILL REQUIRED: put the real tokenizer.json of Ruqiya/ruqlm (8192 tokens) in app/src/main/assets/ai/.
  - Calculator WARN: "(3" is accepted on purpose (unclosed parenthesis closes itself), so it was removed from the must-fail list.
  - ar_fix.txt: removed 13 pairs whose key is a valid word with another meaning (اكتب، اسمع، اعمل، احزن، اظهر، اغلب، اقدم، ايه، ايش، سلمي، هاد، أمسي، أولي). The remaining known-word keys (hamza and taa marbuta fixes) are deliberate and reported as INFO.
  - Clipboard DB check now opens the database read-only; the second helper made SQLite try to switch WAL to TRUNCATE on close ("database is locked").
  - Logcat check ignores OS/vendor noise (ashmem, HWUI, VibratorInfo, libc property, JankMonitor, settings move, GC suspend).

## 3.27.2 (versionCode 65) - not built here, check CI
- Autocorrect did not work in many fields. Two causes found by reading the code (not verified on a device):
  1. SemoKeyboardService treated IME_FLAG_NO_PERSONALIZED_LEARNING as "no suggestions", which switched off suggestions AND autocorrect in every field that sets it (incognito tabs, many messengers). Now it only sets learningAllowed=false (new field in the ViewModel transient state, used by canLearn): corrections and suggestions keep working, nothing is learned.
  2. The text read before the cursor at Space/Enter/punctuation used an 80 ms timeout and was skipped for 600 ms after any slow read, so on slow apps no word was ever corrected. Those three reads now use WORD_END_READ_MS = 220 ms and are never skipped.

## 3.27.3 (versionCode 66) - not built here, check CI
- Added the correct ai/tokenizer.json of Ruqiya/ruqlm (BPE, 8192 tokens, 7930 merges, 6 special tokens, ByteLevel pre-tokenizer). Checked with Python: vocab matches the 8192 logits of ruq-5m.onnx. The load guard from 3.27.1 now passes.
- NeuralLm.encode removes diacritics and tatweel before tokenizing, as the tokenizer was trained on normalised text.
- Not tested on a device: suggestion quality and latency.

## 3.28.0 (versionCode 67) - not built here, check CI
- New setting "شفافية ألوان الكيبورد" (Keyboard color opacity), Appearance page under keyboard size: slider 35% to 100%, default 100% (same look as before), with a reset row. Stored as glass_opacity (SettingsRepository), carried by KeyboardSettings and KeyboardUiState.glassOpacity, applied in KeyboardScreen through SemoKeyboardColors.withOpacity (panel, keys, pressed key, special keys, chip, divider, key shadow). Text, accent (blue) key, shift highlight and key preview balloon stay opaque so labels remain readable.
- The IME window was already transparent (onCreateInputView). What shows through a see-through panel is whatever the app leaves behind the keyboard: apps that resize their content above the keyboard show only their window background, apps that do not resize show their content.
- Not done: real background blur. Android 12+ has Window.setBackgroundBlurRadius, needs a translucent window and device support for cross-window blur; to be tried as a separate opt-in switch after the opacity slider is checked on the device.

## 3.29.0 (versionCode 68) - not built here, check CI
- Transparency mode, more control: two independent sliders on the Appearance page. "شفافية المفاتيح" (keys, 35-100%, setting glass_opacity) and "شفافية خلفية الكيبورد" (panel background and dividers, 0-100%, new setting panel_opacity). SemoKeyboardColors.withOpacity(keys, panelOpacity).
- One-tap preset "وضع زجاجي": keys 60%, background 15%. One reset row sets both back to 100%.
- Text, blue key, shift highlight and key preview balloon stay opaque.
- Still not done: real blur (Window.setBackgroundBlurRadius needs a translucent IME window; the manifest theme is ignored by InputMethodService, so it needs a device test first).

## 3.29.1 (versionCode 69) - not built here, check CI
- Neural model loading (SemoKeyboardService): new HandlerThread semo-ai (THREAD_PRIORITY_BACKGROUND) with aiHandler. NeuralLm.load is no longer posted on ioHandler at startup. A serviceScope collector on viewModel.uiState.map { language }.distinctUntilChanged() calls requestNeuralLm() the first time the language is ARABIC; one attempt per service lifetime (neuralRequested), so a failed load does not retry on every language switch. The thread is stopped in onDestroy. Effect: ioHandler (field reads, replaceFieldText, dictionaries, auto-correct, emoji search) is no longer blocked by the model copy and session creation, and English-only sessions never pay for the model. Until the model is ready NextWordModel simply skips it (it already checks NeuralLm.ready).
- Diagnostics: DiagEngines still calls NeuralLm.load itself when not ready, so the Full check is unaffected.
- Recomposition (KeyboardViewModel, KeyModels, KeyboardScreen, Panels):
  - New NoticeUi (freshClip, clipNotice, learnedNotice, pasteProgress) and KeyboardViewModel.noticeUi (StateFlow, distinctUntilChanged). These four fields were removed from KeyboardUiState: pasteProgress ticks many times during a paste and each tick used to recompose the whole keyboard. SuggestionSlots (KeyboardScreen) and ClipboardPanel (Panels) collect noticeUi directly.
  - KeyboardViewModel.uiState now combines a private UiLocal projection of the transient state (page, shift, enterKind, fieldKind, alternates, toolbarOpen, removedWord, clipEdit, translate, voice, emojiSearch, navButtons) instead of the whole LocalState, so changes to suggestions, literal, math result, swipe word, learning flags and notices no longer rebuild KeyboardUiState.
  - Left as is on purpose: collectAsState at the KeyboardScreen root (collectAsStateWithLifecycle could stop collecting if the IME lifecycle owner is not STARTED while visible; needs a device test), and the per-field split of the rest of KeyboardUiState (large refactor, no compiler here).
- Not measured: expected gains are fewer recompositions during paste/notice and a smoother first Arabic switch; check Full check latency numbers and a Perfetto trace before and after.

## 3.29.2 (versionCode 70) - not built here, check CI
- Per-field split of KeyboardUiState (KeyModels.kt, KeyboardViewModel.kt). New immutable slices, each a StateFlow with distinctUntilChanged:
  - OverlayUi (translate, voice, emojiSearch, clipEdit) as overlayUi, plus overlayMode (0 none, 1 clip edit, 2 translate, 3 voice, 4 emoji search) for the strip AnimatedContent selector. Voice text and translate results change many times per second while active; they no longer recompose the keyboard root.
  - StripUi (alternates, removedWord, toolbarOpen) as stripUi, plus alternatesOpen (Boolean, only flips when the alternates list becomes empty or non-empty; used by KeyboardScreen for swipeEnabled).
  - PanelDataUi (clipItems, recentEmojis, emojiFavorites, emojiTones, translateTarget, translateRecents) as panelData, built from settings and the clipboard repository only.
- Removed those 13 fields from KeyboardUiState. uiState is now combine(uiLocal, settings) where UiLocal holds page, shift, enterKind, fieldKind, navButtons; clipboardRepository.items is no longer part of it.
- Consumers now collect the slice they need: KeyboardScreen root (overlayMode, alternatesOpen), TopStrip and SuggestionsRow (stripUi), TranslateBar and TranslatePanel (overlayUi, panelData), VoiceBar and EmojiSearchBar (overlayUi), EmojiPanel and ClipboardPanel (panelData), ClipEditBar (overlayUi). The bar and panel signatures did not change.
- View model internal reads of recent emojis, favorites and translate target use panelData.value.
- EmojiPanel still snapshots recents and favorites once when it opens (remember without keys), as before.
- Checked by grep that no remaining reader takes these fields from KeyboardUiState; bracket balance matches the previous files. No compiler available here, so a CI build is the first real check.
- Expected effect: typing, voice dictation, translation, emoji search and clipboard changes recompose only the bars and panels that show them. Not measured; compare with a Perfetto trace or the Full check latency numbers.

## 3.29.3 (versionCode 71) - not built here, check CI
- NeuralLm (domain/logic/NeuralLm.kt):
  - BEAMS 5 to 3. EXTRA_TOKENS stays 3 on purpose: the time cap already bounds the cost and a lower value would drop longer words.
  - New 90 ms budget per query (BUDGET_MS). Beams are expanded in order of likelihood, so the most probable words come first when the budget runs out.
  - New generation counter: when a newer query starts, an older running one returns null at the next beam or step. compute returns Computed(words, full); only full results enter the LRU cache, so a timed-out or aborted query never leaves a poor entry behind. A null session mid-query (unload) also returns null instead of an empty cached list.
  - Batching beams was checked and is not possible: ruq-5m.onnx has input_ids shape [1, seq] and output logits [1, 8192]; a batch of 4 is rejected by ONNX Runtime ("Expected: 1"). It would need a re-export with a dynamic batch axis.
  - tools/quantize_ruq.py: onnxruntime dynamic int8 quantization (usage: python quantize_ruq.py in.onnx out.onnx; needs the onnx package). Not run here. If the quantized file replaces the asset, change MODEL_FILE in NeuralLm (currently ai_ruq-5m_v1.onnx), otherwise existing installs keep the old copy in filesDir. Compare Full check latency and suggestion quality before shipping it.
- SemoKeyboardService: the language collector now also schedules neuralUnload (NeuralLm.unload, neuralRequested reset) 5 minutes after the language leaves Arabic (NEURAL_IDLE_MS) and cancels it when Arabic returns. Runs on the semo-ai thread, so it is serialized with load.
- R8 (app/proguard-rules.pro): the blanket keep of ime.** and MainActivity members is replaced by name-only keeps for SemoKeyboardService, VoicePermissionActivity and MainActivity (AGP also keeps manifest components). If a release build breaks on something in ime, add a narrow keep for that class instead of restoring the wildcard.
- Build (app/build.gradle.kts): abiFilters arm64-v8a and armeabi-v7a (no x86 or x86_64 APK; emulators on x86 need a debug build with the filter removed), noCompress for onnx assets.
- baseline-prof.txt: the app-wide wildcard now covers ime, ui/keyboard, ui/anim, ui/theme, domain and data only (settings, diag, onboarding, update are cold paths). A real profile still needs a Macrobenchmark run on a device.
- Checked, no change needed: KeyboardLayoutProvider.rows is memoized with all relevant keys in KeyboardScreen; key background color is read in the draw phase (animBg.value inside drawBehind); swipe typing uses one board-level pointerInput; per-key pointerInput only handles tap and hold.
- Not done: Compose BOM bump. Newer BOMs (Compose 1.9 and up) are built with newer Kotlin metadata and 1.12 needs compileSdk 37 and AGP 9; with Kotlin 2.0.21 and AGP 8.10.1 this needs a coordinated Kotlin plus BOM upgrade verified by CI.

## 3.29.4 (versionCode 72) - not built here, check CI
- Root build.gradle.kts: org.jetbrains.kotlin.android and org.jetbrains.kotlin.plugin.compose 2.0.21 to 2.2.21 (both must match).
- app/build.gradle.kts: Compose BOM 2025.08.00 (Compose 1.9.0). Chosen over newer BOMs because Compose 1.12 needs compileSdk 37 and AGP 9; compileSdk is 36 and AGP 8.10.1 here. The BOM maps material3 to its 1.3.x line as far as known; verify the resolved version in the dependency report.
- kotlinOptions block moved to kotlin { compilerOptions { jvmTarget, freeCompilerArgs } } with import of JvmTarget; same three -Xno-*-assertions flags.
- Grep found no context receivers, kapt or ksp in the project. Nothing compiled here, so this is the riskiest change of the 3.29.x series: it is isolated to the two build files and can be reverted alone (Kotlin 2.0.21, BOM 2025.05.01, restore the kotlinOptions block, versionCode back to 71).
- Still open and impossible here: real baseline profile (needs a device run), int8 model (needs the onnx package, no network here), batched beams (needs a model re-export).

## 3.29.5 (versionCode 73) - not built here, check CI
- NeuralLm: batchable is detected from the model input shape (batch dim <= 0 means dynamic). When true, compute uses expandBatched: all live beams have equal length at every step, so they go through one session.run with shape [beams, len] via logitsBatch. The sequential path is unchanged and still used for the current model (batch fixed to 1). The model copy in filesDir is now refreshed when the asset length differs from the stored file (assets.openFd works because onnx assets are stored uncompressed), so replacing ruq-5m.onnx reaches existing installs without renaming MODEL_FILE.
- app/build.gradle.kts: abiFilters are skipped when the Gradle property includeX86 is set (emulator jobs need x86_64 native libs).
- .github/workflows/optimize-model.yml + tools/optimize_ruq.py (workflow_dispatch; inputs open_pr, min_top1, min_top5):
  - Builds ruq-5m-batch.onnx (batch axis made dynamic, Reshape constants that start with 1 changed to 0, value_info cleared), ruq-5m-int8.onnx (dynamic int8 on MatMul and Gemm, with quant_pre_process when available) and ruq-5m-int8-batch.onnx (only if the batch edit validates).
  - Evaluation: contexts from assets/corpus/ar.txt prefixes tokenized with the tokenizers package (up to 4 per sentence); metrics are top-1 agreement and top-5 overlap against the float model, single run latency, and 3-beam batch latency against three single runs. Batch variants must also produce correct rows (max abs diff below 1e-3, or top-1 agreement at the gate for int8).
  - Best variant order: int8-batch, int8, batch (first that passes). Artifacts: the onnx files, report.json, summary.md. With open_pr the best variant replaces assets/ai/ruq-5m.onnx in a PR on branch auto/model-<variant>.
  - Locally verified only: the evaluation, latency and batch-check helpers against the current model, and the error reporting path. The onnx dependent steps (batch edit, quantization) could not run here (no onnx package, no network). If the Reshape rewrite is not enough for this graph, the table shows the ONNX Runtime error and the batch variants are skipped.
- .github/workflows/baseline-profile.yml + tools/baseline (workflow_dispatch; input open_pr):
  - prepare.py patches settings.gradle.kts, build.gradle.kts and app/build.gradle.kts inside the runner workspace only (androidx.baselineprofile 1.4.1, com.android.test, profileinstaller 1.4.1) and copies the test module (tools/baseline/module to baselineprofile/) and a CI-only input activity (tools/baseline/app-src to app/src/nonMinifiedRelease/). Normal builds never see these files.
  - The test enables and selects SemoKeyboardService through the ime shell command, opens BenchInputActivity, then taps a grid of key positions, swipes, long presses and bottom-row taps over five rounds, so the profile covers key presses, suggestions, shift, swipe typing and some panels. Positions are screen fractions, so panels behind specific keys can be missed.
  - Runs :app:generateReleaseBaselineProfile on a Gradle managed Pixel 6 API 34 AOSP x86_64 emulator with KVM enabled and -PincludeX86. merge_profile.py merges the generated rules with the existing app/src/main/baseline-prof.txt (duplicates removed) and the result is uploaded as an artifact; with open_pr the build files are restored and only baseline-prof.txt goes into the PR.
  - Dry run done here: prepare.py (twice, idempotent) and merge_profile.py on a scratch copy. Not run: the Gradle build and the emulator session; the first CI run may need adjustments (plugin or device image availability, tap positions).
- Both PR steps use GITHUB_TOKEN, so the Build workflow does not start on them automatically.

## 3.29.5 (versionCode 73) - not built here, check CI
- .github/workflows/optimize-model.yml (manual): installs onnx, onnxruntime, tokenizers; runs tools/optimize_ruq.py on app/src/main/assets/ai/ruq-5m.onnx with tokenizer.json and corpus/ar.txt. Variants: batch (batch axis renamed to dynamic and constant Reshape shapes with a leading 1 set to 0), int8 (dynamic quantization of MatMul and Gemm only, after quant_pre_process), int8-batch. Each is compared with the float model on prefixes of the corpus sentences (top-1 agreement and top-5 overlap, gates default 0.90 and 0.85, inputs min_top1 and min_top5). A batch variant must also run a batch of 12 equal-length sequences and match single runs (max abs diff below 1e-3, or top-1 agreement above the gate for int8). Best passing variant order: int8-batch, int8, batch. Outputs: model-variants artifact (onnx files, report.json, summary.md) and a table in the run summary. With open_pr it copies the best variant over ruq-5m.onnx and opens a PR on auto/model-<variant>. If the batch edit fails the report says why (the graph probably has other fixed batch shapes) and the int8 variant is still produced.
- NeuralLm: load() re-copies the model to filesDir when the asset length differs from the copied file (assets.openFd, works because onnx is noCompress), so a replaced asset reaches existing installs. When the model input batch dimension is dynamic (shape[0] <= 0) compute() uses expandBatched: all live beams have equal length at every step, so one ONNX call per step instead of one per beam. Same budget, abort and caching rules as the sequential path. With the current fixed-batch model nothing changes.
- app/build.gradle.kts: abiFilters are skipped when -PincludeX86 is passed.
- .github/workflows/baseline-profile.yml (manual): enables KVM, runs tools/baseline/prepare.py (copies tools/baseline/module to baselineprofile/, copies app-src/nonMinifiedRelease with BenchInputActivity into app/src, adds include(":baselineprofile"), the com.android.test and androidx.baselineprofile 1.4.1 plugins and the baselineProfile dependency; all inside the CI checkout, the repository build files are untouched), then gradle :app:generateReleaseBaselineProfile on a Gradle managed Pixel 6 API 34 AOSP x86_64 emulator. The test enables and selects the keyboard through ime enable and ime set, opens BenchInputActivity, taps a 5 by 10 grid of positions in the lower screen five times, plus swipes, long presses, suggestion taps and a tap near the bottom-left key. tools/baseline/merge_profile.py merges generated rules with the existing baseline-prof.txt (duplicates removed) and the workflow uploads it as an artifact. With open_pr it restores the build files, writes app/src/main/baseline-prof.txt and opens a PR on auto/baseline-profile.
- Not run anywhere yet. Likely first failures: the managed device download or boot on the runner, key positions missing the real keys (coordinates are a guess for the current layout), the emulator not showing the soft keyboard, plugin or dependency versions. The run summary and the baseline-profile-reports artifact show which.
- Checked here: workflow YAML parses, Python scripts compile, prepare.py applies twice without duplicating edits on a scratch copy, merge_profile.py output verified, optimize_ruq.py report path and helper functions run against the real model (onnx and tokenizers are not installed here, so the batch edit, quantization and corpus tokenization have not run).

## 3.30.1 (versionCode 75) - not built here, check CI
- SemoKeyboardService: startup loaders (syncAppIcon, AutoCorrect.attach, EmojiSearch.attach, SentenceRules.attach, DictionaryManager.loadAll, VoskModelManager.cleanLeftovers, supportedEmojiCache prewarm) moved from ioHandler to a new semo-load HandlerThread at background priority. ioHandler serves per-keystroke field reads and replaceFieldText, which previously queued behind dictionary loading right after the service started. onDestroy now clears ioHandler callbacks and quits the load thread.
- KeyboardViewModel: optimisticBlocked was volatile but updated with non-atomic read-modify-write from the main thread and Dispatchers.Default; updates now go through optimisticAdd and optimisticRemove under a lock, so a block and a failed-block rollback can no longer drop each other.
- KeyboardScreen toolbar: disabled toolbar item list is remembered per enabled list instead of allocating ToolbarItem.values() and filtering on every recomposition.
- TranslatePanel: recent languages filtered against a hash set remembered per input instead of a list scan on every recomposition.
- Static review only, no Gradle build or device run available here.

## 3.30.2 (versionCode 76) - not built here, check CI
- data/LearnedStore.kt (new): learned data (learned_words, learned_bigrams, ignored_corrections, blocked_words, learned_fixes, learn_candidates, rank_choices, rank_profiles) moved from the shared DataStore file to a SQLite key/value table (semo_learned.db, WAL, one row per key). An edit rewrites only the rows that changed instead of re-serializing the whole preferences file. In-memory snapshot in a StateFlow, edits serialized by a mutex, process-wide singleton via LearnedStore.get. Locked-storage handling matches credentialPrefsFlow (empty values until unlock, then load).
- One-time migration on first load: copies the eight keys from semoDataStore into the table, writes a __migrated marker, then removes them from the DataStore only after the table write succeeded.
- LearnedWordsRepository now uses LearnedStore (store.edit with LearnedEditor, store.prefs with LearnedPrefs); clipboard and shortcuts still use the DataStore. Values are still one encoded string per key, not one row per word.
- BackupManager: export reads the eight keys from LearnedStore, import writes them there; the JSON format is unchanged so old backups still import.
- learnBatch and applyRank bodies moved into learnInto and rankInto; new learnAndRank does both in a single edit and flushLearning uses it (one write per flush instead of two).
- SemoKeyboardService poll: interval starts at 2500ms and grows by 1500ms per quiet cycle up to 6000ms; it resets to 2500ms when the clipboard timestamp, captured item or screenshot id changes, when the user types, on clipboard or screenshot change events, and on window shown.
- Static review only, no Gradle build or device run available here.

## Baseline profile workflow fix (tooling only, no app change) - not run here, check CI
- tools/baseline/module/build.gradle.kts: testOptions.managedDevices.devices no longer exists in AGP 9.5 (CI error: Unresolved reference 'devices' and the dependent device, apiLevel, systemImageSource lines). Replaced with testOptions.managedDevices.allDevices, same create<ManagedVirtualDevice> block.
- The legacy android {} extension for the test module only produces a deprecation warning under android.newDsl=false; left as is.

## 3.30.3 (versionCode 77) - not built here, check CI
- Landscape and wide screens: letter rows are capped to a centered width (AutoFit.contentMaxWidth: 74 percent of the screen, max 640dp, or 760dp from 900dp wide) so keys keep tablet-like proportions; metrics are computed from that width. The bottom utility row stays full width so the globe and hide buttons keep aligning with the system navigation buttons. Landscape height budget raised from 0.52 to 0.56 of the screen height.
- swipeTyping hit testing now offsets by the centered content origin and uses the capped width.
- Globe and hide buttons are plain icons (no circle, no border, no shadow), 26dp, with press scale and alpha. HideButtonMode.RING now draws nothing so only the system arrow shows.
- Button position is automatic: AutoFit.edgeButtonCenter (40dp + half the display corner radius, 56dp with button navigation, +4dp on wide screens, clamped 48 to 72dp) gives the icon center distance from the screen edge; KeyButton sizes the plain button box from LocalEdgeCenter and LocalSidePadding. Auto mode no longer adds the old inward offset (it double counted the inset). Manual positions are unchanged.
- Panel entrance: slide 460ms with IosPush, fade in over the first 40 percent, and a small per-row stagger driven by showSlide.
- The mic stays only as the toolbar item; the bottom right slot is the hide button.
- Static review only, no Gradle build or device run available here.

## 3.30.4 (versionCode 78) - not built here, check CI
- Correction to 3.30.3: the hide-keyboard button is removed from the bottom row and the speech-to-text mic (KeyAction.Mic, opens the voice panel) takes its place at the bottom right, plain icon, mirrored with the globe. Long press on the mic hides the keyboard. HideButtonMode no longer affects the layout.
- Landscape clipping: key labels are capped to 0.66 of the key height (LocalKeyHeight) so Arabic descenders are no longer cut. In landscape the row spacing is halved, the strip is 40dp, the util row 38dp, the height budget is 0.62 of the screen and the minimum key height is 28dp, which gives taller keys.
- Static review only, no Gradle build or device run available here.

## 3.30.5 (versionCode 79) - not built here, check CI
- Panel entrance: now a critically damped spring (stiffness 360) started after the first frame, translation only (no alpha, no per-row stagger), so no offscreen layer is needed during the slide.
- VoskModels.MIN_RAM_BYTES lowered from 5 GB to 3 GB so phones sold as 4 GB (which report about 3.5 to 3.9 GB) can download the 1.4 GB accurate Arabic model; the model itself is unchanged and not replaced. The existing memory failure path still reports a load failure on devices that cannot hold it.
- Static review only, no Gradle build or device run available here.

## 3.30.6 (versionCode 80) - not built here, check CI
- Accurate Arabic model switched from ar-0.22-linto-1.1.0 (1.3 GB) to ar-mgb2-0.4 (about 333 MB, Apache 2.0). Per the Vosk model list it scores 16.40 WER on the MGB-2 dev set against 28.50 for the linto model on the same set (52.87 on Common Voice for linto), and it is below the 700 MB heavy threshold, so it is not RAM gated and fits 4 GB phones. Note the two numbers come from the Vosk list, not from a test on this app.
- VoskModels.MIN_RAM_BYTES restored to 5 GB; it now only gates the other 1 GB plus accurate models (fr, es, de, ru, fa, pt, it).
- Existing installs that downloaded ar-mgb2-0.4 under the old flag now show as the accurate tier. Installs of the linto model are no longer recognised by id and can be deleted from the downloads page.
- Static review only, no Gradle build or device run available here.

## 3.30.7 (versionCode 81) - not built here, check CI
- Panel entrance stutter: the slide state was reset inside a LaunchedEffect, so the panel was drawn fully visible for a frame, then jumped to hidden, then slid in (made worse by the extra frame wait added in 3.30.5). showSlide is now created with remember(showTick, animScale) starting at 0, so the first frame after a show is already hidden. The spring is replaced by a 420 ms IosPush tween, which has a fixed end instead of a long tail.
- Static review only, no Gradle build or device run available here.

## 3.30.8 (versionCode 82) - not built here, check CI
- Smart punctuation row in the typing options was hardcoded English. It now uses string resources smart_punct_title and smart_punct_hint (values and values-ar).
- The auto capitalize and double space rows gained subtitles (auto_cap_hint, double_space_hint) in both languages.
- Scanned ui/settings for other hardcoded Latin titles or subtitles: none found.
- Static review only, no Gradle build or device run available here.

## 3.30.9 (versionCode 83) - not built here, check CI
- AutoCorrect English table grew from about 110 to 259 entries (englishMore merged into english): common misspellings, run-together phrases (aswell, infact, atleast, thankyou), more contractions without apostrophe (youd, theyd), transposed letters (hte, nad, ahve, wiht, woudl).
- New inflection rule (AutoCorrect.inflected): a word ending in ing, ed, es, s or d whose stem, or stem plus e, is a known typo is fixed with the same ending (recieved to received, recieving to receiving, adresses to addresses). Contraction and multi-word entries are never inflected. When the English word list is loaded the result must be in it, otherwise no change.
- AutoCorrectTest gained tests for the new entries, inflection and the contraction guard (not run here).
- Arabic side left as is: ar_fix.txt already has about 2100 entries and prefix and elongation handling.
- Static review only, no Gradle build or device run available here.

## 3.31.1 (versionCode 85) - not built here, check CI
- Panel corners: the top clip of the keyboard panel (rounded 22dp, IOS27 only) was removed; the panel now clips with SemoShapes.panel (square) for every theme, so nothing shows the host app behind the corners.
- Tokens: ui/theme/SemoShapes.kt (panel, card 14dp, small 10dp, pill, circle) and SemoSpacing (edge, gap, fab 48dp, fabLift 12dp). KeyboardScreen and Panels use them in place of RoundedCornerShape literals (14, 10, 50) with unchanged values; other one-off radii (6, 9, 12, 16, 18) are still literals.
- Clipboard floating clear button (ClipClearFab in Panels.kt): circle at bottom center, raised by bottomInset + fabLift, visible only when the field has text and the field allows suggestions (not password). Tap clears the field (replaceFieldText empty), long press cuts the text into clipboard history then clears. An undo pill appears for 6 seconds. ViewModel: fieldHasText, clearedField, refreshFieldHasText (called on opening the clipboard page), onClearFieldText, onCutFieldText, onUndoClearField.
- Sensitive clips: domain/logic/SensitiveClip.kt (OTP with keyword, card-like numbers); ClipboardRepository.add schedules removal after 60 seconds unless the item is pinned. SensitiveClipTest added.
- Accessibility: content descriptions for the clipboard header icons and the new button (strings clip_field_clear, clip_field_undo, clip_cd_keyboard, clip_cd_pinned in values and values-ar).
- Not done in this pass: splitting KeyboardScreen, KeyboardViewModel and SemoKeyboardService into smaller files, Baseline Profile timing work, incognito switch, swipe-to-delete and date grouping in the clipboard grid, a theme-switch shortcut. CI already runs lintDebug and testDebugUnitTest.
- Static review only, no Gradle build or device run available here.

- Build fix 3.31.1: added missing import kotlinx.coroutines.launch in data/UserData.kt (sensitive clip sweeper).

- Audit fixes (learning, suggestions, performance, diagnostics):
- Suggestions: learned words are looked up through a sorted prefix index (SuggestionEngine.LearnedIndex) instead of scanning the top 400, so rarely used learned words can complete. Learned pairs now score 40 + 70 * strength (50 + 90 * strength for two-word context) through the new StrongPairs map, instead of a flat 110 / 140.
- Learning: LearnedWordsRepository decodes the word list once per stored string (WordsDecodeCache) and shares it between words, trustedWords, trustedKeys, protectedKeys and wordScores; manual field parsing replaces split. trustedKeys and protectedKeys keep the strongest entry per key instead of the oldest. Caps lowered to 60000 words, 120000 pairs, 20000 fixes. Prune computes each effective value once. Known two-letter Arabic words now reach the personal ranking.
- Key path: learnWord and learnPair run on the suggestion thread (learnAsync) under learnLock; every access to the pending lists is guarded by the same lock. The word-end text read in handleKey still waits up to WORD_END_READ_MS on the main thread.
- Neural model: NextWordModel uses NeuralLm.cached and requests missing contexts on a separate thread (semo-neural); NeuralLm.version invalidates the prediction cache and onResult refreshes the strip. The model is unloaded on TRIM_MEMORY_BACKGROUND or RUNNING_CRITICAL and reloaded when the window is shown in Arabic.
- Dictionaries: BigDictionary builds the swipe skeleton index lazily. MainActivity.autoDownloadDictionaries now downloads English as well as Arabic (English only when enabled), each with its own retry timestamp. DictionaryManager retries the sentence download once.
- UI: the three per-key drawBehind layers are merged into one.
- Diagnostics: Memory reports process PSS and native heap; new Learned data probe (entries and size per list, warns above the caps); resource probes warn when reflection finds nothing; proguard keeps R$string, R$drawable, R$mipmap and R$raw fields so those probes work in release builds.
- Tests: SuggestionIndexTest and ForgettingCurveTest added (ForgettingCurve is now internal). Logic files and tests were compiled and run on a plain JVM (9 tests pass). The Android-dependent changes were not built here.
- Not changed: launcher icon default (hidden) and the READ_MEDIA_IMAGES screenshot permission, both product decisions; no English frequency list is bundled because none was available offline, so English quality depends on the automatic download.

## Performance pass 1: first open and word-end stalls (v3.31.2, versionCode 86)
- Device under test: Samsung A16 4G, 4 GB RAM. Reported: slow first open, jank when switching panels, late key feedback, lag in fast typing. Direction chosen by the owner: smoother animation while keeping the current look (not a strict iPhone clone).
- Word-end reads (ViewModel Character, Space, Enter): bridge.textBeforeCursorWithin(40, WORD_END_READ_MS, true). WORD_END_READ_MS is now 120ms (was 220ms) and the read is skipped while a previous read is still stuck (readHandler is a single thread, so queued reads used to block the main thread for the full timeout on every Space). Trade-off: autocorrect and learning at word end are skipped only while the host app is already slow to answer.
- First open: KeyboardUiState gained ready (false by default, true only when built from real settings). KeyboardScreen renders a 1dp spacer until ready, with a 450ms fallback, so the first composition no longer uses default settings and then recomposes with the real ones.
- Baseline profile: tools/baseline and the manual Baseline profile workflow already exist. Run it with open_pr = true and merge the generated app/src/main/baseline-prof.txt, then compare first-open time before and after.
- Not done yet (planned next, needs a device measurement first): one pointer handler for the whole key grid instead of one pointerInput per key, one shared key preview balloon instead of one per key (shadow plus Path.combine plus Text layout on every press), cheaper row entrance animation when switching pages (one graphicsLayer instead of one per row, springs instead of tweens), automatic low-end mode that turns off blur and glass, frame-time readout in the diagnostics page.
- Static review only, no Gradle build or device run available here.

## UI interaction fixes, links, learning, clipboard, theme tweaks (v3.33.0, versionCode 89)
- Space bar (ui/keyboard/KeyboardScreen.kt, spaceGestures): moving the finger a few dp before the hold delay ended used to abandon the gesture (no tap, no cursor movement), so the press felt like it slipped away. Now a still press and release is a space, a hold starts the trackpad, and a move past max(1.6 x touchSlop, 12dp) starts the trackpad at once. Movement made before the trackpad started is counted, so the cursor does not lag behind the finger. onTrackpad(false) is only called when it was started.
- Links (domain/logic/LinkGuard.kt, new): isLinkLike recognises scheme links, www/ftp hosts, domains, paths, e-mail, @handles, #tags and snake_case; protect/restore swap link tokens for opaque placeholders. Used in KeyboardViewModel: applyAutoCorrect returns null inside a link, autoFixSentence protects links and no longer treats a dot inside a token as a sentence boundary (lastBoundary needs whitespace after the mark), finishQuestion is skipped when the sentence ends with a link, smart punctuation (-- and ...) is skipped inside links, suggestions are hidden while the current token is a link, learning skips link tokens. Root causes found: the sentence segment started after the dot inside github.com and was capitalised; SentenceRules.spacing added a space after ? and , between letters (broke query strings); ARABIC_QUESTION_REGEX changed ? after Arabic letters.
- Autocorrect on . and : (correctOnPunctuation) now runs in strict mode: explicit typo table and learned fixes only, no edit distance fixes and no completion, so domain names typed before a dot are not rewritten.
- Learning and prediction: when the word end read timed out (WORD_END_READ_MS 120ms or skipped while the host is slow) Space, Enter and punctuation skipped learning entirely. KeyboardViewModel now keeps the last good text read (noteRead from computeSuggestions) plus the keys typed since (noteTyped, noteDeleted, dropTail) and learnFromFallback() learns the word and the word pair from it. Fallback is learning only, never a text replacement, expires after FALLBACK_MAX_AGE_MS (6s) and is dropped on start input, trackpad, suggestion pick, Enter.
- Clipboard (SemoKeyboardService, UserData ClipboardRepository, ClipTextStore): a failed save used to stay silent until three failures of the same clip, and a forced capture only tried once. Saving now retries (300, 900, 2000ms) and then shows the notice immediately. Forced capture waits up to 4s for a slow system clipboard; if the system clip is text but cannot be read the TOO_LARGE notice is shown (Android limits one clip to about 1MB through Binder, larger text cannot arrive). Memory: sanitize does CRLF and separator cleanup in one pass, trimClip avoids copies, ClipTextStore.save streams gzip through a digest instead of building a byte array, OutOfMemoryError in prepare is caught.
- Theme tweaks: ThemeTweaks(depth, keyTone, hue, tint) in KeyModels, stored as theme_depth, theme_key_tone, theme_hue, theme_tint, applied by semoColors(style, dark, theme, tweaks) through applyTweaks in ui/theme/SemoTheme.kt on top of every theme (iOS 27 Original included). depth -100..100 (positive is deeper black, 100 is pure black panel), keyTone -100..100, hue 0..359 or -1 for the theme accent, tint 0..100. Settings > Appearance now has a pinned live keyboard preview (ThemeLivePreview, real key metrics and colours, updates while dragging) and sliders (ThemeTweaksBlock) with a reset action; changes are written after 120ms so the real keyboard follows without reopening. SubPage got an optional pinned slot.
- New strings in values and values-ar: tweaks_title, tweak_depth, tweak_key_tone, tweak_hue, tweak_hue_theme, tweak_tint, tweak_reset, tweak_hint, preview_*.
- Checked on a plain JVM: link detection rules. Not built with Gradle and not run on a device, check CI first.
