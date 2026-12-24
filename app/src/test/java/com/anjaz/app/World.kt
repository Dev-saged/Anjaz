package com.anjaz.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.anjaz.app.cloud.AuthRepository
import com.anjaz.app.cloud.CloudState
import com.anjaz.app.data.AccountsRepository
import com.anjaz.app.data.ChatRepository
import com.anjaz.app.data.Clock
import com.anjaz.app.data.DashboardRepository
import com.anjaz.app.data.DirectoryRepository
import com.anjaz.app.data.SessionStore
import com.anjaz.app.data.SosRepository
import com.anjaz.app.data.TaskQueries
import com.anjaz.app.data.TaskRepository
import com.anjaz.app.data.db.AnjazDatabase
import com.anjaz.app.data.db.CampEntity
import com.anjaz.app.data.db.MessageEntity
import com.anjaz.app.data.db.RegionEntity
import com.anjaz.app.data.db.RoomEntity
import com.anjaz.app.data.db.SosEntity
import com.anjaz.app.data.db.SquareEntity
import com.anjaz.app.data.db.TaskEntity
import com.anjaz.app.data.db.UserEntity
import com.anjaz.app.domain.Profile
import com.anjaz.app.sync.ApiClient
import com.anjaz.app.sync.NoRemoteStore
import com.anjaz.app.sync.Notifier
import com.anjaz.app.sync.SyncEngine
import com.anjaz.app.sync.SyncScheduler
import kotlinx.coroutines.runBlocking

/** بيئة كاملة في الذاكرة ببيانات ميدانية واقعية لاختبار الشاشات الفعلية. */
class World(val profile: Profile) {
    val ctx: Context = ApplicationProvider.getApplicationContext()
    val now = System.currentTimeMillis()
    val clock = Clock { now }
    val db: AnjazDatabase = Room.inMemoryDatabaseBuilder(ctx, AnjazDatabase::class.java).allowMainThreadQueries().build()
    private val cloud = CloudState(ctx)
    private val store = SessionStore(ctx)
    val auth = AuthRepository(cloud, store, com.anjaz.app.data.LocalData(ctx, db))
    val api = ApiClient(cloud)
    val engine = SyncEngine(db, NoRemoteStore, Notifier { _, _ -> }, clock)
    val scheduler = SyncScheduler(ctx, engine)
    val tasks = TaskRepository(db, clock)
    val queries = TaskQueries(db, clock)
    val directory = DirectoryRepository(db, clock)
    val dashboard = DashboardRepository(db, clock)
    val accounts = AccountsRepository(db, api)
    val chat = ChatRepository(db, clock)
    val sos = SosRepository(db, clock)

    init { runBlocking { store.save(profile); seed() } }

    private suspend fun seed() {
        val d = db.directory()
        val day = 86_400_000L
        d.upsertRegion(RegionEntity("R1", "القرارة", null, "0599000001", true, 1))
        listOf(
            SquareEntity("S1", "R1", "دار السلام", null, null, "0599111222", 1, "منتصر العبادلة"),
            SquareEntity("S2", "R1", "الغفران", null, null, "0599111333", 1, "رائد أبو سمرة"),
            SquareEntity("S3", "R1", "سنابل", null, null, null, 1, "إياد العبادلة"),
            SquareEntity("S4", "R1", "الأمل", null, null, null, 1, "نهال شاهين", null, "S3"),
            SquareEntity("S5", "R1", "الساحل", null, null, null, 1, "فايق شاهين", null, "S3"),
        ).forEach { d.upsertSquare(it) }
        listOf(
            CampEntity("C1", "R1", "S1", "بيت لاهيا القواسمة", "عبد الباري الأدهم", null, "0598222111", 1, null, 1420),
            CampEntity("C2", "R1", "S1", "اليقين", "نهال العبادلة", null, null, 1, null, 2169),
            CampEntity("C3", "R1", "S2", "الواحة", "فايق محمود شاهين", null, null, 1, null, 1195),
            CampEntity("C4", "R1", "S4", "صافي", "عبد الهادي صافي", null, null, 1, null, 640),
            CampEntity("C5", "R1", "S5", "كريم", "فادي العبادلة", null, null, 1, null, null),
        ).forEach { d.upsertCamp(it) }
        listOf(
            UserEntity("u1", "central@anjaz.ps", "أبو محمد العبادلة", "CENTRAL", null, null, true, 1),
            UserEntity("u2", "rm@anjaz.ps", "سامي النجار", "REGION_MANAGER", "R1", null, true, 1),
            UserEntity("u3", "sm1@anjaz.ps", "منتصر العبادلة", "SQUARE_MANAGER", "R1", "S1", true, 1),
            UserEntity("u4", "fs1@anjaz.ps", "هبة أبو جزر", "FIELD_STAFF", "R1", "S1", true, 1, false, "C1"),
            UserEntity("u5", "sm3@anjaz.ps", "إياد العبادلة", "SQUARE_MANAGER", "R1", "S3", true, 1),
            UserEntity("u6", "fs4@anjaz.ps", "كريم صافي", "FIELD_STAFF", "R1", "S4", true, 1),
        ).forEach { d.upsertUser(it) }
        fun task(id: String, title: String, status: String, pr: String, due: Long?, sq: String?, camp: String? = null, who: String? = null) = TaskEntity(
            id, null, title, "مطابقة الكشوف قبل التسليم وتوثيق المستلمين بالصور، مع رفع النواقص فوراً.", "u2", "R1", sq, who, pr, status, due, now - day, now - 3_600_000, false, camp, null, "سامي النجار",
        )
        listOf(
            task("t1", "توزيع 1,200 طرد غذائي على مخيمات دار السلام حسب كشف الأسر المحدّث", "IN_PROGRESS", "URGENT", now + 3_600_000, "S1", "C1"),
            task("t2", "فحص خزانات المياه", "AWAITING_REVIEW", "NORMAL", now + 7_200_000, "S2", null, "u4"),
            task("t3", "ترميم خيام متضررة من المطر", "NEW", "URGENT", now - day, "S4"),
            task("t4", "تحديث كشف الأسر المستفيدة", "NEW", "NORMAL", now + 2 * day, "S1", null, "u4"),
            task("t5", "صيانة إنارة الممر الرئيسي", "APPROVED", "NORMAL", now + 1_000_000, "S3"),
        ).forEach { db.tasks().insert(it) }
        db.sos().upsert(SosEntity("e1", "u4", "هبة أبو جزر", "R1", "S1", "OPEN", "تسرّب مياه داخل ثلاث خيام ونحتاج مضخة", 31.38, 34.33, now - 600_000, now - 600_000))
        db.chat().upsertRoom(RoomEntity("d_u2_u3", "direct", "", "u2,u3", "تمام، نبدأ الساعة التاسعة", now - 300_000, "u2=سامي النجار|u3=منتصر العبادلة"))
        db.chat().upsertRoom(RoomEntity("g1", "group", "فريق التوزيع", "u1,u2,u3,u4", "وصلت الشاحنة", now - day, ""))
        listOf(
            MessageEntity("m1", "d_u2_u3", "u3", "text", "السلام عليكم، وصلت الكمية كاملة للمخزن.", now - day - 60_000, "u3,u2", "SENT", senderName = "منتصر العبادلة"),
            MessageEntity("m2", "d_u2_u3", "u2", "text", "ممتاز. جهّز كشف الأسر ونوزّع غداً بإذن الله.", now - 400_000, "u2,u3", "SENT", senderName = "سامي النجار"),
            MessageEntity("m3", "d_u2_u3", "u3", "text", "تمام، نبدأ الساعة التاسعة", now - 300_000, "u3", "SENT", senderName = "منتصر العبادلة"),
        ).forEach { db.chat().insertMessage(it) }
    }

    companion object {
        val manager = Profile("u2", "rm@anjaz.ps", "سامي النجار", "REGION_MANAGER", "R1")
        val staff = Profile("u4", "fs1@anjaz.ps", "هبة أبو جزر", "FIELD_STAFF", "R1", "S1", "C1")
        val central = Profile("u1", "central@anjaz.ps", "أبو محمد العبادلة", "CENTRAL")
    }
}
