package com.v2ray.ang

import android.app.Activity
import android.net.VpnService
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ConnectActivity : AppCompatActivity() {
    private lateinit var tvStatus: TextView
    private lateinit var tvLog: TextView
    private val lines = ArrayDeque<String>()
    private var job: Job? = null

    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (it.resultCode == Activity.RESULT_OK) startAuto()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_connect)
        tvStatus = findViewById(R.id.tvStatus)
        tvLog = findViewById(R.id.tvLog)

        tvStatus.text = if (AutoConnectManager.isConnected) "متصل" else "قطع"
        AutoConnectManager.onLog = { msg -> runOnUiThread { addLog(msg) } }

        findViewById<ImageView>(R.id.btnConnect).setOnClickListener {
            if (job?.isActive == true) {
                job?.cancel()
                tvStatus.text = "قطع"
                addLog("متوقف شد")
            } else if (AutoConnectManager.isConnected) {
                AutoConnectManager.disconnect(this)
                tvStatus.text = "قطع"
                addLog("اتصال قطع شد")
            } else {
                val intent = VpnService.prepare(this)
                if (intent == null) startAuto() else vpnPermission.launch(intent)
            }
        }
    }

    override fun onDestroy() {
        AutoConnectManager.onLog = null
        super.onDestroy()
    }

    private fun startAuto() {
        tvStatus.text = "در حال اتصال ..."
        job = lifecycleScope.launch {
            val ok = AutoConnectManager.connectBest(this@ConnectActivity)
            tvStatus.text = if (ok) "متصل" else "قطع"
        }
    }

    private fun addLog(msg: String) {
        lines.addLast(msg)
        if (lines.size > 4) lines.removeFirst()
        tvLog.text = lines.joinToString("\n")
    }
}
