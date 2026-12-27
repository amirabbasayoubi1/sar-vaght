package ir.sarvaght

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class PopupTest {
    private val app=RuntimeEnvironment.getApplication()
    private val manager=app.getSystemService(NotificationManager::class.java)!!
    @org.junit.After fun cleanup(){
        manager.cancelAll()
        Store(app).db.delete("records",null,null)
    }

    @Test fun senderAliasesAndRemoval() {
        val db=Store(app)
        db.saveSender("TestBank"," نمونه ")
        db.saveSender("TestBank","بانک دوم")
        assertEquals("بانک دوم",db.senderName("TestBank"))
        assertEquals(listOf("TestBank"),bankNames(db.get("prefs").s("bank")))
        db.receive("TestBank","برداشت ۸۰۰ ریال",now())
        db.removeSender("TestBank")
        db.receive("TestBank","برداشت ۹۰۰ ریال",now())
        assertEquals("TestBank",db.senderName("TestBank"))
        assertEquals(800L,db.pending().single().optLong("amount"))
    }

    @Test fun noAuthenticationAlerts(){
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        for(body in listOf("رمز پویا ۱۲۳۴","OTP 45678","کد تأیید ۱۲۳۴۵","Verification code 123456")){
            app.announce("بانک","Test",body,now())
        }
        assertTrue(manager.activeNotifications.isEmpty())
    }

    @Test fun notificationHidesMessage(){
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        app.announce("بانک","Test","برداشت ۱۰۰۰ ریال مانده ۹۰۰۰",now())
        val note=manager.activeNotifications.single().notification
        assertEquals("بانک",note.extras.getString(Notification.EXTRA_TITLE))
        assertFalse(note.extras.getString(Notification.EXTRA_TEXT).orEmpty().contains("مانده"))
        assertEquals(Notification.VISIBILITY_PRIVATE,note.visibility)
    }

    @Test fun deniedNotificationsDoNotCrash(){
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        app.announce("بانک","Test","برداشت ۱۰۰۰ ریال",now())
        assertTrue(manager.activeNotifications.isEmpty())
    }
}
