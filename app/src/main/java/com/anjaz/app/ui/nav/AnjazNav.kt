package com.anjaz.app.ui.nav

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.background
import com.anjaz.app.domain.Profile
import com.anjaz.app.ui.login.AppSessionViewModel
import com.anjaz.app.ui.login.LoginScreen
import com.anjaz.app.ui.login.SessionState
import com.anjaz.app.ui.theme.Anjaz
import com.anjaz.app.ui.components.GlassNavBar
import com.anjaz.app.ui.components.NavItem
import com.anjaz.app.ui.home.HomeScreen
import com.anjaz.app.ui.icons.AnjazIcons
import com.anjaz.app.push.DeepLink
import com.anjaz.app.ui.accounts.AccountsScreen
import com.anjaz.app.ui.audit.AuditScreen
import com.anjaz.app.ui.chat.ChatListScreen
import com.anjaz.app.ui.directory.DirectoryScreen
import com.anjaz.app.ui.reports.ReportsScreen
import com.anjaz.app.ui.chat.ChatRoomScreen
import com.anjaz.app.ui.sos.SosScreen
import com.anjaz.app.ui.more.MoreScreen
import com.anjaz.app.ui.tasks.NewTaskSheet
import com.anjaz.app.ui.tasks.TasksScreen
import com.anjaz.app.ui.tasks.TasksViewModel
import com.anjaz.app.ui.test.SelfTestScreen

object Routes {
    const val HOME = "home"
    const val TASKS = "tasks"
    const val CHAT = "chat"
    const val MORE = "more"
    const val TEST = "test"
    const val SOS = "sos"
    const val ACCOUNTS = "accounts"
    const val DIRECTORY = "directory"
    const val REPORTS = "reports"
    const val DASHBOARD = "dashboard"
    const val AUDIT = "audit"
    const val MAP = "map"
    const val TEMPLATES = "templates"
    const val SEARCH = "search"
    const val DOWNLOADS = "downloads"
    const val TRASH = "trash"
    const val STATS = "stats"
    const val DISTRIBUTE = "distribute"
    const val ROOM = "room/{roomId}"
    /** الشاشات الرئيسية وحدها تُظهر الشريط السفلي. */
    val tabs = setOf(HOME, TASKS, CHAT, MORE, SOS)
    fun room(id: String) = "room/$id"
}

@Composable
fun AnjazRoot(session: AppSessionViewModel = hiltViewModel()) {
    val state by session.state.collectAsStateWithLifecycle()
    when (val st = state) {
        SessionState.Loading -> Box(Modifier.fillMaxSize().background(Anjaz.colors.surface))
        SessionState.LoggedOut -> LoginScreen()
        is SessionState.LoggedIn -> MainShell(st.profile, session)
    }
}

@Composable
private fun MainShell(profile: Profile, session: AppSessionViewModel) {
    val nav = rememberNavController()
    val tasksVm: TasksViewModel = hiltViewModel()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: Routes.HOME
    val haptic = LocalHapticFeedback.current
    val sync: SyncViewModel = hiltViewModel()
    LaunchedEffect(profile.uid, profile.role, profile.regionId, profile.squareId, profile.campId, profile.subSquares) { sync.start(profile) }
    val link by DeepLink.pending.collectAsStateWithLifecycle()
    LaunchedEffect(link) {
        val target = link ?: return@LaunchedEffect
        DeepLink.pending.value = null
        when {
            target.startsWith("task/") -> { nav.navigateTab(Routes.TASKS); tasksVm.openTask(target.removePrefix("task/")) }
            target in Routes.tabs -> nav.navigateTab(target)
            else -> runCatching { nav.navigate(target) { launchSingleTop = true } }
        }
    }
    val snack = remember { SnackbarHostState() }
    val message by tasksVm.message.collectAsStateWithLifecycle()
    LaunchedEffect(message) { message?.let { snack.showSnackbar(it); tasksVm.consumeMessage() } }
    val undo by tasksVm.undo.collectAsStateWithLifecycle()
    LaunchedEffect(undo) {
        undo?.let { id ->
            val r = snack.showSnackbar("نُقلت المهمة إلى سلة المهملات", actionLabel = "تراجع", duration = androidx.compose.material3.SnackbarDuration.Long)
            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) tasksVm.undoDelete(id)
            tasksVm.consumeUndo()
        }
    }

    val unread by sync.unreadRooms.collectAsStateWithLifecycle()
    val fresh by tasksVm.fresh.collectAsStateWithLifecycle()
    val approved by tasksVm.approved.collectAsStateWithLifecycle()
    val unsynced by session.unsynced.collectAsStateWithLifecycle()
    val openCategory = { c: com.anjaz.app.ui.tasks.TaskCategory -> tasksVm.openCategory(c); nav.navigateTab(Routes.TASKS) }
    val items = remember(unread, fresh) {
        listOf(
            NavItem(Routes.HOME, "الرئيسية", AnjazIcons.Home), NavItem(Routes.TASKS, "المهام", AnjazIcons.Tasks, fresh),
            NavItem(Routes.CHAT, "المحادثات", AnjazIcons.Chat, unread), NavItem(Routes.MORE, "المزيد", AnjazIcons.More),
        )
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            nav, startDestination = Routes.HOME,
            enterTransition = { fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 40 } },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(240)) },
            popExitTransition = { fadeOut(tween(160)) },
        ) {
            composable(Routes.HOME) { HomeScreen(onOpenTask = { tasksVm.openTask(it.id) }, onOpenCategory = openCategory, onNewTask = tasksVm::openForm, onOpenSos = { nav.navigateTab(Routes.SOS) }, onSearch = { nav.navigate(Routes.SEARCH) }, onOpenMap = { nav.navigate(Routes.MAP) }, onOpenDirectory = { nav.navigate(Routes.DIRECTORY) }, canAssign = profile.canAssign, onOpenStats = { nav.navigate(Routes.STATS) }) }
            composable(Routes.TASKS) { TasksScreen(tasksVm, onNewTask = tasksVm::openForm) }
            composable(Routes.CHAT) { ChatListScreen(onOpenRoom = { nav.navigate(Routes.room(it)) }) }
            composable(Routes.ROOM) { ChatRoomScreen(onBack = { nav.popBackStack() }, onCall = { nav.navigate("call/new?members=" + it.joinToString(",")) }) }
            composable("call/{id}?members={members}", arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.StringType }, androidx.navigation.navArgument("members") { type = androidx.navigation.NavType.StringType; defaultValue = "" })) { e ->
                com.anjaz.app.call.CallScreen(
                    id = e.arguments?.getString("id").orEmpty(), members = e.arguments?.getString("members").orEmpty().split(",").filter { it.isNotBlank() },
                    onClose = { nav.popBackStack() },
                )
            }
            composable(Routes.SOS) { SosScreen() }
            composable(Routes.MORE) { MoreScreen(profile, onSignOut = { session.signOut() }, unsynced = unsynced, onAskSignOut = session::countUnsynced, onChangePassword = session::changePassword, onOpenSelfTest = { nav.navigate(Routes.TEST) }, onOpenAccounts = { nav.navigate(Routes.ACCOUNTS) }, onOpenDirectory = { nav.navigate(Routes.DIRECTORY) }, onOpenReports = { nav.navigate(Routes.REPORTS) }, onOpenDashboard = { nav.navigate(Routes.DASHBOARD) }, onOpenAudit = { nav.navigate(Routes.AUDIT) }, onOpenMap = { nav.navigate(Routes.MAP) }, onOpenTemplates = { nav.navigate(Routes.TEMPLATES) }, onOpenDownloads = { nav.navigate(Routes.DOWNLOADS) }, onOpenTrash = { nav.navigate(Routes.TRASH) }, onOpenStats = { nav.navigate(Routes.STATS) }, onOpenDistribute = { nav.navigate(Routes.DISTRIBUTE) }) }
            composable(Routes.TRASH) { com.anjaz.app.ui.trash.TrashScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.DOWNLOADS) { com.anjaz.app.downloads.DownloadsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.SEARCH) {
                com.anjaz.app.ui.search.SearchScreen(onBack = { nav.popBackStack() }, onOpen = { h ->
                    when (h.kind) {
                        com.anjaz.app.ui.search.HitKind.MESSAGE -> nav.navigate(Routes.room(h.target))
                        com.anjaz.app.ui.search.HitKind.TASK -> tasksVm.openTask(h.target)
                        com.anjaz.app.ui.search.HitKind.PERSON -> if (profile.canAssign) nav.navigate(Routes.ACCOUNTS) else nav.navigateTab(Routes.CHAT)
                        else -> nav.navigate(Routes.DIRECTORY)
                    }
                })
            }
            composable(Routes.TEMPLATES) { com.anjaz.app.ui.templates.TemplatesScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.MAP) { com.anjaz.app.ui.map.LiveMapScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.AUDIT) { AuditScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.DASHBOARD) { com.anjaz.app.ui.dashboard.DashboardScreen(onBack = { nav.popBackStack() }, onOpenTask = tasksVm::openTask) }
            composable(Routes.REPORTS) { ReportsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.DIRECTORY) { DirectoryScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.STATS) { com.anjaz.app.ui.stats.StatsScreen(onBack = { nav.popBackStack() }, onManage = { nav.navigate(Routes.DIRECTORY) }, onDistribute = { nav.navigate(Routes.DISTRIBUTE) }) }
            composable(Routes.DISTRIBUTE) { com.anjaz.app.ui.distribute.DistributeScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.ACCOUNTS) { AccountsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.TEST) { SelfTestScreen() }
        }
        if (route in Routes.tabs) {
            GlassNavBar(
                items, route, { nav.navigateTab(it) },
                onFab = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (profile.canAssign) tasksVm.openForm() else nav.navigateTab(Routes.SOS)
                },
                fabIcon = if (profile.canAssign) AnjazIcons.Plus else AnjazIcons.Sos,
                fabLabel = if (profile.canAssign) "مهمة جديدة" else "نداء استغاثة",
                fabColor = if (profile.canAssign) null else Anjaz.colors.red,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        SnackbarHost(snack, Modifier.align(Alignment.TopCenter).statusBarsPadding())
        NewTaskSheet(tasksVm)
        com.anjaz.app.ui.tasks.TaskDetailHost(tasksVm)
        com.anjaz.app.ui.components.ApprovalStamp(approved, tasksVm::consumeApproved)
    }
}

private fun androidx.navigation.NavController.navigateTab(route: String) = navigate(route) {
    popUpTo(Routes.HOME) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
