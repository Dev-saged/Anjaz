package com.anjaz.app.ui.nav

import androidx.lifecycle.ViewModel
import com.anjaz.app.domain.Profile
import com.anjaz.app.sync.SyncEngine
import com.anjaz.app.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@HiltViewModel
class SyncViewModel @Inject constructor(
    private val engine: SyncEngine,
    private val scheduler: SyncScheduler,
    private val tokens: com.anjaz.app.push.DeviceTokens,
    private val auth: com.anjaz.app.cloud.AuthRepository,
    chat: com.anjaz.app.data.ChatRepository,
) : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var jobs: List<Job> = emptyList()
    private var current: Profile? = null

    val unreadRooms: StateFlow<Int> = combine(chat.rooms(), com.anjaz.app.data.ChatSeen.seen) { rooms, seen ->
        rooms.count { it.lastMessage.isNotEmpty() && com.anjaz.app.data.ChatSeen.unread(seen, it.id, it.lastAt) }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), 0)

    init {
        scope.launch { engine.resync.drop(1).collect { current?.let { relisten(it) } } }
        scope.launch { engine.revoked.filterNotNull().collect { uid -> if (uid == current?.uid) auth.signOut("أوقفت الإدارة هذا الحساب. تواصل مع مديرك.") } }
    }

    @Synchronized
    private fun relisten(profile: Profile) {
        jobs.forEach { it.cancel() }
        current = profile
        jobs = engine.listen(scope, profile)
    }

    fun start(profile: Profile) {
        relisten(profile)
        scheduler.schedulePeriodic()
        scheduler.scheduleCleanup()
        scheduler.kick()
        scope.launch { tokens.register() }
    }

    override fun onCleared() { scope.cancel() }
}
