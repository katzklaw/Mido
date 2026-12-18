package app.mido.google

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/** The SHA-1 fingerprint of the key this copy of Mido is signed with, which Google Cloud Console asks for. */
object SigningInfo {
    fun sha1(context: Context): String? = runCatching {
        val pm = context.packageManager
        val bytes = if (Build.VERSION.SDK_INT >= 28) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signers = info.signingInfo ?: return null
            (if (signers.hasMultipleSigners()) signers.apkContentsSigners else signers.signingCertificateHistory).first().toByteArray()
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures!!.first().toByteArray()
        }
        MessageDigest.getInstance("SHA-1").digest(bytes).joinToString(":") { "%02X".format(it) }
    }.getOrNull()
}
