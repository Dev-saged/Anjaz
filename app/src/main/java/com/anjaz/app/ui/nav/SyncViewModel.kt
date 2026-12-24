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
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@HiltViewModel
class SyncViewModel @Inject constructor(
    private val engine: SyncEngine,
    private val scheduler: SyncScheduler,
    private val tokens: com.anjaz.app.push.DeviceTokens,
    private val auth: com.anjaz.app.cloud.AuthRepository,
) : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var jobs: List<Job> = emptyList()
    private var current: Profile? = null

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
