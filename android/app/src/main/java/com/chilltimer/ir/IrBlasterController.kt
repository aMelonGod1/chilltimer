package com.chilltimer.ir

import android.content.Context
import android.hardware.ConsumerIrManager
import android.os.PowerManager
import android.util.Log
import com.chilltimer.core.IrSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

sealed class TransmitResult {
    data class Success(val burstsSent: Int, val frequencyHz: Int) : TransmitResult()
    data class Error(val message: String) : TransmitResult()
}

class IrBlasterController(context: Context) {
    private val appContext = context.applicationContext
    private val irManager: ConsumerIrManager? =
        appContext.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
    private val powerManager: PowerManager? =
        appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager

    fun hasIrEmitter(): Boolean {
        return try {
            irManager?.hasIrEmitter() == true
        } catch (t: Throwable) {
            Log.w(TAG, "Failed checking IR emitter availability", t)
            false
        }
    }

    fun getCarrierFrequencies(): List<IntRange> {
        val manager = irManager ?: return emptyList()
        return try {
            if (!manager.hasIrEmitter()) return emptyList()
            manager.carrierFrequencies?.map { it.minFrequency..it.maxFrequency }.orEmpty()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed reading carrier frequencies", t)
            emptyList()
        }
    }

    fun transmitOnce(signal: IrSignal): TransmitResult {
        val manager = irManager
        if (manager == null || !hasIrEmitter()) {
            return TransmitResult.Error("No built-in IR blaster detected on this device.")
        }
        if (signal.patternUs.isEmpty()) {
            return TransmitResult.Error("IR signal pattern is empty.")
        }
        val freq = signal.frequencyHz.coerceIn(15_000, 60_000)
        return try {
            manager.transmit(freq, signal.patternUs)
            TransmitResult.Success(burstsSent = 1, frequencyHz = freq)
        } catch (t: Throwable) {
            Log.e(TAG, "IR transmitOnce failed", t)
            TransmitResult.Error("IR transmit failed: ${t.message ?: "unknown error"}")
        }
    }

    suspend fun transmitBurst(
        signal: IrSignal,
        repeatCount: Int = 3,
        gapMs: Long = 1000L,
    ): TransmitResult = withContext(Dispatchers.IO) {
        val manager = irManager
        if (manager == null || !hasIrEmitter()) {
            return@withContext TransmitResult.Error("No built-in IR blaster detected on this device.")
        }
        if (signal.patternUs.isEmpty()) {
            return@withContext TransmitResult.Error("IR signal pattern is empty.")
        }

        val count = repeatCount.coerceIn(1, 5)
        val safeGapMs = gapMs.coerceIn(250L, 5000L)
        val freq = signal.frequencyHz.coerceIn(15_000, 60_000)
        val wakeTimeoutMs = (count * (safeGapMs + 1500L)).coerceAtLeast(10_000L)

        val wakeLock = try {
            powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "ChillTimer:IrTransmitWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(wakeTimeoutMs)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to acquire partial wakelock", t)
            null
        }

        try {
            for (attempt in 1..count) {
                manager.transmit(freq, signal.patternUs)
                if (attempt < count) {
                    delay(safeGapMs)
                }
            }
            TransmitResult.Success(burstsSent = count, frequencyHz = freq)
        } catch (t: Throwable) {
            Log.e(TAG, "IR transmitBurst failed", t)
            TransmitResult.Error("IR burst transmit failed: ${t.message ?: "unknown error"}")
        } finally {
            try {
                if (wakeLock?.isHeld == true) {
                    wakeLock.release()
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Error releasing wakelock", t)
            }
        }
    }

    companion object {
        private const val TAG = "IrBlasterController"
    }
}
