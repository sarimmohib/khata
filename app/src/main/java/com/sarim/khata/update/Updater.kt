package com.sarim.khata.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.google.gson.annotations.SerializedName
import java.io.File

/** What the GitHub releases API returns, reduced to what the app needs. */
data class ReleaseInfo(
    @SerializedName("tag_name") val tagName: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("body") val body: String = "",
    @SerializedName("published_at") val publishedAt: String = "",
    @SerializedName("assets") val assets: List<ReleaseAsset> = emptyList(),
    @SerializedName("prerelease") val prerelease: Boolean = false,
    @SerializedName("draft") val draft: Boolean = false,
) {
    /** `v0.1.0` and `v0.1.1` compare as 0.1.0 and 0.1.1. */
    val version: String get() = tagName.removePrefix("v").removePrefix("V").trim()

    /** The APK asset, if there is one. */
    val apk: ReleaseAsset? get() = assets.firstOrNull { it.name.endsWith(".apk") }

    /** True when this release is newer than the running build. */
    fun isNewerThan(current: String): Boolean = compareVersions(version, current) > 0
}

data class ReleaseAsset(
    @SerializedName("name") val name: String = "",
    @SerializedName("browser_download_url") val downloadUrl: String = "",
    @SerializedName("size") val size: Long = 0L,
)

/**
 * Compares two dotted version strings.
 *
 * Returns a positive number when [a] is newer than [b], negative when older, zero
 * when equal. Missing parts count as zero, so `1.2` and `1.2.0` are the same.
 */
fun compareVersions(a: String, b: String): Int {
    val left = a.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    val right = b.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    val size = maxOf(left.size, right.size)
    for (i in 0 until size) {
        val l = left.getOrElse(i) { 0 }
        val r = right.getOrElse(i) { 0 }
        if (l != r) return l.compareTo(r)
    }
    return 0
}

/**
 * The update checker.
 *
 * Khata has no INTERNET permission at all, which is the point — so this cannot
 * fetch a release itself. Instead the app asks the system to open the releases page
 * in the browser, and the user downloads the APK there.
 *
 * That keeps the app's promise intact: nothing on the device can reach the network
 * on its own, and no update is ever installed without the user choosing it.
 */
object Updater {

    const val RELEASES_URL = "https://github.com/sarimmohib/khata/releases"
    const val LATEST_URL = "https://github.com/sarimmohib/khata/releases/latest"

    /** Opens the releases page in the browser. */
    fun openReleases(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(LATEST_URL)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /**
     * Hands a downloaded APK to the package installer.
     *
     * Android 8 and above need the "install unknown apps" permission for this
     * source; the system prompts for it.
     */
    fun install(context: Context, apk: File) {
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        } else {
            Uri.fromFile(apk)
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /**
     * Whether this app may install packages without asking each time.
     *
     * `canRequestPackageInstalls` throws if the manifest does not declare
     * REQUEST_INSTALL_PACKAGES, so the call is guarded rather than assumed.
     */
    fun canInstall(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }

    /** Opens the system page where the user grants the install permission. */
    fun openInstallSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val intent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
