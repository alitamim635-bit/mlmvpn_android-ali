package com.v2ray.ang

import android.content.Context
import com.v2ray.ang.core.CoreConfigManager
import com.v2ray.ang.core.CoreNativeManager
import com.v2ray.ang.core.LauncherManager
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.extension.isNotNullEmpty
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.handler.SpeedtestManager
import com.v2ray.ang.service.RealPingExecutionLimiter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object AutoConnectManager {
    private const val WAVE_SIZE = 20
    private const val MAX_WAVES = 3
    private const val MAX_PING_MS = 3000L
    private const val GOOD_SCORE_MS = 250L
    private const val NON_REALITY_PENALTY_MS = 150L
    private const val SUB_URL =
        "https://raw.githubusercontent.com/alitamim635-bit/mlmvpn_android-ali/master/configs/sub.txt"
    private val limiter = Semaphore(5)

    @Volatile
    var isConnected = false

    var onLog: ((String) -> Unit)? = null
    private fun log(s: String) {
        onLog?.invoke(s)
    }

    suspend fun connectBest(context: Context): Boolean {
        val appContext = context.applicationContext
        val best = withContext(Dispatchers.IO) { findBest(appContext) }
        if (best == null) {
            isConnected = false
            return false
        }
        withContext(Dispatchers.Main) {
            LauncherManager.startService(context, best.first)
        }
        isConnected = true
        log("متصل (پینگ ${best.second}ms)")
        return true
    }

    fun disconnect(context: Context) {
        LauncherManager.stopService(context)
        isConnected = false
    }

    private fun updateSubscription(): Boolean {
        return try {
            val conn = URL(SUB_URL).openConnection() as HttpURLConnection
            conn.connectTimeout = 10000
            conn.readTimeout = 15000
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            if (text.isBlank()) {
                false
            } else {
                AngConfigManager.importBatchConfig(text, "", false)
                true
            }
        } catch (e: Throwable) {
            false
        }
    }

    private fun score(guid: String, ping: Long): Long {
        val isReality = try {
            MmkvManager.decodeServerConfig(guid)?.security == "reality"
        } catch (e: Throwable) {
            false
        }
        return if (isReality) ping else ping + NON_REALITY_PENALTY_MS
    }

    private suspend fun findBest(context: Context): Pair<String, Long>? {
        try {
            CoreNativeManager.initCoreEnv(context)
        } catch (_: Throwable) {
        }

        log("در حال دریافت کانفیگ‌ها ...")
        if (updateSubscription()) {
            log("کانفیگ‌ها آپدیت شد")
        } else {
            log("دریافت کانفیگ ناموفق بود (فیلترشکن را چک کن)")
        }

        val guids = MmkvManager.decodeAllServerList()
        if (guids.isEmpty()) {
            log("هیچ کانفیگی موجود نیست")
            return null
        }

        val waves = guids.shuffled().chunked(WAVE_SIZE).take(MAX_WAVES)
        var best: Pair<String, Long>? = null
        var bestScore = Long.MAX_VALUE

        for ((i, wave) in waves.withIndex()) {
            log("تست موج ${i + 1} روی ${wave.size} سرور ...")

            val results = coroutineScope {
                wave.map { guid ->
                    async { guid to testServer(context, guid) }
                }.awaitAll()
            }

            for (r in results) {
                if (r.second in 1..MAX_PING_MS) {
                    val s = score(r.first, r.second)
                    if (s < bestScore) {
                        bestScore = s
                        best = r
                    }
                }
            }
            if (best != null && bestScore < GOOD_SCORE_MS) break
        }

        if (best == null) log("هیچ سرور سالمی پیدا نشد")
        return best
    }

    private suspend fun testServer(context: Context, guid: String): Long =
        limiter.withPermit {
            try {
                val config = MmkvManager.decodeServerConfig(guid) ?: return@withPermit -1L

                if (!config.configType.isComplexType()
                    && config.configType != EConfigType.HYSTERIA2
                    && config.configType != EConfigType.WIREGUARD
                    && config.alpn?.startsWith("h3") != true
                    && config.server.isNotNullEmpty()
                    && config.serverPort?.toIntOrNull() != null
                ) {
                    val tcpTime = SpeedtestManager.socketConnectTime(
                        config.server.orEmpty(),
                        config.serverPort.orEmpty().toInt(),
                        1000
                    )
                    if (tcpTime <= -1L) return@withPermit -1L
                }

                val configResult = CoreConfigManager.getV2rayConfig4Speedtest(context, guid)
                if (!configResult.status) return@withPermit -1L

                RealPingExecutionLimiter.run(config.configType) {
                    val url = SettingsManager.getDelayTestUrl()
                    val p1 = CoreNativeManager.measureOutboundDelay(configResult.content, url)
                    if (p1 <= 0L) {
                        p1
                    } else {
                        val p2 = CoreNativeManager.measureOutboundDelay(configResult.content, url)
                        if (p2 <= 0L) -1L else maxOf(p1, p2)
                    }
                }
            } catch (e: Throwable) {
                -1L
            }
        }
}
