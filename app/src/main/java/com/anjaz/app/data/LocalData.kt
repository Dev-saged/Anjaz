package com.anjaz.app.data

import android.content.Context
import com.anjaz.app.data.db.AnjazDatabase
import com.anjaz.app.update.AppFolder
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** البيانات المحلية ملك مستخدم واحد: تُمسح حين يدخل شخص آخر على الهاتف نفسه. */
@Singleton
class LocalData @Inject constructor(@ApplicationContext private val context: Context, private val db: AnjazDatabase) {
    suspend fun wipe() = withContext(Dispatchers.IO) {
        db.clearAllTables()
        File(AppFolder.root(context), "media").deleteRecursively()
        ChatSeen.clear(context)
    }

    suspend fun unsynced(): Int = db.outbox().observeUnsynced().first()
}
