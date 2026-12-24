package com.anjaz.app.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anjaz.app.ui.theme.Anjaz
import com.anjaz.app.ui.theme.ltr

private data class Release(val version: String, val title: String, val lines: List<String>)

private val releases = listOf(
    Release("0.15.0", "أوضح وأثبت", listOf(
        "مدير المربع الرئيسي يدير مربعاته الفرعية: المهام والمخيمات والأفراد والنداءات",
        "تفاصيل المهمة بمراحل واضحة، وسبب مكتوب عند الرفض أو الإعادة، وختم «تم الإنجاز» عند الاعتماد",
        "الضغط على مهمة أو إشعار أو رقم في الرئيسية يفتحه مباشرة",
        "عدّاد للمهام الجديدة والرسائل غير المقروءة، وفواصل أيام داخل المحادثة",
        "تغيير كلمة المرور من «المزيد»، وترتيب «المزيد» في مجموعات",
        "نداء الاستغاثة: موقع جديد وزر «افتح الموقع»",
        "الهاتف المشترك: لا تختلط بيانات المستخدمين ولا إشعاراتهم",
        "مزامنة لا تتوقف بعد الانقطاع، وبلا رسائل رفض خاطئة",
    )),
    Release("0.14.0", "المربعات الفرعية", listOf("مربع رئيسي يضم مربعات فرعية (مثل سنابل)", "الأوزان والتوزيع على المربعات الرئيسية فقط ثم الفرعية ثم المخيمات", "تحويل منطقة بمربعاتها إلى مربع رئيسي أو دمجها تحت مربع موجود")),
    Release("0.13.0", "المهام تصل لأصحابها والتوزيع بالأوزان", listOf("إصلاح عدم ظهور المهمة لدى المستلم", "جهة التكليف «من:» على كل مهمة", "اسم المرسل واضح في المحادثات والإشعارات", "دليل المحادثة بكل المربعات والمخيمات", "الوزن النسبي لكل مربع", "توزيع أي كمية واردة على المربعات والمخيمات حسب الأسر")),
    Release("0.12.0", "ترتيب المناطق وحسابات أسهل", listOf("الدليل مرتب: منطقة ← مربعات ← مخيمات", "نقل المربع أو المخيم إلى منطقة أو مربع آخر", "تحويل منطقة أُنشئت بالخطأ إلى مربع", "اسم دخول بلا بريد، وكلمة مرور بأي طول", "رسائل رفض واضحة داخل النماذج")),
    Release("0.11.0", "إحصائيات المنطقة وواجهة أوضح", listOf("شاشة إحصائيات: المخيمات والأسر في كل مربع وللمنطقة", "عدد الأسر لكل مخيم", "المهام في أربعة أقسام: عادية، عاجلة، بانتظار الاعتماد، منتهية", "قوائم منسدلة للمربعات", "حذف صور المهام والرسائل المرسلة", "إصلاح تداخل النصوص مع تكبير الخط")),
    Release("0.10.0", "تكليف أدق وسلة مهملات", listOf("تحديد المكلّف: كل المربعات أو المخيمات أو جهة معينة أو أشخاص", "اختيار تاريخ التنفيذ من تقويم", "حذف المهام مع تراجع فوري وسلة مهملات 30 يوماً", "اسم مسؤول المربع وتعديل وحذف المربعات والمخيمات", "تنظيف شهري تلقائي للمحذوفات والملفات المؤقتة")),
    Release("0.9.0", "صوت تفاعلي ومركز التنزيلات", listOf("تسجيل وتشغيل صوت بنمط واتساب", "مكالمة صوتية بأيقونة هاتف", "مركز التنزيلات والمزامنة", "خريطة أحيى وبطاقة مخيمات واحدة")),
    Release("0.8.3", "الخريطة في الرئيسية وتحميل أخف", listOf("بطاقة الخريطة الحيّة وبطاقتا الساحات والمخيمات", "حجم التحميل نحو 6 ميغابايت")),
    Release("0.8.2", "شاشة دخول متجاوبة", listOf("إصلاح تداخل النصوص مع الخط الكبير والشاشات الصغيرة")),
    Release("0.8.1", "تحميل أخف", listOf("حجم التحميل أقل بنحو النصف", "التحديث يختار ملف معالج جهازك تلقائياً")),
    Release("0.8.0", "خريطة حيّة ومكالمات", listOf("خريطة تنبض: أشخاص ونقاط ومساكن وبلاغات وإنجازات", "تسجيل الوصول بالموقع", "مكالمات صوتية WebRTC", "مهام متكررة وتقرير أسبوعي PDF", "صور قبل/بعد للمهمة", "قفل بالبصمة وبحث شامل")),
    Release("0.7.0", "إدارة الحسابات", listOf("تعديل اسم الحساب ودوره ونطاقه", "حذف حساب نهائياً مع إبقاء سجله", "التعطيل والتفعيل كما هو")),
    Release("0.6.0", "جاهزية الإطلاق", listOf("تنظيف يومي تلقائي للملفات المؤقتة", "سجل التغييرات داخل التطبيق", "حالات فارغة موحّدة بأيقونة وشرح في كل القوائم")),
    Release("0.5.0", "الصوت والفيديو", listOf("إملاء صوتي بـ Whisper على الجهاز", "فيديو بضغط ذكي", "تسجيل صوتي بنمط واتساب", "أسماء مستخدمين ببريد كامل", "الطابور لا يتوقف بفشل رسالة")),
    Release("0.4.0", "الوسائط والمجموعات", listOf("صور وصوت وملفات في المحادثات", "مجموعات للقادة", "لوحات الأدوار والتصعيد")),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangelogSheet(onDismiss: () -> Unit) {
    val c = Anjaz.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("ما الجديد", color = c.ink, style = MaterialTheme.typography.titleLarge)
            releases.forEach { r ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${ltr("v" + r.version)}  ·  ${r.title}", color = c.emeraldDeep, style = MaterialTheme.typography.titleSmall)
                    r.lines.forEach { Text("• $it", color = c.ink, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}
