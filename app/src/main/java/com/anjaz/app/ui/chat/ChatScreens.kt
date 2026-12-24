@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.anjaz.app.ui.chat

import com.anjaz.app.ui.components.EmptyState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anjaz.app.core.DayMath
import com.anjaz.app.data.csv
import com.anjaz.app.data.db.MessageEntity
import com.anjaz.app.data.db.MessageState
import com.anjaz.app.ui.components.AnjazCard
import com.anjaz.app.ui.components.AnjazIcon
import com.anjaz.app.ui.components.PrimaryButton
import com.anjaz.app.ui.components.QuietButton
import com.anjaz.app.ui.components.ScreenTitle
import com.anjaz.app.ui.icons.AnjazIcons
import com.anjaz.app.ui.theme.Anjaz
import com.anjaz.app.ui.theme.ltr
import kotlinx.coroutines.launch

@Composable
fun ChatListScreen(onOpenRoom: (String) -> Unit, vm: ChatListViewModel = hiltViewModel()) {
    val c = Anjaz.colors
    val rooms by vm.rooms.collectAsStateWithLifecycle()
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    var picker by remember { mutableStateOf(false) }
    var groupMode by remember { mutableStateOf(false) }
    val canGroup by vm.canCreateGroup.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val entrance = com.anjaz.app.ui.components.rememberEntrance()
    Column(Modifier.fillMaxSize().background(c.surface).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle("المحادثات")
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(c.card).clickable { picker = true }.semantics { contentDescription = "محادثة جديدة" },
                contentAlignment = Alignment.Center,
            ) { AnjazIcon(AnjazIcons.Plus, c.ink) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp, 4.dp, 18.dp, 120.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (rooms == null) item { com.anjaz.app.ui.components.SkeletonList(5, 72.dp) }
            if (rooms?.isEmpty() == true) item { EmptyState(AnjazIcons.Chat, "لا توجد محادثات بعد", "ابدأ محادثة مع أحد زملائك من زر +") }
            itemsIndexed(rooms.orEmpty(), key = { _, r -> r.id }) { i, r ->
                AnjazCard(with(entrance) { Modifier.animateItem().enter(i) }.fillMaxWidth(), onClick = { onOpenRoom(r.id) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        com.anjaz.app.ui.components.Avatar(r.title, icon = if (r.group) AnjazIcons.Users else null)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(r.title, color = c.ink, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (r.at > 0) Text(DayMath.stamp(r.at, System.currentTimeMillis()), color = if (r.unread) c.emeraldDeep else c.mute, style = MaterialTheme.typography.bodySmall)
                            }
                            if (r.subtitle.isNotEmpty()) Text(r.subtitle, color = c.emeraldDeep, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    r.last.ifEmpty { "لا رسائل" }, color = if (r.unread) c.ink else c.mute, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (r.unread) androidx.compose.ui.text.font.FontWeight.SemiBold else null),
                                )
                                if (r.unread) Box(Modifier.size(10.dp).clip(CircleShape).background(c.emerald).semantics { contentDescription = "رسائل جديدة" })
                            }
                        }
                    }
                }
            }
        }
    }
    if (picker && groupMode) GroupSheet(contacts, { groupMode = false; picker = false }) { name, ids -> vm.createGroup(name, ids) }
    else if (picker) ModalBottomSheet(onDismissRequest = { picker = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.surface) {
        val groups by vm.directoryGroups.collectAsStateWithLifecycle()
        val ctx = androidx.compose.ui.platform.LocalContext.current
        var query by remember { mutableStateOf("") }
        val q = query.trim()
        LazyColumn(Modifier.padding(horizontal = 20.dp).navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item { ScreenTitle("محادثة جديدة", Modifier.padding(bottom = 8.dp)) }
            item {
                androidx.compose.material3.OutlinedTextField(
                    query, { query = it.take(40) }, singleLine = true, placeholder = { Text("ابحث باسم شخص أو مخيم أو مربع") },
                    leadingIcon = { AnjazIcon(AnjazIcons.Search, c.mute, 20.dp) }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                )
            }
            if (canGroup) item { QuietButton("مجموعة جديدة", Modifier.fillMaxWidth().padding(vertical = 6.dp)) { groupMode = true } }
            if (groups.isEmpty()) item { Text("لا توجد جهات اتصال بعد", color = c.mute, style = MaterialTheme.typography.bodyMedium) }
            groups.forEach { g ->
                val rows = if (q.isEmpty()) g.rows else g.rows.filter { it.title.contains(q, true) || it.subtitle.contains(q, true) || g.title.contains(q, true) }
                if (rows.isNotEmpty()) {
                    item(key = "g_" + g.title) { Text(g.title, color = c.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)) }
                    items(rows, key = { g.title + it.key }) { r ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp)).background(c.card).clickable(enabled = r.user != null || r.phone != null) {
                                val u = r.user
                                if (u != null) scope.launch { vm.open(u)?.let { id -> picker = false; onOpenRoom(id) } }
                                else r.phone?.let { runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:$it"))) } }
                            }.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AnjazIcon(if (r.user != null) AnjazIcons.Chat else AnjazIcons.Camp, if (r.user != null) c.title else c.mute, 20.dp)
                            Column(Modifier.weight(1f)) {
                                Text(r.title, color = if (r.user != null) c.ink else c.mute, style = MaterialTheme.typography.titleMedium)
                                if (r.subtitle.isNotEmpty()) Text(r.subtitle, color = c.mute, style = MaterialTheme.typography.bodySmall)
                            }
                            if (r.user == null && r.phone != null) AnjazIcon(AnjazIcons.Phone, c.emeraldDeep, 20.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatRoomScreen(onBack: () -> Unit, onCall: (List<String>) -> Unit = {}, vm: ChatRoomViewModel = hiltViewModel()) {
    val c = Anjaz.colors
    val ui by vm.ui.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    var attach by remember { mutableStateOf(false) }
    val rs = remember { RecorderState() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val stt: com.anjaz.app.stt.SttViewModel = androidx.hilt.navigation.compose.hiltViewModel()
    val sttBusy by stt.busy.collectAsStateWithLifecycle()
    val sttError by stt.error.collectAsStateWithLifecycle()
    val pcm = remember { com.anjaz.app.stt.PcmRecorder() }
    var dictating by remember { mutableStateOf(false) }
    val micPerm = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    val listState = rememberLazyListState()
    val msgs = ui?.messages.orEmpty()
    var landed by remember { mutableStateOf(false) }
    LaunchedEffect(msgs.lastOrNull()?.id) {
        val last = msgs.lastOrNull() ?: return@LaunchedEffect
        val near = (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= msgs.lastIndex - 3
        // من يقرأ رسائل قديمة لا يُسحب إلى الأسفل مع كل رسالة واردة
        if (!landed) listState.scrollToItem(msgs.lastIndex) else if (near || last.senderId == ui?.me) listState.animateScrollToItem(msgs.lastIndex)
        landed = true
        com.anjaz.app.data.ChatSeen.mark(ctx, vm.roomId, last.createdAt)
        vm.markRead()
    }
    Column(Modifier.fillMaxSize().background(c.surface).statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack).semantics { contentDescription = "رجوع" }, contentAlignment = Alignment.Center) {
                AnjazIcon(AnjazIcons.Back, c.ink)
            }
            Text(ui?.title.orEmpty(), color = c.ink, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            val others = ui?.members.orEmpty()
            if (others.isNotEmpty() && others.size <= 3) Box(Modifier.size(48.dp).clip(CircleShape).clickable { onCall(others) }.semantics { contentDescription = "مكالمة صوتية" }, contentAlignment = Alignment.Center) {
                AnjazIcon(AnjazIcons.Phone, c.emeraldDeep)
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(14.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (ui != null && msgs.isEmpty()) item { EmptyState(AnjazIcons.Chat, "ابدأ المحادثة", "رسائلك تصل حتى لو كان الاتصال ضعيفاً الآن") }
            itemsIndexed(msgs, key = { _, m -> m.id }) { i, m ->
                if (i == 0 || DayMath.startOfDay(msgs[i - 1].createdAt) != DayMath.startOfDay(m.createdAt)) DayDivider(DayMath.dayTitle(m.createdAt, System.currentTimeMillis()))
                Bubble(m, mine = m.senderId == ui?.me, vm, stt, sttBusy, sender = if (ui?.group == true) (ui?.names?.get(m.senderId) ?: m.senderName.ifBlank { null }) else null)
            }
        }
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (rs.recording) RecordingBar(rs, Modifier.weight(1f)) else Box(Modifier.size(44.dp).clip(CircleShape).clickable { attach = true }.semantics { contentDescription = "إرفاق" }, contentAlignment = Alignment.Center) { AnjazIcon(AnjazIcons.Clip, c.mute) }
            if (!rs.recording) OutlinedTextField(
                value = text, onValueChange = { if (it.length <= 4000) text = it }, placeholder = { Text(if (dictating) "جارٍ الاستماع… اضغط لإنهاء الإملاء" else "اكتب رسالة أو أملِ بصوتك") },
                trailingIcon = {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (dictating) c.red else c.navy.copy(alpha = if (c.dark) .5f else .09f)).clickable(enabled = sttBusy == null) {
                        if (dictating) { dictating = false; stt.transcribePcm(pcm.stop()) { text = (text + " " + it).trim().take(4000) } }
                        else if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) micPerm.launch(android.Manifest.permission.RECORD_AUDIO)
                        else dictating = pcm.start()
                    }.semantics { contentDescription = if (dictating) "إيقاف الإملاء" else "إملاء صوتي: تحويل كلامك إلى نص" }, contentAlignment = Alignment.Center) {
                        if (sttBusy != null) androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), color = c.emerald, strokeWidth = 2.dp)
                        else AnjazIcon(AnjazIcons.Dictate, if (dictating) c.onNavy else (if (c.dark) c.ink else c.navy), 24.dp)
                    }
                },
                maxLines = 4, shape = RoundedCornerShape(22.dp), modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.emerald, unfocusedBorderColor = c.line, focusedContainerColor = c.card, unfocusedContainerColor = c.card, cursorColor = c.emerald),
            )
            if (text.isBlank() || rs.recording) HoldToRecord(rs, onVoice = vm::sendVoice) else Box(
                Modifier.size(52.dp).clip(CircleShape).background(c.emerald)
                    .clickable { vm.send(text); text = "" }.semantics { contentDescription = "إرسال" },
                contentAlignment = Alignment.Center,
            ) { AnjazIcon(AnjazIcons.Send, c.onEmerald) }
        }
    }
    val processing by vm.processing.collectAsStateWithLifecycle()
    if (processing) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .35f)), contentAlignment = Alignment.Center) {
        Column(Modifier.clip(RoundedCornerShape(20.dp)).background(c.card).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            androidx.compose.material3.CircularProgressIndicator(color = c.emerald)
            Text("جارٍ ضغط الفيديو…", color = c.ink, style = MaterialTheme.typography.bodyMedium)
        }
    }
    com.anjaz.app.ui.components.Notice(sttError, true, stt::clearError, Modifier.padding(12.dp).statusBarsPadding())
    ModelSheet(stt)
    if (attach) AttachSheet({ attach = false }, vm::sendImage, vm::sendVideo, vm::sendFile, vm::sendLocation)
}

@Composable
private fun DayDivider(label: String) {
    val c = Anjaz.colors
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(label, color = c.mute, style = MaterialTheme.typography.labelMedium, modifier = Modifier.clip(CircleShape).background(c.card).padding(horizontal = 14.dp, vertical = 4.dp))
    }
}

@Composable
private fun Bubble(m: MessageEntity, mine: Boolean, vm: ChatRoomViewModel, stt: com.anjaz.app.stt.SttViewModel, sttBusy: String?, sender: String?) {
    val c = Anjaz.colors
    val shape = RoundedCornerShape(18.dp, 18.dp, if (mine) 4.dp else 18.dp, if (mine) 18.dp else 4.dp)
    var menu by remember { mutableStateOf(false) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val unsent = mine && m.state != MessageState.SENT
    var confirmUnsend by remember { mutableStateOf(false) }
    if (confirmUnsend) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmUnsend = false },
        title = { Text("حذف الرسالة لدى الجميع؟") },
        text = { Text("ستظهر مكانها «حُذفت هذه الرسالة».") },
        confirmButton = { androidx.compose.material3.TextButton({ confirmUnsend = false; vm.unsend(m.id) }) { Text("حذف", color = c.redDeep) } },
        dismissButton = { androidx.compose.material3.TextButton({ confirmUnsend = false }) { Text("إلغاء") } },
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (unsent) {
                androidx.compose.material3.DropdownMenuItem(text = { Text("إعادة الإرسال") }, onClick = { menu = false; vm.resend(m.id) })
                androidx.compose.material3.DropdownMenuItem(text = { Text("حذف", color = c.redDeep) }, onClick = { menu = false; vm.deleteUnsent(m.id) })
            }
            if (mine && !unsent && m.type != "deleted") androidx.compose.material3.DropdownMenuItem(text = { Text("حذف لدى الجميع", color = c.redDeep) }, onClick = { menu = false; confirmUnsend = true })
            if (m.type == "text") androidx.compose.material3.DropdownMenuItem(text = { Text("نسخ") }, onClick = { menu = false; clipboard.setText(androidx.compose.ui.text.AnnotatedString(m.text)) })
        }
        Column(
            Modifier.widthIn(max = 300.dp).clip(shape).background(if (mine) c.navy else c.card)
                .combinedClickable(onClick = {}, onLongClick = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); menu = true })
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val tint = if (mine) c.onNavy else c.ink
            if (!mine && sender != null) Text(sender, color = c.emeraldDeep, style = MaterialTheme.typography.labelMedium)
            if (m.type == "deleted") Text("حُذفت هذه الرسالة", color = tint.copy(alpha = .7f), style = MaterialTheme.typography.bodyMedium.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
            else if (m.type == "text") Text(m.text, color = tint, style = MaterialTheme.typography.bodyLarge)
            else MediaContent(m, tint, onDownload = { vm.download(m.id) }, onTranscribe = { stt.transcribeFile(m.id, m.localPath) { vm.setTranscript(m.id, it) } }, transcribing = sttBusy == m.id)
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(DayMath.time(m.createdAt), color = if (mine) c.onNavy.copy(.7f) else c.mute, style = MaterialTheme.typography.labelSmall)
                if (mine) Receipt(m)
            }
        }
    }
}

@Composable
private fun Receipt(m: MessageEntity) {
    val c = Anjaz.colors
    val readByOthers = m.readBy.csv().any { it != m.senderId }
    val tint = if (readByOthers) c.emerald else c.onNavy.copy(.7f)
    when {
        m.state == MessageState.FAILED -> Canvas(Modifier.size(14.dp).semantics { contentDescription = "فشل الإرسال، اضغط مطولاً" }) {
            drawCircle(c.red); drawLine(Color.White, Offset(size.width / 2, size.height * .25f), Offset(size.width / 2, size.height * .6f), 2.dp.toPx())
            drawCircle(Color.White, 1.2.dp.toPx(), Offset(size.width / 2, size.height * .78f))
        }
        m.state == MessageState.LOCAL -> Canvas(Modifier.size(10.dp).semantics { contentDescription = "قيد الإرسال" }) { drawCircle(tint, style = Stroke(1.5.dp.toPx())) }
        readByOthers -> Box(Modifier.semantics { contentDescription = "تمت القراءة" }) {
            AnjazIcon(AnjazIcons.Check, tint, 14.dp)
            Box(Modifier.padding(start = 5.dp)) { AnjazIcon(AnjazIcons.Check, tint, 14.dp) }
        }
        else -> AnjazIcon(AnjazIcons.Check, tint, 14.dp, "أُرسلت")
    }
}

@Composable
private fun GroupSheet(contacts: List<com.anjaz.app.data.db.UserEntity>, onDismiss: () -> Unit, onCreate: suspend (String, Set<String>) -> String?) {
    val c = Anjaz.colors
    var name by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.surface) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ScreenTitle("مجموعة جديدة", Modifier.padding(bottom = 4.dp))
            OutlinedTextField(
                value = name, onValueChange = { if (it.length <= 80) name = it }, placeholder = { Text("اسم المجموعة") }, singleLine = true,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.emerald, unfocusedBorderColor = c.line, focusedContainerColor = c.card, unfocusedContainerColor = c.card, cursorColor = c.emerald),
            )
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(contacts, key = { it.id }) { u ->
                    val on = u.id in picked
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).clickable { picked = if (on) picked - u.id else picked + u.id }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(if (on) c.emerald else c.line), contentAlignment = Alignment.Center) { if (on) AnjazIcon(AnjazIcons.Check, c.onEmerald, 16.dp) }
                        Text(u.displayName, color = c.ink, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            error?.let { Text(it, color = c.redDeep, style = MaterialTheme.typography.bodySmall) }
            PrimaryButton(if (busy) "جارٍ الإنشاء" else "إنشاء", { scope.launch { busy = true; error = onCreate(name, picked); busy = false; if (error == null) onDismiss() } }, Modifier.fillMaxWidth(), enabled = !busy)
        }
    }
}

@Composable
private fun ModelSheet(stt: com.anjaz.app.stt.SttViewModel) {
    val c = Anjaz.colors
    val need by stt.needModel.collectAsStateWithLifecycle()
    val st by stt.state.collectAsStateWithLifecycle()
    if (!need) return
    ModalBottomSheet(onDismissRequest = stt::dismissModel, containerColor = c.surface) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("نموذج التعرف على الكلام", color = c.ink, style = MaterialTheme.typography.titleLarge)
            Text("يُنزَّل مرة واحدة فقط (${stt.sizeLabel}، يُفضَّل واي فاي). بعدها يعمل التحويل على جهازك بلا إنترنت، ولا يُرسل صوتك لأي جهة.", color = c.mute, style = MaterialTheme.typography.bodyMedium)
            when (val s = st) {
                is com.anjaz.app.stt.ModelState.Downloading -> {
                    androidx.compose.material3.LinearProgressIndicator(progress = { s.percent / 100f }, Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), color = c.emerald, trackColor = c.line)
                    Text(ltr("${s.percent}") + "٪", color = c.mute, style = MaterialTheme.typography.labelLarge)
                }
                is com.anjaz.app.stt.ModelState.Failed -> {
                    Text(s.reason, color = c.redDeep, style = MaterialTheme.typography.bodySmall)
                    PrimaryButton("إعادة المحاولة", stt::downloadModel, Modifier.fillMaxWidth())
                }
                else -> PrimaryButton("تنزيل النموذج", stt::downloadModel, Modifier.fillMaxWidth())
            }
        }
    }
}
