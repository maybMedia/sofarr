package dev.sofarr.tv.preview

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import java.io.File
import java.security.MessageDigest

/** Shell-invoked update check: emits a hash only, never configuration values or credentials. */
class SettingsCheckInstrumentation : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }
    override fun onStart() {
        val result = Bundle()
        try {
            val file = File(targetContext.applicationInfo.dataDir, "shared_prefs/servers.xml")
            val hash = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
                .joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
            result.putString("settingsSha256", hash)
            finish(Activity.RESULT_OK, result)
        } catch (_: Exception) {
            result.putString("error", "Unable to verify the encrypted settings file")
            finish(Activity.RESULT_CANCELED, result)
        }
    }
}
