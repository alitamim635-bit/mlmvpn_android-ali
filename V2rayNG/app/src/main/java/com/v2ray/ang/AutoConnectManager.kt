package com.v2ray.ang

import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

object AutoConnectManager {
    private const val WAVE_SIZE = 20
    private const val MAX_PING_MS = 3000L
    private val limiter = Semaphore(5)

    var onLog: ((String) -> Unit)? = null
    private fun log(s: String) { onLog?.invoke(s) }

    suspend fun connectBest(context: Context): Boolean =
        withContext(Dispatchers.IO) {
            val guids = MmkvManager.decodeServerList()
            if (guids.isEmpty()) {
                log("هیچ کانفیگی موجود نیست")
                return@withContext false
            }

            val waves = guids.shuffled().chunked(WAVE_SIZE)
            for ((i, wave) in waves.withIndex()) {
                log("شروع تست سرعت روی ${wave.size} سرور ...")

                val results = coroutineScope {
                    wave.map { guid ->
                        async { guid to testServer(context, guid) }
                    }.awaitAll()
                }

                val best = results
                    .filter { it.second in 1..MAX_PING_MS }
                    .minByOrNull { it.second }

                if (best != null) {
                    MmkvManager.setSelectServer(best.first)
                    V2RayServiceManager.startVService(context, best.first)
                    log("متصل (پینگ ${best.second}ms)")
                    return@withContext true
                }
                log("موج ${i + 1}: هیچ سروری از تست عبور نکرد")
            }
            log("هیچ سرور سالمی پیدا نشد")
            false
        }

    private suspend fun testServer(context: Context, guid: String): Long =
        limiter.withPermit {
            try {
                val config = V2rayConfigManager.getV2rayConfig(context, guid).content
                SpeedtestUtil.realPing(config)
            } catch (e: Exception) {
                -1L
            }
        }
}
