@file:OptIn(ExperimentalMaterial3Api::class)

package com.anjaz.app.ui.tasks

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anjaz.app.core.DayMath
import com.anjaz.app.data.db.TaskEntity
import com.anjaz.app.data.db.TaskEventEntity
import com.anjaz.app.domain.Priority
import com.anjaz.app.domain.TaskStatus
import com.anjaz.app.ui.components.AnjazCard
import com.anjaz.app.ui.components.AnjazIcon
import com.anjaz.app.ui.components.PrimaryButton
import com.anjaz.app.ui.components.Tag
import com.anjaz.app.ui.components.Tone
import com.anjaz.app.ui.components.rememberReduceMotion
import com.anjaz.app.ui.components.statusTone
import com.anjaz.app.ui.icons.AnjazIcons
import com.anjaz.app.ui.motion.MotionSpecs
import com.anjaz.app.ui.theme.Anjaz
import com.anjaz.app.ui.theme.ltr

/** تفاصيل المهمة فوق أي شاشة: من الرئيسية أو البحث أو إشعار أو قائمة المهام. */
@Composable
fun TaskDetailHost(vm: TasksViewModel, photos: @Composable (String) -> Unit = { TaskPhotosSection(it) }) {
    val task by vm.selected.collectAsStateWithLifecycle()
    val names by vm.names.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val t = task ?: return
    DisposableEffect(t.id) { vm.watch(t.id); onDispose { vm.watch(null) } }
    TaskDetailSheet(
        t, System.currentTimeMillis(), history, names, vm.canDelete, vm.leads(t), photos,
        onMove = { to, note -> vm.move(t, to, note) },
        onDuplicate = { vm.closeTask(); vm.duplicate(t) },
        onDelete = { vm.closeTask(); vm.delete(t) },
        onDismiss = vm::closeTask,
    )
}

@Composable
private fun TaskDetailSheet(
    task: TaskEntity, now: Long, history: List<TaskEventEntity>, names: Map<String, String>, canDelete: Boolean, lead: Boolean, photos: @Composable (String) -> Unit,
    onMove: (TaskStatus, String?) -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf<TaskStatus?>(null) }
    val c = Anjaz.colors
    val status = TaskStatus.parse(task.status)
    val overdue = TaskStatus.isOverdue(status, task.deadline, now)
    // المنفّذ يتقدّم بالمهمة فقط؛ الاعتماد والرفض والإلغاء للإدارة
    val primary = when (status) {
        TaskStatus.NEW, TaskStatus.SEEN -> TaskStatus.IN_PROGRESS
        TaskStatus.IN_PROGRESS -> TaskStatus.AWAITING_REVIEW
        TaskStatus.AWAITING_REVIEW -> if (lead) TaskStatus.APPROVED else null
        else -> null
    }
    val quiet = if (!lead) emptyList() else TaskStatus.entries.filter { it != primary && status.canMoveTo(it) && it != TaskStatus.SEEN }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.surface) {
        Column(Modifier.navigationBarsPadding()) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(task.title, color = c.ink, style = MaterialTheme.typography.titleLarge)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Tag(status.label, statusTone(status))
                    if (Priority.parse(task.priority).urgent) Tag("عاجلة", Tone.Danger)
                    if (overdue) Tag("متأخرة", Tone.Danger)
                }
                StepTrack(status)
                AnjazCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        senderLabel(task, names)?.let { Fact("المرسِل", it.removePrefix("من: ")) }
                        targetLabel(task, names)?.let { Fact("المكلَّف", it.removePrefix("إلى: ").removePrefix("إلى ")) }
                        DayMath.dueLabel(task.deadline, now)?.let { Fact("الموعد", it, overdue) }
                    }
                }
                if (task.description.isNotBlank()) Text(task.description, color = c.ink, style = MaterialTheme.typography.bodyLarge)
                photos(task.id)
                if (history.isNotEmpty()) History(history, names, now)
                if (lead) AnjazCard(Modifier.fillMaxWidth()) {
                    Column {
                        quiet.forEach { to ->
                            val bad = to == TaskStatus.CANCELLED || to == TaskStatus.REJECTED
                            Action(quietLabel(to), if (bad) AnjazIcons.Close else AnjazIcons.Retry, bad) { asking = to }
                        }
                        Action("نسخ لمهمة جديدة", AnjazIcons.Tasks, false, onDuplicate)
                        if (canDelete) Action("حذف المهمة", AnjazIcons.Trash, true) { confirm = true }
                    }
                }
            }
            if (primary != null) PrimaryButton(primaryLabel(primary), { onMove(primary, null) }, Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 16.dp))
        }
    }
    asking?.let { to -> NoteDialog(to, { asking = null }) { note -> asking = null; onMove(to, note) } }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("حذف المهمة؟") },
        text = { Text("تنتقل إلى سلة المهملات وتبقى 30 يوماً يمكنك استرجاعها خلالها.") },
        confirmButton = { TextButton({ confirm = false; onDelete() }) { Text("حذف", color = c.redDeep) } },
        dismissButton = { TextButton({ confirm = false }) { Text("إلغاء") } },
    )
}

/** قرار سلبي مع سببه: يصل المنفّذَ في سجل المهمة فيعرف ما المطلوب. */
@Composable
private fun NoteDialog(to: TaskStatus, onDismiss: () -> Unit, onConfirm: (String?) -> Unit) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(quietLabel(to)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (to == TaskStatus.IN_PROGRESS) "اكتب ما الذي يحتاج استكمالاً ليراه المنفّذ." else "لا يمكن التراجع بعد التأكيد. السبب يظهر في سجل المهمة.")
                OutlinedTextField(note, { note = it.take(300) }, placeholder = { Text("السبب (اختياري)") }, shape = RoundedCornerShape(16.dp), maxLines = 4, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton({ onConfirm(com.anjaz.app.schema.SchemaValidator.sanitize(note).ifBlank { null }) }) { Text("تأكيد", color = if (to == TaskStatus.IN_PROGRESS) Anjaz.colors.title else Anjaz.colors.redDeep) } },
        dismissButton = { TextButton(onDismiss) { Text("رجوع") } },
    )
}

/** أين وصلت المهمة: أربع مراحل يمتلئ منها ما اكتمل. */
@Composable
private fun StepTrack(status: TaskStatus) {
    val c = Anjaz.colors
    val steps = listOf("جديدة", "متابعة", "اعتماد", "منجزة")
    val at = when (status) {
        TaskStatus.NEW, TaskStatus.SEEN -> 1
        TaskStatus.IN_PROGRESS -> 2
        TaskStatus.AWAITING_REVIEW -> 3
        else -> 4
    }
    val stopped = status == TaskStatus.REJECTED || status == TaskStatus.CANCELLED
    val reduce = rememberReduceMotion()
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "المرحلة $at من 4: ${status.label}" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        steps.forEachIndexed { i, label ->
            val fill by animateFloatAsState(if (i < at) 1f else 0f, if (reduce) snap() else MotionSpecs.enter(), label = "step")
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(c.line)) {
                    Box(
                        Modifier.matchParentSize().graphicsLayer { scaleX = fill; transformOrigin = TransformOrigin(1f, .5f) }
                            .clip(CircleShape).background(if (stopped) c.red else c.emerald),
                    )
                }
                com.anjaz.app.ui.components.FitText(if (stopped && i == 3) status.label else label, if (i == at - 1) c.ink else c.mute, MaterialTheme.typography.labelSmall, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String, danger: Boolean = false) {
    val c = Anjaz.colors
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, color = c.mute, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = if (danger) c.redDeep else c.ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun History(list: List<TaskEventEntity>, names: Map<String, String>, now: Long) {
    val c = Anjaz.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("سجل المهمة", color = c.ink, style = MaterialTheme.typography.titleMedium)
        list.takeLast(10).asReversed().forEach { e ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 8.dp).size(8.dp).clip(CircleShape).background(if (e.toStatus in setOf("REJECTED", "CANCELLED")) c.red else c.emerald))
                Column(Modifier.weight(1f)) {
                    Text(TaskStatus.parse(e.toStatus).label, color = c.ink, style = MaterialTheme.typography.bodyMedium)
                    Text(listOfNotNull(names[e.actorId], DayMath.dayTitle(e.at, now) + " " + ltr(DayMath.time(e.at))).joinToString(" · "), color = c.mute, style = MaterialTheme.typography.bodySmall)
                    e.note?.takeIf { it.isNotBlank() }?.let { Text(it, color = c.ink, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}

@Composable
private fun Action(label: String, icon: ImageVector, danger: Boolean, onClick: () -> Unit) {
    val c = Anjaz.colors
    val tint = if (danger) c.redDeep else c.ink
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        AnjazIcon(icon, tint, 20.dp)
        Text(label, color = tint, style = MaterialTheme.typography.labelLarge)
    }
}

private fun primaryLabel(to: TaskStatus) = when (to) {
    TaskStatus.IN_PROGRESS -> "بدء المتابعة"
    TaskStatus.AWAITING_REVIEW -> "إرسال للاعتماد"
    TaskStatus.APPROVED -> "اعتماد الإنجاز"
    else -> to.label
}

private fun quietLabel(to: TaskStatus) = when (to) {
    TaskStatus.IN_PROGRESS -> "إعادة للمتابعة"
    TaskStatus.REJECTED -> "رفض الإنجاز"
    TaskStatus.CANCELLED -> "إلغاء المهمة"
    else -> to.label
}
