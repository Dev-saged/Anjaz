package com.anjaz.app.sync

import androidx.room.withTransaction
import com.anjaz.app.data.Trash
import com.anjaz.app.data.Clock
import com.anjaz.app.data.Outbox
import com.anjaz.app.data.csv
import com.anjaz.app.data.db.MessageEntity
import com.anjaz.app.data.db.MessageState
import com.anjaz.app.data.db.RoomEntity
import com.anjaz.app.data.db.SosEntity
import com.anjaz.app.data.db.AnjazDatabase
import com.anjaz.app.data.db.OutboxEntity
import com.anjaz.app.data.db.OutboxState
import com.anjaz.app.data.db.TaskEntity
import com.anjaz.app.data.TaskOpPayload
import com.anjaz.app.domain.Profile
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

data class PushResult(val sent: Int, val retryLater: Boolean)

@Singleton
class SyncEngine @Inject constructor(
    private val db: AnjazDatabase,
    private val remote: RemoteStore,
    private val notifier: Notifier,
    private val clock: Clock,
    private val media: com.anjaz.app.media.MediaTransport = com.anjaz.app.media.NoMedia,
    private val session: com.anjaz.app.data.SessionStore? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val enabled: Boolean get() = remote.enabled

    private val pushing = Mutex()
    private val _revoked = MutableStateFlow<String?>(null)
    private val _resync = MutableStateFlow(0)

    /** uid حساب أوقفته الإدارة أو حذفته: تُغلق جلسته. */
    val revoked: StateFlow<String?> = _revoked

    /** يتغيّر حين يلزم إعادة الاستماع من جديد (بعد تجاهل عملية مرفوضة مثلاً). */
    val resync: StateFlow<Int> = _resync

    /** جولة إرسال واحدة في كل لحظة، ولا إرسال بلا جلسة مفتوحة. */
    suspend fun pushPending(): PushResult = pushing.withLock {
        if (!remote.enabled || (session != null && session.profile.first() == null)) PushResult(0, false) else pushAll()
    }

    private suspend fun pushAll(): PushResult {
        db.outbox().recoverSending()
        var sent = 0
        var retry = false
        val blocked = mutableSetOf<String>()
        for (op in db.outbox().pending()) {
            val scope = scopeOf(op)
            if ((scope ?: waitsOn(op)) in blocked) { retry = true; continue }
            db.outbox().mark(op.idempotencyKey, OutboxState.SENDING, 0, null, null)
            val result = runCatching { dispatch(op) }.recoverCatching { e -> if (e is RemoteDenied && landed(op)) Unit else throw e }
            (result.exceptionOrNull() as? kotlinx.coroutines.CancellationException)?.let { throw it }
            if (result.isSuccess) {
                db.outbox().mark(op.idempotencyKey, OutboxState.SYNCED, 1, null, clock.now())
                sent++
                runCatching { notifyFor(op) }
            } else {
                val e = result.exceptionOrNull()
                val terminal = e is RemoteDenied || (e is com.anjaz.app.media.HttpFailure && e.permanent) || op.attempts + 1 >= MAX_ATTEMPTS
                db.outbox().mark(op.idempotencyKey, if (terminal) OutboxState.NEEDS_ATTENTION else OutboxState.FAILED, 1, e?.message?.take(200), null)
                if (terminal) { markMessageFailed(op); continue }
                retry = true
                // انقطاع الشبكة يوقف الجولة؛ أي فشل آخر لا يعطّل بقية العمليات المستقلة
                if (e is java.io.IOException && e !is com.anjaz.app.media.HttpFailure) return PushResult(sent, true)
                scope?.let { blocked += it }
            }
        }
        return PushResult(sent, retry)
    }

    /** العمليات المترابطة بالترتيب تتشارك نطاقاً: مهمة واحدة، أو إنشاء غرفة قبل رسائلها. */
    private fun scopeOf(op: OutboxEntity): String? = when (op.entity) {
        "task" -> runCatching { json.decodeFromString<TaskOpPayload>(op.payload).taskId }.getOrNull()?.let { "task:$it" }
        "room" -> "room:" + Outbox.parse(op.payload).id
        else -> null
    }

    private fun waitsOn(op: OutboxEntity): String? = if (op.entity == "message") Outbox.parse(op.payload).roomId?.let { "room:$it" } else null

    /** وصلت الكتابة سابقاً وضاع تأكيدها: إعادة الإرسال تُرفض لكن الخادم يحمل النتيجة نفسها. */
    private suspend fun landed(op: OutboxEntity): Boolean = runCatching {
        when (op.entity) {
            "task" -> {
                val p = json.decodeFromString<TaskOpPayload>(op.payload)
                val ok = when (op.op) {
                    "create" -> remote.exists("tasks/${p.taskId}")
                    "status" -> remote.field("tasks/${p.taskId}", "status") == p.status
                    else -> false
                }
                if (ok) p.eventId?.let { id ->
                    if (!remote.exists("tasks/${p.taskId}/events/$id")) db.taskEvents().byId(id)?.let { remote.appendEvent(it) }
                }
                ok
            }
            "sos" -> Outbox.parse(op.payload).let { p ->
                if (op.op == "create") remote.exists("sos/${p.id}") else p.status != null && remote.field("sos/${p.id}", "status") == p.status
            }
            "room" -> remote.exists("rooms/${Outbox.parse(op.payload).id}")
            "message" -> Outbox.parse(op.payload).let { p ->
                val path = "rooms/${p.roomId}/messages/${p.id}"
                when (op.op) {
                    "send" -> remote.exists(path).also { if (it) db.chat().setState(p.id, MessageState.SENT) }
                    "unsend" -> remote.field(path, "type") == "deleted"
                    else -> true // إيصال قراءة: لا يستحق تنبيهاً
                }
            }
            else -> false
        }
    }.getOrDefault(false)

    /** تجاهل عملية مرفوضة: ما لم يصل الخادم يُزال محلياً، وما اختلف عنه يعود لنسخته. */
    suspend fun discard(key: String) {
        val op = db.outbox().byKey(key) ?: return
        db.withTransaction {
            db.outbox().discard(key)
            if (op.entity == "task") {
                val p = json.decodeFromString<TaskOpPayload>(op.payload)
                if (op.op == "create") db.tasks().remove(p.taskId) else db.tasks().byId(p.taskId)?.let { db.tasks().update(it.copy(updatedAt = 0)) }
            }
        }
        _resync.value++
    }

    /** المستمع لا يموت مع أول خطأ: يعيد المحاولة بفاصل يتزايد حتى دقيقة. */
    private fun <T> Flow<T>.resilient(): Flow<T> = retryWhen { e, n ->
        if (e is kotlinx.coroutines.CancellationException) false
        else { delay((2_000L shl n.coerceAtMost(5).toInt()).coerceAtMost(60_000)); true }
    }

    private suspend fun markMessageFailed(op: OutboxEntity) {
        if (op.entity == "message" && op.op == "send") db.chat().setState(Outbox.parse(op.payload).id, MessageState.FAILED)
    }

    private suspend fun dispatch(op: OutboxEntity) {
        when (op.entity) {
            "task" -> dispatchTask(op)
            "sos" -> {
                val p = Outbox.parse(op.payload)
                val s = db.sos().byId(p.id) ?: return
                if (op.op == "create") remote.createSos(s.copy(status = "OPEN", updatedAt = s.createdAt))
                else remote.updateSosStatus(s.id, p.status ?: s.status, p.by, p.at ?: s.updatedAt)
            }
            "region" -> db.directory().regionById(Outbox.parse(op.payload).id)?.let { remote.createRegion(it) }
            "square" -> db.directory().squareById(Outbox.parse(op.payload).id)?.let { remote.createSquare(it) }
            "camp" -> db.directory().campById(Outbox.parse(op.payload).id)?.let { remote.createCamp(it) }
            "room" -> db.chat().roomById(Outbox.parse(op.payload).id)?.let { remote.createRoom(it) }
            "message" -> {
                val p = Outbox.parse(op.payload)
                if (op.op == "send") {
                    val m = db.chat().messageById(p.id) ?: return
                    if (m.mediaId.isNotEmpty() && m.localPath.isNotEmpty()) media.upload(m.roomId, m.mediaId, java.io.File(m.localPath), m.mediaMime)
                    remote.sendMessage(m, com.anjaz.app.media.previewOf(m))
                    db.chat().setState(m.id, MessageState.SENT)
                } else if (op.op == "unsend") {
                    remote.unsendMessage(p.roomId.orEmpty(), p.id)
                } else {
                    remote.markRead(p.roomId.orEmpty(), p.id, p.by.orEmpty())
                }
            }
        }
    }

    private suspend fun dispatchTask(op: OutboxEntity) {
        val p = json.decodeFromString<TaskOpPayload>(op.payload)
        val event = p.eventId?.let { db.taskEvents().byId(it) }
        when (op.op) {
            // الإنشاء يُرسل بحالته الأولى ثم تلحقه العمليات بالترتيب، وإلا ترفضه القواعد
            "create" -> db.tasks().byId(p.taskId)?.let { remote.createTask(it.copy(status = "NEW", updatedAt = it.createdAt)) }
            "status" -> db.tasks().byId(p.taskId)?.let { remote.updateTaskStatus(it.id, p.status, event?.at ?: it.updatedAt) }
            "delete", "restore", "purge" -> db.tasks().byId(p.taskId)?.let { remote.setTaskDeleted(it.id, it.deletedAt, it.updatedAt) }
        }
        event?.let { remote.appendEvent(it) }
    }

    private suspend fun notifyFor(op: OutboxEntity) {
        when {
            op.entity == "task" && op.op in setOf("create", "status") -> notifier.notify("task", json.decodeFromString<TaskOpPayload>(op.payload).taskId)
            op.entity == "sos" && op.op == "create" -> notifier.notify("sos", Outbox.parse(op.payload).id)
            op.entity == "message" && op.op == "send" -> notifier.notify("chat", Outbox.parse(op.payload).roomId.orEmpty())
        }
    }

    suspend fun applySos(list: List<SosEntity>) = db.withTransaction {
        list.forEach { r ->
            val local = db.sos().byId(r.id)
            if (local == null || (db.outbox().unsyncedFor(r.id) == 0 && r.updatedAt >= local.updatedAt)) db.sos().upsert(r)
        }
    }

    suspend fun applyRooms(list: List<RoomEntity>) = db.withTransaction {
        list.forEach { r ->
            val local = db.chat().roomById(r.id)
            val name = local?.name?.ifEmpty { r.name } ?: r.name
            if (local == null || r.lastAt >= local.lastAt) db.chat().upsertRoom(r.copy(name = name)) else if (local.name.isEmpty()) db.chat().upsertRoom(local.copy(name = name))
        }
    }

    suspend fun applyMessages(list: List<MessageEntity>) = db.withTransaction {
        list.forEach { r ->
            val local = db.chat().messageById(r.id)
            // حذفها صاحبها هنا ولم يصل الحذف بعد: لا يعود نصها
            if (local?.type == "deleted" && r.type != "deleted") return@forEach
            val merged = ((local?.readBy.orEmpty().csv()) + r.readBy.csv()).distinct().joinToString(",")
            val keep = if (local != null && local.mediaId.isNotEmpty()) {
                r.copy(localPath = local.localPath, mediaState = local.mediaState, transcript = local.transcript)
            } else r
            val next = keep.copy(readBy = merged, state = MessageState.SENT)
            if (next != local) db.chat().upsertMessage(next)
            db.chat().touchRoom(r.roomId, com.anjaz.app.media.previewOf(r), r.createdAt)
        }
    }

    fun listenRoom(scope: CoroutineScope, roomId: String): Job? {
        if (!remote.enabled) return null
        return scope.launch { remote.messages(roomId).resilient().collect { applyMessages(it) } }
    }

    suspend fun applyEvents(list: List<com.anjaz.app.data.db.TaskEventEntity>) = db.withTransaction { list.forEach { db.taskEvents().insert(it) } }

    fun listenTask(scope: CoroutineScope, taskId: String): Job? {
        if (!remote.enabled) return null
        return scope.launch { remote.events(taskId).resilient().collect { applyEvents(it) } }
    }

    suspend fun applyTasks(remoteTasks: List<TaskEntity>) = db.withTransaction {
        remoteTasks.forEach { r ->
            val local = db.tasks().byId(r.id)
            val pending = local != null && db.outbox().unsyncedFor(r.id) > 0
            if (Trash.expired(r.deletedAt)) { if (local != null && !pending) db.tasks().remove(r.id); return@forEach }
            if (local == null || (!pending && r.updatedAt > local.updatedAt)) db.tasks().upsert(r.copy(number = r.number ?: local?.number))
        }
    }

    private suspend fun applyRegion(r: com.anjaz.app.data.db.RegionEntity) {
        val local = db.directory().regionById(r.id)
        val pending = local != null && db.outbox().unsyncedFor(r.id) > 0
        when {
            Trash.expired(r.deletedAt) -> if (local != null && !pending) db.directory().removeRegion(r.id)
            local == null || (!pending && r.updatedAt >= local.updatedAt) -> db.directory().upsertRegion(r)
        }
    }

    private suspend fun applySquare(r: com.anjaz.app.data.db.SquareEntity) {
        val local = db.directory().squareById(r.id)
        val pending = local != null && db.outbox().unsyncedFor(r.id) > 0
        when {
            Trash.expired(r.deletedAt) -> if (local != null && !pending) db.directory().removeSquare(r.id)
            local == null || (!pending && r.updatedAt >= local.updatedAt) -> db.directory().upsertSquare(r.copy(managerId = r.managerId ?: local?.managerId))
        }
    }

    private suspend fun applyCamp(r: com.anjaz.app.data.db.CampEntity) {
        val local = db.directory().campById(r.id)
        val pending = local != null && db.outbox().unsyncedFor(r.id) > 0
        when {
            Trash.expired(r.deletedAt) -> if (local != null && !pending) db.directory().removeCamp(r.id)
            local == null || (!pending && r.updatedAt >= local.updatedAt) -> db.directory().upsertCamp(r)
        }
    }

    /** إن غيّر المدير دور المستخدم أو مربعه أو مخيمه تتحدّث جلسته فيُعاد الاستماع بالنطاق الصحيح. */
    private suspend fun refreshMe(p: Profile, users: List<com.anjaz.app.data.db.UserEntity>) {
        val me = users.firstOrNull { it.id == p.uid } ?: return
        if (!me.active || me.deleted) { _revoked.value = p.uid; return }
        session?.update(p.uid) { it.copy(displayName = me.displayName, role = me.role, regionId = me.regionId, squareId = me.squareId, campId = me.campId) }
    }

    /** مدير المربع يدير مربعاته الفرعية أيضاً؛ تغيّرها يوسّع نطاق الاستماع. */
    private suspend fun refreshSubs(p: Profile) {
        if (p.roleEnum != com.anjaz.app.domain.Role.SQUARE_MANAGER || p.squareId == null) return
        val subs = db.directory().allSquares().filter { it.parentId == p.squareId && it.deletedAt == null }.map { it.id }.sorted()
        if (subs != p.subSquares) session?.update(p.uid) { if (it.squareId == p.squareId) it.copy(subSquares = subs) else it }
    }

    suspend fun applyUsers(users: List<com.anjaz.app.data.db.UserEntity>) {
        val known = db.directory().allUsers().associateBy { it.id }
        val changed = users.filter { known[it.id] != it }
        if (changed.isNotEmpty()) db.withTransaction { changed.forEach { db.directory().upsertUser(it) } }
    }

    fun listen(scope: CoroutineScope, profile: Profile): List<Job> {
        if (!remote.enabled) return emptyList()
        _revoked.value = null
        return listOf(
            scope.launch { remote.tasks(profile).resilient().collect { applyTasks(it) } },
            scope.launch { remote.users(profile).resilient().collect { applyUsers(it); refreshMe(profile, it) } },
            scope.launch { remote.regions(profile).resilient().collect { r -> db.withTransaction { r.forEach { applyRegion(it) } } } },
            scope.launch { remote.squares(profile).resilient().collect { r -> db.withTransaction { r.forEach { applySquare(it) } }; refreshSubs(profile) } },
            scope.launch { remote.camps(profile).resilient().collect { r -> db.withTransaction { r.forEach { applyCamp(it) } } } },
            scope.launch { remote.sos(profile).resilient().collect { applySos(it) } },
            scope.launch { remote.rooms(profile).resilient().collect { applyRooms(it) } },
        )
    }

    companion object { const val MAX_ATTEMPTS = 8 }
}
