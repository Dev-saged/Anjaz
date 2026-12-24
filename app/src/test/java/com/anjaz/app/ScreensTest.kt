package com.anjaz.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.anjaz.app.domain.Profile
import com.anjaz.app.ui.components.GlassNavBar
import com.anjaz.app.ui.components.NavItem
import com.anjaz.app.ui.icons.AnjazIcons
import com.anjaz.app.ui.theme.AnjazTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** يرسم الشاشات الحقيقية ببيانات واقعية: لا انهيار مع الخط العادي والمكبّر والوضع الداكن. SHOTS_DIR يحفظها صوراً. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "ar-w360dp-h800dp-xhdpi")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private data class Variant(val tag: String, val font: Float, val dark: Boolean)
    private val variants = listOf(Variant("base", 1f, false), Variant("big", 2f, false), Variant("dark", 1f, true))

    private fun render(name: String, who: Profile = World.manager, content: @Composable (World) -> Unit) {
        val w = World(who)
        var v by mutableStateOf(variants.first())
        rule.setContent {
            key(v) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, v.font)) {
                    AnjazTheme(dark = v.dark) { content(w) }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        variants.forEach { x ->
            rule.runOnUiThread { v = x }
            repeat(12) { rule.mainClock.advanceTimeBy(200); Thread.sleep(25); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
            shot("$name-${x.tag}")
        }
        w.db.close()
    }

    /** يرسم كل النوافذ (الشاشة ثم أي ورقة فوقها) مباشرة بلا انتظار سكون الحركات المستمرة. */
    private fun shot(name: String) = rule.runOnUiThread {
        val wmg = Class.forName("android.view.WindowManagerGlobal")
        val global = wmg.getMethod("getInstance").invoke(null)
        @Suppress("UNCHECKED_CAST")
        val names = wmg.getMethod("getViewRootNames").invoke(global) as Array<String>
        val views = names.map { wmg.getMethod("getRootView", String::class.java).invoke(global, it) as View }
        val base = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        (listOf(base) + views.filter { it !== base && it.width > 0 }).forEach { it.draw(canvas) }
        val dir = System.getProperty("shots.dir")
        if (dir != null) {
            File(dir).mkdirs()
            File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
        }
    }

    @Test fun home() = render("home") { w ->
        com.anjaz.app.ui.home.HomeScreen({}, {}, {}, {}, {}, {}, true, {}, vm = androidx.compose.runtime.remember { com.anjaz.app.ui.home.HomeViewModel(w.dashboard, w.db) })
    }

    @Test fun tasks() = render("tasks") { w ->
        com.anjaz.app.ui.tasks.TasksScreen(androidx.compose.runtime.remember { tasksVm(w) }, {})
    }

    @Test fun tasksList() = render("tasks-list") { w ->
        com.anjaz.app.ui.tasks.TasksScreen(androidx.compose.runtime.remember { tasksVm(w).also { it.openCategory(com.anjaz.app.ui.tasks.TaskCategory.ALL) } }, {})
    }

    @Test fun newTask() = render("new-task") { w ->
        com.anjaz.app.ui.tasks.NewTaskSheet(androidx.compose.runtime.remember { tasksVm(w) }.also { vm -> androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(500); vm.openForm() } })
    }

    @Test fun directory() = render("directory") { w ->
        com.anjaz.app.ui.directory.DirectoryScreen({}, androidx.compose.runtime.remember { com.anjaz.app.ui.directory.DirectoryViewModel(w.directory, w.auth, w.scheduler, w.accounts) })
    }

    @Test fun stats() = render("stats") { w ->
        com.anjaz.app.ui.stats.StatsScreen({}, {}, {}, androidx.compose.runtime.remember { com.anjaz.app.ui.stats.StatsViewModel(w.auth, w.directory) })
    }

    @Test fun distribute() = render("distribute") { w ->
        com.anjaz.app.ui.distribute.DistributeScreen({}, androidx.compose.runtime.remember {
            com.anjaz.app.ui.distribute.DistributeViewModel(w.auth, w.directory, w.tasks, w.scheduler).also { it.edit { i -> i.copy(item = "طرود غذائية", quantity = "1200", unit = "طرد") } }
        })
    }

    @Test fun accounts() = render("accounts") { w ->
        com.anjaz.app.ui.accounts.AccountsScreen({}, androidx.compose.runtime.remember { com.anjaz.app.ui.accounts.AccountsViewModel(w.accounts, w.auth, w.scheduler, w.directory) })
    }

    @Test fun dashboard() = render("dashboard") { w ->
        com.anjaz.app.ui.dashboard.DashboardScreen({}, androidx.compose.runtime.remember { com.anjaz.app.ui.dashboard.DashboardViewModel(w.db, w.auth, w.clock, com.anjaz.app.sync.Notifier { _, _ -> }) })
    }

    @Test fun sos() = render("sos") { w ->
        com.anjaz.app.ui.sos.SosScreen(androidx.compose.runtime.remember { com.anjaz.app.ui.sos.SosViewModel(w.sos, w.auth, w.scheduler) })
    }

    @Test fun chatList() = render("chat") { w ->
        com.anjaz.app.ui.chat.ChatListScreen({}, androidx.compose.runtime.remember { com.anjaz.app.ui.chat.ChatListViewModel(w.chat, w.auth, w.scheduler, w.api, w.directory) })
    }

    @Test fun trash() = render("trash") { w ->
        com.anjaz.app.ui.trash.TrashScreen({}, androidx.compose.runtime.remember { com.anjaz.app.ui.trash.TrashViewModel(w.db, w.tasks, w.directory, w.scheduler, w.clock) })
    }

    @Test fun login() = render("login") { w ->
        com.anjaz.app.ui.login.LoginScreen(androidx.compose.runtime.remember { com.anjaz.app.ui.login.LoginViewModel(w.auth) })
    }

    @Test fun taskDetail() = render("task-detail") { w ->
        com.anjaz.app.ui.tasks.TaskDetailHost(androidx.compose.runtime.remember { tasksVm(w).also { it.openTask("t2") } }) { }
    }

    @Test fun shell() = render("shell") { _ ->
        val c = com.anjaz.app.ui.theme.Anjaz.colors
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(c.surface)) {
            GlassNavBar(
                listOf(NavItem("home", "الرئيسية", AnjazIcons.Home), NavItem("tasks", "المهام", AnjazIcons.Tasks, 3), NavItem("chat", "المحادثات", AnjazIcons.Chat, 12), NavItem("more", "المزيد", AnjazIcons.More)),
                "home", {}, {}, AnjazIcons.Plus, "مهمة جديدة", androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
            )
            com.anjaz.app.ui.components.ApprovalStamp("فحص خزانات المياه") {}
        }
    }

    @Test fun more() = render("more") { _ ->
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().background(com.anjaz.app.ui.theme.Anjaz.colors.surface).padding(18.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(18.dp)) {
            com.anjaz.app.ui.more.MenuGroup("الميدان") {
                com.anjaz.app.ui.more.MenuRow("إحصائيات المنطقة", AnjazIcons.Users, "المخيمات والأسر والأوزان النسبية لكل مربع", onClick = {})
                com.anjaz.app.ui.more.MenuRow("المربعات والمخيمات", AnjazIcons.Map, onClick = {})
            }
            com.anjaz.app.ui.more.MenuGroup("الإدارة") { com.anjaz.app.ui.more.MenuRow("الحسابات", AnjazIcons.User, "إضافة الأشخاص وصلاحياتهم", tint = com.anjaz.app.ui.theme.Anjaz.colors.title, onClick = {}) }
        }
    }

    private fun tasksVm(w: World) = com.anjaz.app.ui.tasks.TasksViewModel(w.queries, w.tasks, w.auth, w.scheduler, w.engine, w.directory)
}
