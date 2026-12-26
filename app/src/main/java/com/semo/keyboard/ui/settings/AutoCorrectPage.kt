package com.semo.keyboard.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.semo.keyboard.R
import com.semo.keyboard.data.SettingsRepository
import com.semo.keyboard.domain.model.AutoCorrectLevel
import com.semo.keyboard.domain.model.LearnSpeed
import com.semo.keyboard.domain.model.SemoSettings
import com.semo.keyboard.domain.model.ThemeMode
import com.semo.keyboard.ui.L
import com.semo.keyboard.ui.theme.semoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun AutoCorrectPage(
    repo: SettingsRepository,
    settings: SemoSettings,
    onBack: () -> Unit,
    onOpenDictionary: () -> Unit
) {
    val scope = rememberCoroutineScope()
    SubPage(L("التصحيح التلقائي والتعلّم"), onBack) {
        Section(L("التصحيح التلقائي")) {
            SwitchRow(
                L("التصحيح التلقائي"), R.drawable.ic_set_spell, IconTeal, settings.autoCorrect,
                subtitle = L("يستبدل الأخطاء الشائعة والواضحة عند الانتهاء من الكلمة")
            ) { scope.launch { repo.setAutoCorrect(it) } }
            Divider()
            Block(L("القوة"), R.drawable.ic_set_spell, IconTeal) {
                Segmented(
                    options = listOf(
                        AutoCorrectLevel.LIGHT to L("خفيف"),
                        AutoCorrectLevel.BALANCED to L("متوازن"),
                        AutoCorrectLevel.STRONG to L("قوي")
                    ),
                    selected = settings.autoCorrectLevel,
                    onSelect = { scope.launch { repo.setAutoCorrectLevel(it) } }
                )
            }
            Hint(
                when (settings.autoCorrectLevel) {
                    AutoCorrectLevel.LIGHT -> L("الاختصارات الثابتة وما علّمته للكيبورد فقط. بدون تخمين إملائي")
                    AutoCorrectLevel.BALANCED -> L("الاختصارات وما علّمته وأخطاء الحرف الواحد الواضحة في الكلمات الشائعة")
                    AutoCorrectLevel.STRONG -> L("يصحّح أيضًا الكلمات الأقل شيوعًا والأخطاء الأكبر قليلًا. استخدمه بحذر")
                }
            )
            Divider()
            SwitchRow(
                L("تصحيح الكلمات العربية"), R.drawable.ic_set_text, IconBlue, settings.autoCorrectArabic
            ) { scope.launch { repo.setAutoCorrectArabic(it) } }
            Divider()
            SwitchRow(
                L("تصحيح الكلمات بالحروف اللاتينية"), R.drawable.ic_set_text, IconBlue, settings.autoCorrectLatin
            ) { scope.launch { repo.setAutoCorrectLatin(it) } }
            Divider()
            var minDraft by remember(settings.autoCorrectMinLength) { mutableStateOf(settings.autoCorrectMinLength.toFloat()) }
            SliderRow(
                title = L("أقل طول للكلمة لتخمين الإملاء"),
                valueLabel = "${minDraft.roundToInt()}",
                value = minDraft,
                range = 2f..6f,
                steps = 3,
                onChange = { minDraft = it },
                onFinish = { scope.launch { repo.setAutoCorrectMinLength(minDraft.roundToInt()) } }
            )
            Divider()
            SwitchRow(
                L("التصحيح عند كتابة علامات الترقيم"), R.drawable.ic_set_text, IconPurple, settings.correctOnPunctuation,
                subtitle = L("يطبّق التصحيح أيضًا عند كتابة نقطة أو فاصلة أو علامة مشابهة")
            ) { scope.launch { repo.setCorrectOnPunctuation(it) } }
        }
        Section(L("الحماية")) {
            SwitchRow(
                L("عدم استبدال الكلمات المحفوظة"), R.drawable.ic_set_lock, IconGreen, settings.protectLearnedWords,
                subtitle = L("الكلمات التي كتبتها وأبقيتها لا يغيّرها التصحيح ولا الإكمال التلقائي")
            ) { scope.launch { repo.setProtectLearned(it) } }
            Divider()
            SwitchRow(
                L("عدم تغيير الأسماء"), R.drawable.ic_set_lock, IconGreen, settings.protectNames,
                subtitle = L("الكلمات التي تبدأ بحرف كبير في منتصف الجملة تبقى كما كتبتها")
            ) { scope.launch { repo.setProtectNames(it) } }
            Hint(L("نصيحة: اضغط حذف بعد التصحيح مباشرة لاسترجاع كلمتك ولن تُصحَّح مرة أخرى"))
        }
        Section(L("التعلّم")) {
            SwitchRow(
                L("تعلّم كلمات جديدة"), R.drawable.ic_set_dictionary, IconOrange, settings.learnWordsEnabled,
                subtitle = L("يتذكر الكلمات التي تكتبها فتُقترح ولا تُصحَّح أبدًا")
            ) { scope.launch { repo.setLearnWords(it) } }
            Divider()
            Block(L("سرعة التعلّم"), R.drawable.ic_set_dictionary, IconOrange) {
                Segmented(
                    options = listOf(
                        LearnSpeed.CAREFUL to L("حذر"),
                        LearnSpeed.NORMAL to L("عادي"),
                        LearnSpeed.FAST to L("سريع")
                    ),
                    selected = settings.learnSpeed,
                    onSelect = { scope.launch { repo.setLearnSpeed(it) } }
                )
            }
            Hint(
                when (settings.learnSpeed) {
                    LearnSpeed.CAREFUL -> L("تُحفظ الكلمة الجديدة بعد ما تكتبها مرتين")
                    LearnSpeed.NORMAL -> L("الكلمات الجديدة الواضحة تُحفظ فورًا، والأخطاء المحتملة بعد مرتين")
                    LearnSpeed.FAST -> L("كل كلمة جديدة تُحفظ فورًا")
                }
            )
            Divider()
            SwitchRow(
                L("تعلّم أزواج الكلمات"), R.drawable.ic_set_text, IconBlue, settings.learnNextWords,
                subtitle = L("يحسّن اقتراحات الكلمة التالية من كتابتك")
            ) { scope.launch { repo.setLearnNextWords(it) } }
            Divider()
            ActionRow(L("إدارة الكلمات المحفوظة"), onClick = onOpenDictionary)
        }
    }
}
