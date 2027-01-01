package com.eclipsevault.lkrmvr

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.datastore.preferences.core.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject

const val repo = "solah438-hub/Converter"
data class Release(val tag: String, val notes: String, val url: String, val size: Long, val digest: String)

fun latest(body: String, current: String): Release? {
    val json = JSONObject(body)
    require(!json.getBoolean("draft") && !json.getBoolean("prerelease"))
    val tag = json.getString("tag_name")
    require(tag.matches(Regex("v?[0-9]+[.][0-9]+[.][0-9]+")))
    fun version(s: String) = s.removePrefix("v").split('.').map { it.toInt() }
    val diff = version(tag).zip(version(current)).firstOrNull { it.first != it.second } ?: return null
    if (diff.first < diff.second) return null
    val assets = json.getJSONArray("assets")
    val asset = (0 until assets.length()).map { assets.getJSONObject(it) }
        .single { it.getString("name").endsWith(".apk") }
    val url = asset.getString("browser_download_url")
    require(url.startsWith("https://github.com/$repo/releases/download/$tag/"))
    val size = asset.getLong("size")
    require(size in 1..150_000_000L)
    return Release(tag, json.optString("body").take(1500), url, size, asset.optString("digest"))
}

@Suppress("DEPRECATION")
private fun Context.fetch(release: Release, progress: (Float) -> Unit) {
    val file = File(cacheDir, "updates/converter.apk")
    file.parentFile!!.mkdirs()
    val sha = MessageDigest.getInstance("SHA-256")
    request(release.url).use { response ->
        check(response.isSuccessful)
        val input = response.body!!.byteStream()
        file.outputStream().use { out ->
            val buffer = ByteArray(65536)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                check(total <= release.size)
                sha.update(buffer, 0, count)
                out.write(buffer, 0, count)
                progress(total.toFloat() / release.size)
            }
            check(total == release.size)
        }
    }
    if (release.digest.startsWith("sha256:"))
        check(release.digest == "sha256:" + sha.digest().joinToString("") { "%02x".format(it) })
    val flags = PackageManager.GET_SIGNATURES
    val apk = checkNotNull(packageManager.getPackageArchiveInfo(file.path, flags))
    val installed = packageManager.getPackageInfo(packageName, flags)
    check(apk.packageName == packageName && apk.versionName == release.tag.removePrefix("v"))
    check(PackageInfoCompat.getLongVersionCode(apk) > PackageInfoCompat.getLongVersionCode(installed))
    check(!apk.signatures.isNullOrEmpty() && apk.signatures.contentEquals(installed.signatures))
}

enum class Stage { Checking, Current, Available, Downloading, Ready, Error }

class ConverterModel(private val app: Application) : AndroidViewModel(app) {
    val prefs = app.store.data.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val busy = MutableStateFlow(false)
    val stage = MutableStateFlow(Stage.Checking)
    val progress = MutableStateFlow(0f)
    var release: Release? = null
        private set

    init {
        viewModelScope.launch { app.schedule(app.store.data.first()[daily] != false) }
        refresh()
        checkUpdates()
    }

    fun <T> save(key: Preferences.Key<T>, value: T) {
        viewModelScope.launch {
            app.store.edit { it[key] = value }
            if (key == daily) app.schedule(value == true)
        }
    }

    fun refresh() {
        if (!busy.compareAndSet(false, true)) return
        viewModelScope.launch {
            try { app.refreshRate() } catch (_: java.io.IOException) {}
            finally { busy.value = false }
        }
    }

    fun checkUpdates() {
        stage.value = Stage.Checking
        viewModelScope.launch {
            try {
                release = withContext(Dispatchers.IO) {
                    latest(readJson("https://api.github.com/repos/$repo/releases/latest"), BuildConfig.VERSION_NAME)
                }
                stage.value = if (release == null) Stage.Current else Stage.Available
            } catch (e: Exception) { stage.value = Stage.Error }
        }
    }

    fun download() {
        val item = release ?: return
        progress.value = 0f
        stage.value = Stage.Downloading
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { app.fetch(item) { progress.value = it } }
                stage.value = Stage.Ready
            } catch (e: Exception) { stage.value = Stage.Error }
        }
    }

    fun install(context: Context) {
        try {
            if (!app.packageManager.canRequestPackageInstalls()) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.packageName)))
                return
            }
            val file = File(app.cacheDir, "updates/converter.apk")
            check(file.isFile)
            val uri = FileProvider.getUriForFile(app, app.packageName + ".updates", file)
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: Exception) { stage.value = Stage.Error }
    }
}
