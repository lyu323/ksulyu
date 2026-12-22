package me.weishu.kernelsu.ui.screen.home

import android.content.Context
import android.content.pm.PackageManager
import java.security.MessageDigest
import androidx.compose.runtime.Immutable
import androidx.core.content.pm.PackageInfoCompat

@Immutable
data class ManagerVersion(
    val versionName: String,
    val versionCode: Long
)

@Immutable
data class SystemInfo(
    val kernelVersion: String,
    val managerVersion: String,
    val deviceModel: String,
    val fingerprint: String,
    val selinuxStatus: String,
    val seccompStatus: Int,
    val signingCertSha256: String = "",
)

/** v2 签名证书 DER 的 SHA-256，与内核 EXPECTED_HASH 口径一致。 */
fun getSigningCertSha256(context: Context): String = runCatching {
    val pi = context.packageManager.getPackageInfo(
        context.packageName, PackageManager.GET_SIGNING_CERTIFICATES
    )
    val cert = pi.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray() ?: return ""
    MessageDigest.getInstance("SHA-256").digest(cert)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}.getOrDefault("")

fun getManagerVersion(context: Context): ManagerVersion {
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)!!
    val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
    return ManagerVersion(
        versionName = packageInfo.versionName!!,
        versionCode = versionCode
    )
}
