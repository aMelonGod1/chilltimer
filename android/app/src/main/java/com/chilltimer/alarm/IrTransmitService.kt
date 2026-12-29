package com.chilltimer.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.chilltimer.core.IrSignal
import com.chilltimer.data.ChillTimerRepository
import com.chilltimer.ir.IrBlasterController
import com.chilltimer.ir.TransmitResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class IrTransmitService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val label = intent?.getStringExtra(EXTRA_LABEL) ?: "AC Command"
        val frequencyHz = intent?.getIntExtra(EXTRA_FREQUENCY_HZ, 38_000) ?: 38_000
        val patternUs = intent?.getIntArrayExtra(EXTRA_PATTERN_US) ?: IntArray(0)
        val repeatCount = intent?.getIntExtra(EXTRA_REPEAT_COUNT, 3) ?: 3
        val burstGapMs = intent?.getLongExtra(EXTRA_BURST_GAP_MS, 1000L) ?: 1000L
        val isSleepTimer = intent?.getBooleanExtra(EXTRA_IS_SLEEP_TIMER, false) ?: false

        val notification = NotificationHelper.buildForegroundTransmittingNotification(
            context = this,
            label = label,
            burstCount = repeatCount,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.NOTIF_ID_FOREGROUND,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE
            )
        } else {
            startForeground(NotificationHelper.NOTIF_ID_FOREGROUND, notification)
        }

        serviceScope.launch {
            try {
                if (isSleepTimer) {
                    ChillTimerRepository(applicationContext).saveActiveSleepTimer(null)
                }

                val controller = IrBlasterController(applicationContext)
                val signal = IrSignal(
                    frequencyHz = frequencyHz,
                    patternUs = patternUs,
                    name = label,
                )
                when (val result = controller.transmitBurst(signal, repeatCount, burstGapMs)) {
                    is TransmitResult.Success -> {
                        NotificationHelper.notifyTransmitResult(
                            context = applicationContext,
                            label = label,
                            success = true,
                            detail = "Sent ${result.burstsSent}x IR burst at ${result.frequencyHz / 1000} kHz."
                        )
                    }
                    is TransmitResult.Error -> {
                        NotificationHelper.notifyTransmitResult(
                            context = applicationContext,
                            label = label,
                            success = false,
                            detail = result.message
                        )
                    }
                }
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
        }

        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_FREQUENCY_HZ = "extra_frequency_hz"
        const val EXTRA_PATTERN_US = "extra_pattern_us"
        const val EXTRA_REPEAT_COUNT = "extra_repeat_count"
        const val EXTRA_BURST_GAP_MS = "extra_burst_gap_ms"
        const val EXTRA_IS_SLEEP_TIMER = "extra_is_sleep_timer"

        fun start(
            context: Context,
            signal: IrSignal,
            label: String,
            repeatCount: Int,
            burstGapMs: Long,
            isSleepTimer: Boolean = false,
        ) {
            val intent = Intent(context, IrTransmitService::class.java).apply {
                putExtra(EXTRA_LABEL, label)
                putExtra(EXTRA_FREQUENCY_HZ, signal.frequencyHz)
                putExtra(EXTRA_PATTERN_US, signal.patternUs)
                putExtra(EXTRA_REPEAT_COUNT, repeatCount)
                putExtra(EXTRA_BURST_GAP_MS, burstGapMs)
                putExtra(EXTRA_IS_SLEEP_TIMER, isSleepTimer)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
