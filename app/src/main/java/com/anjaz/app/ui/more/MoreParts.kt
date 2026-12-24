package com.anjaz.app.ui.more

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.anjaz.app.domain.Outcome
import com.anjaz.app.ui.components.AnjazIcon
import com.anjaz.app.ui.theme.Anjaz
import kotlinx.coroutines.launch

/** مجموعة إعدادات بعنوان واحد وبطاقة واحدة، بدل قائمة طويلة متساوية الأهمية. */
@Composable
internal fun MenuGroup(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = Anjaz.colors
    val shape = RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = c.mute, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() })
        Column(Modifier.fillMaxWidth().clip(shape).background(c.card).border(BorderStroke(1.dp, c.line), shape).padding(vertical = 4.dp)) { content() }
    }
}

@Composable
internal fun MenuRow(title: String, icon: ImageVector, hint: String? = null, tint: Color = Anjaz.colors.emeraldDeep, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    val c = Anjaz.colors
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(tint.copy(alpha = .12f)), contentAlignment = Alignment.Center) { AnjazIcon(icon, tint, 21.dp) }
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, style = MaterialTheme.typography.titleMedium)
            hint?.let { Text(it, color = c.mute, style = MaterialTheme.typography.bodySmall) }
        }
        trailing?.invoke()
    }
}

@Composable
internal fun SignOutDialog(unsynced: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val c = Anjaz.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسجيل الخروج؟") },
        text = {
            Text(
                if (unsynced > 0) "لديك $unsynced عملية لم تصل إلى الخادم بعد. ستُرسل حين تعود بالحساب نفسه، لكنها تُحذف إن دخل شخص آخر على هذا الهاتف. الأفضل أن تتصل بالإنترنت أولاً."
                else "ستتوقف الإشعارات على هذا الهاتف حتى تدخل من جديد.",
                color = if (unsynced > 0) c.redDeep else c.ink,
            )
        },
        confirmButton = { TextButton(onConfirm, Modifier.heightIn(min = 48.dp)) { Text("خروج", color = c.redDeep) } },
        dismissButton = { TextButton(onDismiss, Modifier.heightIn(min = 48.dp)) { Text("بقاء") } },
    )
}

@Composable
internal fun PasswordDialog(onDismiss: () -> Unit, change: suspend (String, String) -> Outcome<Unit>) {
    val c = Anjaz.colors
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (done) "تغيّرت كلمة المرور" else "تغيير كلمة المرور") },
        text = {
            if (done) Text("استخدم كلمة المرور الجديدة في المرة القادمة.")
            else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Secret("كلمة المرور الحالية", old) { old = it; error = null }
                Secret("كلمة المرور الجديدة", new) { new = it; error = null }
                Secret("أعد كتابة الجديدة", again) { again = it; error = null }
                error?.let { Text(it, color = c.redDeep, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (done) { onDismiss(); return@TextButton }
                    error = when {
                        old.isEmpty() || new.isEmpty() -> "املأ كل الخانات"
                        new != again -> "الكلمتان الجديدتان غير متطابقتين"
                        new == old -> "اختر كلمة مرور مختلفة عن الحالية"
                        else -> null
                    }
                    if (error == null) scope.launch {
                        busy = true
                        when (val r = change(old, new)) { is Outcome.Ok -> done = true; is Outcome.Failure -> error = r.reason }
                        busy = false
                    }
                },
                enabled = !busy, modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(if (done) "تم" else if (busy) "جارٍ التغيير…" else "تغيير") }
        },
        dismissButton = if (done) null else ({ TextButton(onDismiss, Modifier.heightIn(min = 48.dp), enabled = !busy) { Text("إلغاء") } }),
    )
}

@Composable
private fun Secret(label: String, value: String, onChange: (String) -> Unit) = OutlinedTextField(
    value, { onChange(it.take(128)) }, singleLine = true, label = { Text(label) }, visualTransformation = PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
)
