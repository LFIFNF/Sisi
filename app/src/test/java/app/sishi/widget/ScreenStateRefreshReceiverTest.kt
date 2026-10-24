package app.sishi.widget

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenStateRefreshReceiverTest {
    @Test
    fun recognizesOnlyScreenOffAndUserPresent() {
        assertEquals("设备熄屏", ScreenStateRefreshReceiver.refreshReason(Intent.ACTION_SCREEN_OFF))
        assertEquals("用户解锁", ScreenStateRefreshReceiver.refreshReason(Intent.ACTION_USER_PRESENT))
        assertNull(ScreenStateRefreshReceiver.refreshReason(Intent.ACTION_SCREEN_ON))
        assertNull(ScreenStateRefreshReceiver.refreshReason("unrelated"))
        assertNull(ScreenStateRefreshReceiver.refreshReason(null))
    }
}
