package com.anjaz.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** آخر وقت فُتحت فيه كل محادثة على هذا الهاتف؛ منه تُحسب علامة «جديد». */
object ChatSeen {
    private const val FILE = "chat_seen"
    private const val SINCE = "_since"
    private val _seen = MutableStateFlow<Map<String, Long>>(emptyMap())
    val seen: StateFlow<Map<String, Long>> = _seen
    private var loaded = false

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(ctx: Context, now: Long) {
        if (loaded) return
        loaded = true
        val p = prefs(ctx)
        if (!p.contains(SINCE)) p.edit().putLong(SINCE, now).apply()
        _seen.value = p.all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap()
    }

    fun mark(ctx: Context, roomId: String, at: Long) {
        if ((_seen.value[roomId] ?: 0L) >= at) return
        prefs(ctx).edit().putLong(roomId, at).apply()
        _seen.value = _seen.value + (roomId to at)
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().clear().commit()
        loaded = false
        load(ctx, System.currentTimeMillis())
    }

    /** ما قبل تثبيت الميزة لا يُعدّ جديداً حتى لا تظهر كل المحادثات القديمة غير مقروءة. */
    fun unread(seen: Map<String, Long>, roomId: String, lastAt: Long): Boolean = lastAt > maxOf(seen[roomId] ?: 0L, seen[SINCE] ?: Long.MAX_VALUE)
}
