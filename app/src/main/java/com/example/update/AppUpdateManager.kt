package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ReleaseInfo(
  val tagName: String,
  val versionName: String,
  val versionCode: Int?,
  val releaseName: String,
  val releaseNotes: String,
  val apkDownloadUrl: String,
  val assetApiUrl: String,
  val assetName: String,
  val assetSizeBytes: Long,
  val htmlUrl: String,
)

sealed interface UpdateCheckResult {
  data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult

  data class UpToDate(val currentVersionName: String, val currentVersionCode: Int) : UpdateCheckResult

  data class Error(val message: String) : UpdateCheckResult
}

sealed interface UpdateUiState {
  data object Idle : UpdateUiState

  data object Checking : UpdateUiState

  data class UpToDate(val versionName: String, val versionCode: Int) : UpdateUiState

  data class Available(val release: ReleaseInfo) : UpdateUiState

  data class Downloading(
    val release: ReleaseInfo,
    val downloadedBytes: Long,
    val totalBytes: Long,
  ) : UpdateUiState {
    val progressFraction: Float?
      get() =
        if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        else null
  }

  data class ReadyToInstall(
    val release: ReleaseInfo,
    val apkFile: File,
    val needsPermission: Boolean,
  ) : UpdateUiState

  data class Error(
    val message: String,
    val failedRelease: ReleaseInfo? = null,
  ) : UpdateUiState
}

object AppUpdateManager {

  const val DEFAULT_RELEASES_API = "https://api.github.com/repos/Denrusn/TvCam/releases/latest"
  const val DEFAULT_UPDATE_MANIFEST_URL =
    "https://github.com/Denrusn/TvCam/releases/latest/download/update.json"
  const val DEFAULT_WEB_LATEST_URL = "https://github.com/Denrusn/TvCam/releases/latest"
  const val MIRROR_MODE_DIRECT = "direct"

  // Verified mainland-China reachable GitHub release proxies (tested against TvCam releases)
  val VERIFIED_GITHUB_MIRRORS: List<String> =
    listOf(
      "https://gh-proxy.org/",
      "https://ghfast.top/",
      "https://gh-proxy.com/",
    )

  private val VERSION_CODE_REGEX = Regex("""versionCode\s*[:=]\s*(\d+)""", RegexOption.IGNORE_CASE)

  internal fun buildCandidateMirrors(mirrorPrefix: String): List<String> {
    val clean = mirrorPrefix.trim()
    if (clean.equals(MIRROR_MODE_DIRECT, ignoreCase = true)) {
      return listOf("")
    }
    if (clean.isEmpty()) {
      return VERIFIED_GITHUB_MIRRORS + ""
    }
    val normalized = if (clean.endsWith("/")) clean else "$clean/"
    return (listOf(normalized) + VERIFIED_GITHUB_MIRRORS + "").distinct()
  }

  suspend fun checkForUpdate(
    apiUrl: String = DEFAULT_RELEASES_API,
    mirrorPrefix: String = "",
    githubToken: String = "",
    currentVersionCode: Int = BuildConfig.VERSION_CODE,
    currentVersionName: String = BuildConfig.VERSION_NAME,
  ): UpdateCheckResult =
    withContext(Dispatchers.IO) {
      val cleanToken = githubToken.trim()
      val candidateMirrors = buildCandidateMirrors(mirrorPrefix)

      // For public repos without a token, prefer update.json via verified mirrors + direct fallback
      // to bypass api.github.com 60 req/hr limit and domestic GitHub connectivity issues.
      if (cleanToken.isEmpty() && apiUrl == DEFAULT_RELEASES_API) {
        for (mirror in candidateMirrors) {
          val manifestResult = checkViaManifest(mirror, currentVersionName)
          if (manifestResult != null) {
            return@withContext evaluateRelease(manifestResult, currentVersionCode, currentVersionName)
          }
        }
      }

      val targetUrl = apiUrl.trim().ifBlank { DEFAULT_RELEASES_API }
      var conn: HttpURLConnection? = null
      try {
        conn =
          (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "LanCamTV/${currentVersionName}")
            if (cleanToken.isNotEmpty()) {
              setRequestProperty("Authorization", "Bearer $cleanToken")
            }
          }

        val code = conn.responseCode
        if (code in 200..299) {
          val bodyText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
          val release =
            parseReleaseJson(bodyText)
              ?: return@withContext UpdateCheckResult.Error("远端 Release 中未找到可安装的 APK 文件")
          return@withContext evaluateRelease(release, currentVersionCode, currentVersionName)
        }

        // Fallback to web redirect check across mirrors when GitHub API rate-limits (403/429)
        if (code == 403 || code == 429) {
          for (mirror in candidateMirrors) {
            val redirectRelease = checkViaWebRedirect(mirror, currentVersionName)
            if (redirectRelease != null) {
              return@withContext evaluateRelease(redirectRelease, currentVersionCode, currentVersionName)
            }
          }
        }

        if (code == 404) {
          return@withContext UpdateCheckResult.Error(
            "未检测到可用 Release（若 GitHub 仓库为私有，请将其设为公开或在设置/网页端配置访问令牌）"
          )
        }
        UpdateCheckResult.Error("检查更新失败 (HTTP $code)")
      } catch (e: Exception) {
        for (mirror in candidateMirrors) {
          val fallback = checkViaWebRedirect(mirror, currentVersionName)
          if (fallback != null) {
            return@withContext evaluateRelease(fallback, currentVersionCode, currentVersionName)
          }
        }
        UpdateCheckResult.Error("检查更新网络异常: ${e.message ?: "请检查网络连接"}")
      } finally {
        conn?.disconnect()
      }
    }

  suspend fun downloadApk(
    context: Context,
    release: ReleaseInfo,
    mirrorPrefix: String = "",
    githubToken: String = "",
    cancelled: AtomicBoolean = AtomicBoolean(false),
    onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
  ): Result<File> =
    withContext(Dispatchers.IO) {
      val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
      val tempFile = File(updatesDir, "LanCamTV-update.apk.tmp")
      val finalFile = File(updatesDir, "LanCamTV-update.apk")

      val cleanToken = githubToken.trim()
      val useApiAsset = cleanToken.isNotEmpty() && release.assetApiUrl.isNotBlank()
      val attempts =
        if (useApiAsset) {
          listOf(release.assetApiUrl to true)
        } else {
          buildCandidateMirrors(mirrorPrefix).map { mirror ->
            applyMirrorPrefix(release.apkDownloadUrl, mirror) to false
          }
        }

      var lastError: Throwable? = null
      for ((targetUrl, isApiAsset) in attempts) {
        if (cancelled.get()) {
          if (tempFile.exists()) tempFile.delete()
          return@withContext Result.failure(InterruptedException("已取消下载"))
        }

        val attemptResult =
          runCatching {
            if (tempFile.exists()) tempFile.delete()
            val conn = openDownloadConnection(targetUrl, isApiAsset, cleanToken)
            try {
              val code = conn.responseCode
              if (code !in 200..299) {
                throw IllegalStateException("下载安装包失败 (HTTP $code)")
              }
              val totalBytes =
                conn.contentLengthLong.takeIf { it > 0L } ?: release.assetSizeBytes.coerceAtLeast(0L)

              conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                  val buffer = ByteArray(16 * 1024)
                  var downloaded = 0L
                  var lastNotifyAt = 0L
                  while (true) {
                    coroutineContext.ensureActive()
                    if (cancelled.get()) {
                      throw InterruptedException("已取消下载")
                    }
                    val read = input.read(buffer)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    downloaded += read
                    val now = System.currentTimeMillis()
                    if (now - lastNotifyAt >= 120L || (totalBytes > 0L && downloaded >= totalBytes)) {
                      lastNotifyAt = now
                      onProgress(downloaded, totalBytes)
                    }
                  }
                  output.flush()
                }
              }
            } finally {
              conn.disconnect()
            }

            if (!tempFile.exists() || tempFile.length() < 1024L || !hasZipMagic(tempFile)) {
              tempFile.delete()
              throw IllegalStateException("下载的 APK 文件无效或损坏")
            }
            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
              tempFile.copyTo(finalFile, overwrite = true)
              tempFile.delete()
            }
            finalFile
          }

        if (attemptResult.isSuccess) {
          return@withContext attemptResult
        }
        if (tempFile.exists()) tempFile.delete()
        lastError = attemptResult.exceptionOrNull()
        if (cancelled.get() || lastError is InterruptedException) {
          return@withContext Result.failure(lastError ?: InterruptedException("已取消下载"))
        }
      }

      Result.failure(lastError ?: IllegalStateException("下载安装包失败，请检查网络连接"))
    }

  private fun evaluateRelease(
    release: ReleaseInfo,
    currentVersionCode: Int,
    currentVersionName: String,
  ): UpdateCheckResult {
    return if (isNewerVersion(release, currentVersionCode, currentVersionName)) {
      UpdateCheckResult.UpdateAvailable(release)
    } else {
      UpdateCheckResult.UpToDate(currentVersionName, currentVersionCode)
    }
  }

  private fun checkViaManifest(mirrorPrefix: String, currentVersionName: String): ReleaseInfo? {
    return runCatching {
      val url = applyMirrorPrefix(DEFAULT_UPDATE_MANIFEST_URL, mirrorPrefix)
      val conn = openSimpleGetConnection(url, currentVersionName)
      try {
        if (conn.responseCode in 200..299) {
          val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
          parseUpdateManifestJson(text)
        } else {
          null
        }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
  }

  private fun checkViaWebRedirect(mirrorPrefix: String, currentVersionName: String): ReleaseInfo? {
    return runCatching {
      val url = applyMirrorPrefix(DEFAULT_WEB_LATEST_URL, mirrorPrefix)
      val conn =
        (URL(url).openConnection() as HttpURLConnection).apply {
          instanceFollowRedirects = false
          connectTimeout = 10_000
          readTimeout = 10_000
          setRequestProperty("User-Agent", "LanCamTV/$currentVersionName")
        }
      try {
        val code = conn.responseCode
        val location = conn.getHeaderField("Location") ?: return null
        if (code !in listOf(301, 302, 303, 307, 308)) return null
        val tag = location.substringAfterLast("/tag/").substringBefore("?").trim()
        if (tag.isEmpty()) return null
        val versionName = tag.removePrefix("v").removePrefix("V").trim().ifEmpty { tag }
        val apkName = "LanCamTV-v$versionName.apk"
        ReleaseInfo(
          tagName = tag,
          versionName = versionName,
          versionCode = null,
          releaseName = "局域网监控 TV $tag",
          releaseNotes = "检测到新版本 $tag，点击立即更新下载安装。",
          apkDownloadUrl = "https://github.com/Denrusn/TvCam/releases/download/$tag/$apkName",
          assetApiUrl = "",
          assetName = apkName,
          assetSizeBytes = 0L,
          htmlUrl = "https://github.com/Denrusn/TvCam/releases/tag/$tag",
        )
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
  }

  private fun openSimpleGetConnection(
    urlStr: String,
    currentVersionName: String,
    redirectsLeft: Int = 5,
  ): HttpURLConnection {
    val conn =
      (URL(urlStr).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 5_000
        readTimeout = 7_000
        setRequestProperty("User-Agent", "LanCamTV/$currentVersionName")
      }
    val code = conn.responseCode
    if (code in listOf(301, 302, 303, 307, 308)) {
      val location = conn.getHeaderField("Location")
      conn.disconnect()
      if (location.isNullOrBlank() || redirectsLeft <= 0) {
        throw IllegalStateException("重定向失败")
      }
      return openSimpleGetConnection(location, currentVersionName, redirectsLeft - 1)
    }
    return conn
  }

  fun canInstallPackages(context: Context): Boolean {
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
      context.packageManager.canRequestPackageInstalls()
  }

  fun createUnknownSourcesIntent(context: Context): Intent {
    return Intent(
      Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
      Uri.parse("package:${context.packageName}"),
    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
  }

  fun createInstallIntent(context: Context, apkFile: File): Intent {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
    return Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }

  fun parseReleaseJson(jsonText: String): ReleaseInfo? {
    val json = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val tagName = json.optString("tag_name", "").trim()
    if (tagName.isEmpty()) return null

    val releaseName = json.optString("name", tagName).trim().ifEmpty { tagName }
    val rawBody = json.optString("body", "")
    val htmlUrl = json.optString("html_url", "")
    val versionName = tagName.removePrefix("v").removePrefix("V").trim().ifEmpty { tagName }
    val versionCode = VERSION_CODE_REGEX.find(rawBody)?.groupValues?.getOrNull(1)?.toIntOrNull()

    val cleanNotes =
      rawBody
        .lineSequence()
        .filterNot { it.trim().startsWith("<!--") && it.trim().endsWith("-->") }
        .joinToString("\n")
        .trim()

    val assets = json.optJSONArray("assets") ?: return null
    var picked: JSONObject? = null
    for (i in 0 until assets.length()) {
      val item = assets.optJSONObject(i) ?: continue
      val assetName = item.optString("name", "")
      if (assetName.endsWith(".apk", ignoreCase = true)) {
        picked = item
        break
      }
    }
    if (picked == null) return null

    val downloadUrl = picked.optString("browser_download_url", "").trim()
    val apiAssetUrl = picked.optString("url", "").trim()
    if (downloadUrl.isEmpty() && apiAssetUrl.isEmpty()) return null

    return ReleaseInfo(
      tagName = tagName,
      versionName = versionName,
      versionCode = versionCode,
      releaseName = releaseName,
      releaseNotes = cleanNotes.ifEmpty { "常规功能优化与问题修复" },
      apkDownloadUrl = downloadUrl,
      assetApiUrl = apiAssetUrl,
      assetName = picked.optString("name", "update.apk"),
      assetSizeBytes = picked.optLong("size", 0L),
      htmlUrl = htmlUrl,
    )
  }

  fun parseUpdateManifestJson(jsonText: String): ReleaseInfo? {
    val json = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val tagName = json.optString("tagName", "").trim()
    val downloadUrl = json.optString("apkDownloadUrl", "").trim()
    if (tagName.isEmpty() || downloadUrl.isEmpty()) return null
    val versionName =
      json.optString("versionName", "").trim().ifEmpty {
        tagName.removePrefix("v").removePrefix("V").trim()
      }
    val versionCode = if (json.has("versionCode")) json.optInt("versionCode", -1).takeIf { it > 0 } else null
    return ReleaseInfo(
      tagName = tagName,
      versionName = versionName,
      versionCode = versionCode,
      releaseName = json.optString("releaseName", tagName).trim().ifEmpty { tagName },
      releaseNotes = json.optString("releaseNotes", "").trim().ifEmpty { "常规功能优化与问题修复" },
      apkDownloadUrl = downloadUrl,
      assetApiUrl = "",
      assetName = json.optString("assetName", "update.apk"),
      assetSizeBytes = json.optLong("assetSizeBytes", 0L),
      htmlUrl = json.optString("htmlUrl", ""),
    )
  }

  fun isNewerVersion(
    remote: ReleaseInfo,
    currentVersionCode: Int,
    currentVersionName: String,
  ): Boolean {
    if (remote.versionCode != null) {
      return remote.versionCode > currentVersionCode
    }
    return compareSemVer(remote.versionName, currentVersionName) > 0
  }

  internal fun compareSemVer(a: String, b: String): Int {
    val partsA = parseNumericParts(a)
    val partsB = parseNumericParts(b)
    val maxLen = maxOf(partsA.size, partsB.size)
    for (i in 0 until maxLen) {
      val va = partsA.getOrElse(i) { 0 }
      val vb = partsB.getOrElse(i) { 0 }
      if (va != vb) return va.compareTo(vb)
    }
    return 0
  }

  private fun parseNumericParts(version: String): List<Int> {
    val cleaned = version.trim().removePrefix("v").removePrefix("V")
    return cleaned.split(".", "-", "_").mapNotNull { seg ->
      seg.takeWhile { it.isDigit() }.toIntOrNull()
    }
  }

  private fun applyMirrorPrefix(url: String, mirrorPrefix: String): String {
    val prefix = mirrorPrefix.trim()
    if (prefix.isEmpty()) return url
    val normalized = if (prefix.endsWith("/")) prefix else "$prefix/"
    return "$normalized$url"
  }

  private fun openDownloadConnection(
    urlStr: String,
    useGithubApiAccept: Boolean,
    token: String,
    redirectsLeft: Int = 5,
  ): HttpURLConnection {
    val conn =
      (URL(urlStr).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", "LanCamTV/${BuildConfig.VERSION_NAME}")
        if (useGithubApiAccept) {
          setRequestProperty("Accept", "application/octet-stream")
          if (token.isNotEmpty()) {
            setRequestProperty("Authorization", "Bearer $token")
          }
        }
      }

    val code = conn.responseCode
    if (code in listOf(301, 302, 303, 307, 308)) {
      val location = conn.getHeaderField("Location")
      conn.disconnect()
      if (location.isNullOrBlank() || redirectsLeft <= 0) {
        throw IllegalStateException("下载重定向失败")
      }
      // Do not forward GitHub Authorization header to pre-signed CDN locations
      return openDownloadConnection(
        urlStr = location,
        useGithubApiAccept = false,
        token = "",
        redirectsLeft = redirectsLeft - 1,
      )
    }
    return conn
  }

  private fun hasZipMagic(file: File): Boolean {
    return runCatching {
      file.inputStream().use { ins ->
        val header = ByteArray(2)
        ins.read(header) == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
      }
    }.getOrDefault(false)
  }
}
