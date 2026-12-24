package com.anjaz.app.push

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow

object DeepLink {
    val pending = MutableStateFlow<String?>(null)

    fun routeFor(kind: String?, id: String?): String? = when (kind) {
        "sos" -> "sos"
        "chat" -> id?.let { "room/$it" }
        "task" -> id?.let { "task/$it" } ?: "tasks"
        "report" -> "reports"
        "call" -> id?.let { "call/$it" }
        else -> null
    }

    /** إشعار عرضه التطبيق يحمل route، وإشعار عرضه النظام في الخلفية يحمل kind وid. */
    fun from(intent: Intent?): String? =
        intent?.getStringExtra("route") ?: routeFor(intent?.getStringExtra("kind"), intent?.getStringExtra("id"))
}
