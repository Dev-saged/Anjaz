package com.anjaz.app.core

import android.content.Context
import android.os.Build
import com.anjaz.app.BuildConfig
import java.io.File

/** آخر عطل يُحفظ على الهاتف فقط، ولا يخرج منه إلا إذا شاركه صاحبه. */
object CrashLog {
    private fun file(ctx: Context) = File(ctx.filesDir, "last_crash.txt")

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val next = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { file(app).writeText(DayMath.date(System.currentTimeMillis()) + " " + DayMath.time(System.currentTimeMillis()) + "\n" + e.stackTraceToString().take(12_000)) }
            next?.uncaughtException(t, e)
        }
    }

    fun report(ctx: Context): String = buildString {
        append("إنجاز v").append(BuildConfig.VERSION_NAME).append(" b").append(BuildConfig.BUILD_NUMBER).append('\n')
        append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(" · Android ").append(Build.VERSION.RELEASE).append('\n')
        append(runCatching { file(ctx).takeIf { it.exists() }?.readText() }.getOrNull() ?: "لا يوجد عطل مسجّل. صف المشكلة هنا:")
    }
}
