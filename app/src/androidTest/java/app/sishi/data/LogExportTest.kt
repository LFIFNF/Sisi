package app.sishi.data

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.log.AppLog
import org.junit.Assert.*
import org.junit.Test

class LogExportTest {
    @Test fun shareIntentExposesReadableTextWithInstalledVersion() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val intent = requireNotNull(AppLog.buildShareIntent(context))
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("text/plain", intent.type)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        @Suppress("DEPRECATION")
        val uri = requireNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        val header = requireNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use {
            List(3) { _ -> it.readLine() }
        }
        assertEquals("四时日志", header[0])
        assertEquals("版本: ${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})", header[1])
        assertTrue(header[2].contains("(API ${Build.VERSION.SDK_INT})"))
    }
}
