package com.anjaz.app.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.ExperimentalFoundationApi
import com.anjaz.app.BrandConfig
import com.anjaz.app.BuildConfig
import androidx.compose.foundation.clickable
import com.anjaz.app.domain.Profile
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import com.anjaz.app.ui.components.ScreenTitle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.anjaz.app.ui.icons.AnjazIcons
import kotlinx.coroutines.launch
import com.anjaz.app.ui.theme.Anjaz
import com.anjaz.app.ui.theme.ltr

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MoreScreen(profile: Profile, onSignOut: () -> Unit, onOpenSelfTest: () -> Unit, onOpenAccounts: () -> Unit, onOpenDirectory: () -> Unit, onOpenReports: () -> Unit, onOpenDashboard: () -> Unit, onOpenAudit: () -> Unit, onOpenMap: () -> Unit = {}, onOpenTemplates: () -> Unit = {}, onOpenDownloads: () -> Unit = {}, onOpenTrash: () -> Unit = {}, onOpenStats: () -> Unit = {}, onOpenDistribute: () -> Unit = {}, unsynced: Int = 0, onAskSignOut: () -> Unit = {}, onChangePassword: suspend (String, String) -> com.anjaz.app.domain.Outcome<Unit> = { _, _ -> com.anjaz.app.domain.Outcome.Failure("") }) {
    val c = Anjaz.colors
    val haptic = LocalHapticFeedback.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val entrance = com.anjaz.app.ui.components.rememberEntrance()
    var showLog by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var leaving by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var password by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val regional = profile.roleEnum.rank >= com.anjaz.app.domain.Role.REGION_ADMIN.rank
    Column(
        Modifier.fillMaxSize().background(c.surface).statusBarsPadding().verticalScroll(rememberScrollState()).padding(18.dp).navigationBarsPadding().padding(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        with(entrance) {
            ScreenTitle("المزيد")
            Row(
                Modifier.enter(0).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(c.navy, c.navyHigh))).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                com.anjaz.app.ui.components.Avatar(profile.displayName, 52.dp, onNavy = true)
                Column(Modifier.weight(1f)) {
                    Text(profile.displayName, color = c.onNavy, style = MaterialTheme.typography.titleLarge)
                    Text(profile.roleEnum.label, color = c.onNavy.copy(.82f), style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "خروج", color = c.onNavy, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(CircleShape).background(c.onNavy.copy(.14f)).clickable { onAskSignOut(); leaving = true }.heightIn(min = 48.dp).padding(horizontal = 18.dp, vertical = 13.dp),
                )
            }
            MenuGroup("الميدان", Modifier.enter(1)) {
                MenuRow("إحصائيات المنطقة", AnjazIcons.Users, "المخيمات والأسر والأوزان النسبية لكل مربع", onClick = onOpenStats)
                MenuRow("توزيع كمية واردة", AnjazIcons.Camp, "قسمة عادلة على المربعات والمخيمات حسب عدد الأسر", onClick = onOpenDistribute)
                MenuRow("المربعات والمخيمات", AnjazIcons.Map, onClick = onOpenDirectory)
                MenuRow("الخريطة الحية", AnjazIcons.Loc, "الحضور والنقاط والمساكن والتنبيهات", onClick = onOpenMap)
            }
            MenuGroup(if (profile.canAssign) "الإدارة" else "المتابعة", Modifier.enter(2)) {
                MenuRow(if (profile.canAssign) "لوحة المتابعة والتصعيد" else "لوحة مهامي", AnjazIcons.Shield, tint = c.title, onClick = onOpenDashboard)
                if (profile.canAssign) MenuRow("الحسابات", AnjazIcons.User, "إضافة الأشخاص وصلاحياتهم", tint = c.title, onClick = onOpenAccounts)
                if (profile.canAssign) MenuRow("المهام المتكررة", AnjazIcons.Retry, "يومية أو أسبوعية تُنشأ تلقائياً", tint = c.title, onClick = onOpenTemplates)
                MenuRow("التقارير والنسخ الاحتياطي", AnjazIcons.Report, tint = c.title, onClick = onOpenReports)
                if (regional) MenuRow("سجل العمليات", AnjazIcons.Log, tint = c.title, onClick = onOpenAudit)
                MenuRow("سلة المهملات", AnjazIcons.Trash, "استرجع ما حُذف خلال 30 يوماً", tint = c.title, onClick = onOpenTrash)
            }
            MenuGroup("حسابك وهذا الهاتف", Modifier.enter(3)) {
                MenuRow("تغيير كلمة المرور", AnjazIcons.Shield, tint = c.title, onClick = { password = true })
                LockEntry()
                UpdateEntry()
                MenuRow("التنزيلات والمكوّنات", AnjazIcons.Down, "المكتبات الصوتية ونموذج الإملاء", tint = c.title, onClick = onOpenDownloads)
                MenuRow("ما الجديد", AnjazIcons.Bell, tint = c.title, onClick = { showLog = true })
                MenuRow("أبلغ عن مشكلة", AnjazIcons.Send, "يجهّز تقريراً عن آخر عطل لتشاركه مع المطوّر", tint = c.title, onClick = {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, com.anjaz.app.core.CrashLog.report(ctx))
                    runCatching { ctx.startActivity(android.content.Intent.createChooser(send, "مشاركة تقرير المشكلة")) }
                })
            }
        }
        if (showLog) com.anjaz.app.ui.about.ChangelogSheet { showLog = false }
        if (leaving) SignOutDialog(unsynced, { leaving = false }) { leaving = false; onSignOut() }
        if (password) PasswordDialog({ password = false }, onChangePassword)
        com.anjaz.app.ui.about.AboutCard(Modifier.padding(top = 18.dp))
        Text(
            "${BrandConfig.NAME} " + ltr("v${BuildConfig.VERSION_NAME} · b${BuildConfig.BUILD_NUMBER}"),
            color = c.mute, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp).combinedClickable(
                onClick = {}, onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onOpenSelfTest() },
            ),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@androidx.compose.runtime.Composable
private fun UpdateEntry(vm: com.anjaz.app.update.UpdateViewModel = androidx.hilt.navigation.compose.hiltViewModel()) {
    val c = Anjaz.colors
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var status by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    MenuRow("التحديثات", AnjazIcons.Cloud, if (busy) "جارٍ الفحص…" else status ?: "فحص النسخة الجديدة", tint = c.title, onClick = {
        if (!busy) {
            busy = true
            scope.launch {
                status = when (val r = vm.manager.check(force = true)) {
                    is com.anjaz.app.update.UpdateChecker.Result.Available -> { vm.manager.showSheet(true); "نسخة ${ltr(r.release.version)} متاحة" }
                    is com.anjaz.app.update.UpdateChecker.Result.UpToDate -> "أنت على أحدث إصدار"
                    else -> "تعذّر الفحص، تحقق من الاتصال"
                }
                busy = false
            }
        }
    })
}

@androidx.compose.runtime.Composable
private fun LockEntry() {
    val c = Anjaz.colors
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var on by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.anjaz.app.security.AppLock.enabled(ctx)) }
    var hint by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val toggle = { want: Boolean ->
        if (want && !com.anjaz.app.security.AppLock.available(ctx)) hint = "فعّل بصمة أو رمز قفل للجهاز من إعدادات الهاتف أولاً"
        else { hint = null; com.anjaz.app.security.AppLock.setEnabled(ctx, want); on = want }
    }
    MenuRow("قفل التطبيق", AnjazIcons.Lock, hint ?: "بصمة أو رمز الجهاز عند فتح التطبيق", tint = c.title, onClick = { toggle(!on) }) {
        androidx.compose.material3.Switch(checked = on, onCheckedChange = toggle)
    }
}
