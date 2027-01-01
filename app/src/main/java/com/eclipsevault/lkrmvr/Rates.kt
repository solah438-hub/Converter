package com.eclipsevault.lkrmvr

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.*
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.*

val Context.store by preferencesDataStore("converter")
val themeKey = stringPreferencesKey("theme")
val decimals = intPreferencesKey("precision")
val keypadHaptics = booleanPreferencesKey("keypadHaptics")
val customKeypad = booleanPreferencesKey("customKeypad")
val selectOnReturn = booleanPreferencesKey("selectOnReturn")
val keyboard = booleanPreferencesKey("keyboard")
val daily = booleanPreferencesKey("daily")
val rate = stringPreferencesKey("rate")
val source = stringPreferencesKey("source")
val date = stringPreferencesKey("date")
val checked = longPreferencesKey("checked")
val failed = booleanPreferencesKey("failed")

val http = OkHttpClient.Builder().connectTimeout(6, TimeUnit.SECONDS)
    .readTimeout(12, TimeUnit.SECONDS).followSslRedirects(false).build()

fun request(url: String) = http.newCall(Request.Builder().url(url)
    .header("User-Agent", "LKRtoMVR/" + BuildConfig.VERSION_NAME).build()).execute()

fun readJson(url: String) = request(url).use {
    if (!it.isSuccessful) throw IOException()
    it.body!!.string()
}

private val lock = Mutex()
suspend fun Context.refreshRate() = withContext(Dispatchers.IO) {
    lock.withLock {
        val urls = listOf("https://api.frankfurter.dev/v2/rate/LKR/MVR", "https://open.er-api.com/v6/latest/LKR")
        for ((i, url) in urls.withIndex()) {
            ensureActive()
            val quote = try {
                parseQuote(readJson(url), i == 1, LocalDate.now(ZoneOffset.UTC))
            } catch (e: Exception) { continue }
            if (store.data.first()[date].orEmpty() > quote.date.toString()) continue
            store.edit {
                it[rate] = quote.rate.toPlainString()
                it[date] = quote.date.toString()
                it[source] = quote.source
                it[checked] = System.currentTimeMillis()
                it[failed] = false
            }
            return@withLock true
        }
        store.edit { it[failed] = true }
        false
    }
}

fun Context.schedule(enabled: Boolean) {
    val manager = WorkManager.getInstance(this)
    if (!enabled) manager.cancelUniqueWork("dailyRate")
    else manager.enqueueUniquePeriodicWork("dailyRate", ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<RateWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
}

class RateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        if (applicationContext.store.data.first()[daily] == false || applicationContext.refreshRate())
            Result.success() else Result.retry()
    } catch (e: IOException) { Result.retry() }
}
