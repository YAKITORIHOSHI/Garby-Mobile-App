package com.thesis.garby.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import org.json.JSONObject

/** The app's one published release (AGENTS.md: exactly one release with one APK). */
data class AppRelease(val versionCode: Int?, val apkUrl: String, val sha256: String)

private const val REPOSITORY = "YAKITORIHOSHI/Garby-Mobile-App"
private const val MAX_APK_BYTES = 100L * 1024 * 1024
private val versionInNotes = Regex("""version\s*code\D{0,6}(\d{1,9})""", RegexOption.IGNORE_CASE)
private val sha256Digest = Regex("^sha256:([0-9a-f]{64})$")

/** Null for a release this phone could not check after downloading it. */
fun releaseFrom(notes: String, apkUrl: String, digest: String?): AppRelease? {
    if (!apkUrl.startsWith("https://github.com/$REPOSITORY/releases/download/")) return null
    val sha256 = sha256Digest.find(digest.orEmpty())?.groupValues?.get(1) ?: return null
    return AppRelease(versionInNotes.find(notes)?.groupValues?.get(1)?.toIntOrNull(), apkUrl, sha256)
}

/** The same number with another file is a rebuilt release. Without a number only the file can tell. */
fun isUpdate(release: AppRelease, installedCode: Int, installedSha256: String): Boolean =
    release.sha256 != installedSha256 && (release.versionCode ?: Int.MAX_VALUE) >= installedCode

fun sha256(input: InputStream): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        digest.update(buffer, 0, read)
    }
    return digest.digest().toHex()
}

private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

/** Writes the download to [target] only when it is the published file; anything else is deleted. */
fun saveVerified(input: InputStream, length: Long, sha256: String, target: File, onPercent: (Int) -> Unit) {
    val digest = MessageDigest.getInstance("SHA-256")
    val part = File(target.parentFile, target.name + ".part")
    target.delete()
    try {
        part.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            var written = 0L
            var shown = -1
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                written += read
                if (written > MAX_APK_BYTES) throw IOException("The download is too large")
                digest.update(buffer, 0, read)
                out.write(buffer, 0, read)
                val percent = if (length > 0) (written * 100 / length).coerceAtMost(100).toInt() else 0
                if (percent != shown) onPercent(percent.also { shown = it })
            }
        }
        if (digest.digest().toHex() != sha256) throw IOException("The download is not the published file")
        if (!part.renameTo(target)) throw IOException("The download could not be saved")
    } finally {
        part.delete()
    }
}

private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 4_000
    readTimeout = 10_000
}

/** Asks GitHub for the published release. Blocking. */
internal fun fetchRelease(): AppRelease? {
    val connection = open("https://api.github.com/repos/$REPOSITORY/releases/latest")
    try {
        if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("GitHub answered ${connection.responseCode}")
        val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val apk = release.getJSONArray("assets").getJSONObject(0)
        return releaseFrom(release.optString("body"), apk.getString("browser_download_url"), apk.optString("digest"))
    } finally {
        connection.disconnect()
    }
}

/** Blocking. */
internal fun download(release: AppRelease, target: File, onPercent: (Int) -> Unit) {
    val connection = open(release.apkUrl)
    try {
        if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("The download answered ${connection.responseCode}")
        connection.inputStream.use { saveVerified(it, connection.contentLengthLong, release.sha256, target, onPercent) }
    } finally {
        connection.disconnect()
    }
}

/** The installer's folder: emptied as soon as the update is installed, and when none is needed. */
internal fun updateFolder(context: Context): File = File(context.cacheDir, "update")

internal fun installedSha256(context: Context): String =
    File(context.applicationInfo.sourceDir).inputStream().use(::sha256)

internal fun installedCode(context: Context): Int =
    PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0)).toInt()

internal enum class ApkCheck { Installable, Older, OtherSigner, NotThisApp }

/** What Android's installer would only answer with "App not installed". */
internal fun checkApk(context: Context, apk: File): ApkCheck {
    val packages = context.packageManager
    @Suppress("DEPRECATION")  // GET_SIGNING_CERTIFICATES needs Android 9
    val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES
        else PackageManager.GET_SIGNATURES
    val candidate = packages.getPackageArchiveInfo(apk.path, flag) ?: return ApkCheck.NotThisApp
    return when {
        candidate.packageName != context.packageName -> ApkCheck.NotThisApp
        PackageInfoCompat.getLongVersionCode(candidate) < installedCode(context) -> ApkCheck.Older
        signers(candidate) != signers(packages.getPackageInfo(context.packageName, flag)) -> ApkCheck.OtherSigner
        else -> ApkCheck.Installable
    }
}

private fun signers(info: PackageInfo): Set<String> {
    @Suppress("DEPRECATION")
    val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.signingInfo?.apkContentsSigners else info.signatures
    return signatures.orEmpty().map { it.toCharsString() }.toSet()
}

/**
 * Android's own installer. It asks the person to confirm, and once for the permission to install.
 * It gets its own window: a phone can leave "Installing…" standing for an hour, and over GARBY nobody
 * could reach STOP. Opening it again replaces the one that stands.
 */
internal fun installIntent(context: Context, apk: File): Intent =
    Intent(Intent.ACTION_VIEW)
        .setDataAndType(FileProvider.getUriForFile(context, "${context.packageName}.update", apk),
            "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
