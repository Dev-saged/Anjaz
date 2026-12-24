package com.anjaz.app.data

import androidx.room.withTransaction
import com.anjaz.app.data.db.AnjazDatabase
import com.anjaz.app.data.db.OutboxEntity
import com.anjaz.app.data.db.OutboxState
import com.anjaz.app.data.db.TaskEntity
import com.anjaz.app.data.db.TaskEventEntity
import com.anjaz.app.domain.Outcome
import com.anjaz.app.domain.Priority
import com.anjaz.app.domain.Profile
import com.anjaz.app.domain.Role
import com.anjaz.app.domain.TaskStatus
import com.anjaz.app.schema.SchemaValidator
import com.anjaz.app.schema.Schemas
import java.util.Calendar
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class TaskOpPayload(val taskId: String, val status: String, val note: String? = null, val eventId: String? = null)

@Singleton
class TaskRepository @Inject constructor(
    private val db: AnjazDatabase,
    private val clock: Clock,
) {
    private val json = Json { encodeDefaults = true }

    suspend fun create(
        values: Map<String, String>,
        actorId: String,
        regionId: String? = null,
        squareId: String? = null,
        assigneeId: String? = null,
        deadline: Long? = null,
    ): Outcome<String> {
        val errors = SchemaValidator.validate(Schemas.task, values)
        if (errors.isNotEmpty()) return Outcome.Failure(errors.values.first())
        val clean = SchemaValidator.clean(Schemas.task, values)
        val now = clock.now()
        val id = UUID.randomUUID().toString()
        val task = TaskEntity(
            id = id, number = null, title = clean.getValue("title"), description = clean.getValue("description"),
            createdBy = actorId, regionId = regionId, squareId = squareId, assigneeId = assigneeId?.takeIf { it.isNotBlank() },
            priority = Priority.parse(clean.getValue("priority")).name,
            status = TaskStatus.NEW.name, deadline = deadline ?: deadlineFor(values["deadline"].orEmpty(), now),
            createdAt = now, updatedAt = now, archived = false,
        )
        return runCatching {
            db.withTransaction {
                db.tasks().insert(task)
                val ev = event(id, null, TaskStatus.NEW, actorId, null, now)
                db.taskEvents().insert(ev)
                db.outbox().insertIgnore(outbox("task", "create", TaskOpPayload(id, TaskStatus.NEW.name, null, ev.id), now))
            }
            Outcome.Ok(id)
        }.getOrElse { Outcome.Failure("تعذّر الحفظ محلياً") }
    }

    private data class Spec(val regionId: String?, val squareId: String?, val assigneeId: String? = null, val campId: String? = null)

    /** تكليف واحد أو أكثر: مهمة مستقلة لكل جهة ليُتابَع إنجازها على حدة. */
    suspend fun createBatch(values: Map<String, String>, actor: Profile, deadline: Long?, target: TaskTarget): Outcome<Int> {
        val errors = SchemaValidator.validate(Schemas.task, values)
        if (errors.isNotEmpty()) return Outcome.Failure(errors.values.first())
        val clean = SchemaValidator.clean(Schemas.task, values)
        val dir = db.directory()
        val specs: List<Spec> = when (target.kind) {
            TargetKind.ALL_SQUARES -> DirectoryRepository.squaresInScope(actor, dir.allSquares()).map { Spec(it.regionId, it.id) }
            TargetKind.ALL_CAMPS -> DirectoryRepository.campsInScope(actor, dir.allCamps()).map { Spec(it.regionId.ifEmpty { actor.regionId.orEmpty() }, it.squareId, null, it.id) }
            TargetKind.SQUARE -> target.ids.mapNotNull { dir.squareById(it) }
                .let { DirectoryRepository.squaresInScope(actor, it) }.map { Spec(it.regionId, it.id) }
            TargetKind.CAMP -> target.ids.mapNotNull { dir.campById(it) }
                .let { DirectoryRepository.campsInScope(actor, it) }.map { Spec(it.regionId.ifEmpty { actor.regionId.orEmpty() }, it.squareId, null, it.id) }
            // المهمة تُسجَّل في نطاق المكلَّف لا المرسِل، فيراها في قائمته ويراها مديره المباشر
            TargetKind.PERSONS -> {
                val users = dir.allUsers().associateBy { it.id }
                target.ids.distinct().filter { it.isNotBlank() }.mapNotNull { id ->
                    val u = users[id] ?: return@mapNotNull null
                    if (!canAssignTo(actor, u)) return@mapNotNull null
                    Spec(u.regionId ?: actor.regionId, u.squareId, id, u.campId)
                }
            }
        }
        if (specs.isEmpty()) return Outcome.Failure("لا توجد جهة مطابقة لهذا التكليف")
        val now = clock.now()
        return runCatching {
            db.withTransaction {
                specs.forEach { sp ->
                    val id = UUID.randomUUID().toString()
                    db.tasks().insert(
                        TaskEntity(
                            id = id, number = null, title = clean.getValue("title"), description = clean.getValue("description"),
                            createdBy = actor.uid, createdByName = actor.displayName, regionId = sp.regionId, squareId = sp.squareId, assigneeId = sp.assigneeId,
                            priority = Priority.parse(clean.getValue("priority")).name, status = TaskStatus.NEW.name,
                            deadline = deadline, createdAt = now, updatedAt = now, archived = false, campId = sp.campId,
                        ),
                    )
                    val ev = event(id, null, TaskStatus.NEW, actor.uid, null, now)
                    db.taskEvents().insert(ev)
                    db.outbox().insertIgnore(outbox("task", "create", TaskOpPayload(id, TaskStatus.NEW.name, null, ev.id), now))
                }
            }
            Outcome.Ok(specs.size)
        }.getOrElse { Outcome.Failure("تعذّر الحفظ محلياً") }
    }

    /** خطة توزيع: مهمة لكل مربع بعنوانه ووصفه الخاص (كميته وتفصيل مخيماته). */
    suspend fun createDistribution(actor: Profile, items: List<Triple<com.anjaz.app.data.db.SquareEntity, String, String>>, deadline: Long?, urgent: Boolean): Outcome<Int> {
        if (!actor.canAssign) return Outcome.Failure("ليس لديك صلاحية إرسال مهام")
        val scoped = DirectoryRepository.squaresInScope(actor, items.map { it.first }).map { it.id }.toSet()
        val list = items.filter { it.first.id in scoped }
        if (list.isEmpty()) return Outcome.Failure("لا مربعات ضمن نطاقك في هذه الخطة")
        val now = clock.now()
        return runCatching {
            db.withTransaction {
                list.forEach { (sq, title, desc) ->
                    val id = UUID.randomUUID().toString()
                    db.tasks().insert(
                        TaskEntity(
                            id = id, number = null, title = title.take(120), description = desc.take(1000),
                            createdBy = actor.uid, createdByName = actor.displayName, regionId = sq.regionId, squareId = sq.id, assigneeId = null,
                            priority = if (urgent) Priority.URGENT.name else Priority.NORMAL.name, status = TaskStatus.NEW.name,
                            deadline = deadline, createdAt = now, updatedAt = now, archived = false,
                        ),
                    )
                    val ev = event(id, null, TaskStatus.NEW, actor.uid, null, now)
                    db.taskEvents().insert(ev)
                    db.outbox().insertIgnore(outbox("task", "create", TaskOpPayload(id, TaskStatus.NEW.name, null, ev.id), now))
                }
            }
            Outcome.Ok(list.size)
        }.getOrElse { Outcome.Failure("تعذّر الحفظ محلياً") }
    }

    /** يُكلَّف من هو داخل نطاق المرسِل الإداري فقط (قاعدة الإنشاء في Firestore تشترط ذلك). */
    fun canAssignTo(actor: Profile, u: com.anjaz.app.data.db.UserEntity): Boolean = u.id != actor.uid && u.active && !u.deleted && when (actor.roleEnum) {
        Role.CENTRAL -> u.role != Role.CENTRAL.name
        Role.REGION_MANAGER, Role.REGION_ADMIN -> u.regionId == actor.regionId && u.role in setOf(Role.SQUARE_MANAGER.name, Role.FIELD_STAFF.name, Role.REGION_ADMIN.name)
        Role.SQUARE_MANAGER -> actor.leadsSquare(u.squareId) && u.regionId == actor.regionId &&
            (u.role == Role.FIELD_STAFF.name || (u.role == Role.SQUARE_MANAGER.name && u.squareId != actor.squareId))
        Role.FIELD_STAFF -> false
    }

    fun canDelete(p: Profile) = p.roleEnum.rank >= Role.SQUARE_MANAGER.rank

    suspend fun delete(taskId: String, actor: Profile): Outcome<Unit> {
        if (!canDelete(actor)) return Outcome.Failure("ليس لديك صلاحية حذف المهام")
        val now = clock.now()
        return runCatching {
            db.withTransaction {
                val t = db.tasks().byId(taskId) ?: return@withTransaction Outcome.Failure("المهمة غير موجودة")
                db.tasks().setDeleted(taskId, now, now)
                db.outbox().insertIgnore(outbox("task", "delete", TaskOpPayload(taskId, t.status), now))
                Outcome.Ok(Unit)
            }
        }.getOrElse { Outcome.Failure("تعذّر الحذف محلياً") }
    }

    suspend fun restore(taskId: String): Outcome<Unit> {
        val now = clock.now()
        return runCatching {
            db.withTransaction {
                val t = db.tasks().byId(taskId) ?: return@withTransaction Outcome.Failure("المهمة غير موجودة")
                db.tasks().setDeleted(taskId, null, now)
                db.outbox().insertIgnore(outbox("task", "restore", TaskOpPayload(taskId, t.status), now))
                Outcome.Ok(Unit)
            }
        }.getOrElse { Outcome.Failure("تعذّر الاسترجاع محلياً") }
    }

    suspend fun purge(taskId: String): Outcome<Unit> {
        val now = clock.now()
        return runCatching {
            db.withTransaction {
                val t = db.tasks().byId(taskId) ?: return@withTransaction Outcome.Ok(Unit)
                db.tasks().setDeleted(taskId, Trash.EXPIRED, now)
                db.outbox().insertIgnore(outbox("task", "purge", TaskOpPayload(taskId, t.status), now))
                Outcome.Ok(Unit)
            }
        }.getOrElse { Outcome.Failure("تعذّر الحذف النهائي") }
    }

    suspend fun transition(taskId: String, to: TaskStatus, actorId: String, note: String? = null): Outcome<Unit> {
        val now = clock.now()
        return runCatching {
            db.withTransaction {
                val task = db.tasks().byId(taskId) ?: return@withTransaction Outcome.Failure("المهمة غير موجودة")
                val from = TaskStatus.parse(task.status)
                if (!from.canMoveTo(to)) return@withTransaction Outcome.Failure("انتقال غير مسموح")
                db.tasks().update(task.copy(status = to.name, updatedAt = now))
                val ev = event(taskId, from, to, actorId, note, now)
                db.taskEvents().insert(ev)
                db.outbox().insertIgnore(outbox("task", "status", TaskOpPayload(taskId, to.name, note, ev.id), now))
                Outcome.Ok(Unit)
            }
        }.getOrElse { Outcome.Failure("تعذّر الحفظ محلياً") }
    }

    private fun event(taskId: String, from: TaskStatus?, to: TaskStatus, actor: String, note: String?, at: Long) =
        TaskEventEntity(UUID.randomUUID().toString(), taskId, from?.name, to.name, actor, note, at)

    private fun outbox(entity: String, op: String, payload: TaskOpPayload, now: Long) = OutboxEntity(
        idempotencyKey = UUID.randomUUID().toString(), entity = entity, op = op,
        payload = json.encodeToString(payload), state = OutboxState.LOCAL, attempts = 0,
        lastError = null, createdAt = now, sentAt = null,
    )

    private fun deadlineFor(key: String, now: Long): Long? {
        val days = when (key) { "today" -> 0; "tomorrow" -> 1; "3d" -> 3; else -> return null }
        return Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, days)
            set(Calendar.HOUR_OF_DAY, 15); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
