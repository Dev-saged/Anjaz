package com.anjaz.app

import androidx.test.core.app.ApplicationProvider
import com.anjaz.app.data.ChatSeen
import com.anjaz.app.data.LocalData
import com.anjaz.app.data.SessionStore
import com.anjaz.app.push.DeepLink
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class SharedPhoneTest {
    @Test fun ownerIsRememberedAfterSignOutAndWipeClearsEverything() = runBlocking {
        val w = World(World.staff)
        val store = SessionStore(ApplicationProvider.getApplicationContext())
        store.clear()
        assertNull(store.profile.first())
        assertEquals("u4", store.lastUid())
        LocalData(w.ctx, w.db).wipe()
        assertEquals(0, w.db.tasks().countAll())
        assertTrue(w.db.chat().allMessages().isEmpty())
        w.db.close()
    }

    @Test fun sessionUpdateNeverRevivesClosedOrOtherSession() = runBlocking {
        val store = SessionStore(ApplicationProvider.getApplicationContext())
        store.save(World.staff)
        store.update("other") { it.copy(displayName = "خطأ") }
        assertEquals(World.staff.displayName, store.profile.first()!!.displayName)
        store.clear()
        store.update(World.staff.uid) { it.copy(displayName = "خطأ") }
        assertNull(store.profile.first())
    }

    @Test fun pushOpensTheExactPlace() {
        assertEquals("task/t1", DeepLink.routeFor("task", "t1"))
        assertEquals("room/r", DeepLink.routeFor("chat", "r"))
        assertEquals("sos", DeepLink.routeFor("sos", "x"))
        assertNull(DeepLink.routeFor("other", "x"))
    }

    @Test fun unreadIgnoresHistoryBeforeInstall() {
        val seen = mapOf("_since" to 100L, "a" to 150L)
        assertFalse(ChatSeen.unread(seen, "b", 90L))
        assertTrue(ChatSeen.unread(seen, "b", 120L))
        assertFalse(ChatSeen.unread(seen, "a", 150L))
        assertFalse(ChatSeen.unread(emptyMap(), "a", 150L))
    }
}
