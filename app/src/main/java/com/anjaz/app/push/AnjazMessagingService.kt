package com.anjaz.app.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AnjazMessagingService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        scope.launch { runCatching { DeviceTokens.store(token) } }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val kind = message.data["kind"].orEmpty()
        val n = message.notification
        Notifications.show(
            applicationContext, (message.messageId ?: kind).hashCode(), n?.title.orEmpty().ifEmpty { "إنجاز" }, n?.body.orEmpty(),
            high = kind == "sos", route = DeepLink.routeFor(kind, message.data["id"]),
        )
    }
}
