package com.chilltimer.core

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

object NativeBridge {
    private const val TAG = "NativeBridge"

    val isNativeLoaded: Boolean

    init {
        isNativeLoaded = try {
            System.loadLibrary("chilltimer_core")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "libchilltimer_core.so could not be loaded: ${t.message}")
            false
        }
    }

    @JvmStatic
    external fun listBrandsJson(): String

    @JvmStatic
    external fun encodeAcCommandJson(brandId: String, commandJson: String): String

    @JvmStatic
    external fun encodeBrandOffJson(brandId: String): String

    @JvmStatic
    external fun parseCustomIrJson(format: String, input: String): String

    @JvmStatic
    external fun computeNextTriggerJson(
        scheduleJson: String,
        nowEpochMs: Long,
        tzOffsetMins: Int,
    ): String

    @JvmStatic
    external fun computeSleepTimerJson(
        durationMins: Int,
        nowEpochMs: Long,
        preFireReminderMins: Int,
    ): String

    fun listBrands(): List<BrandInfo> {
        if (!isNativeLoaded) return FALLBACK_BRANDS
        return try {
            val raw = listBrandsJson()
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    add(
                        BrandInfo(
                            id = item.getString("id"),
                            name = item.getString("name"),
                            notes = item.optString("notes", ""),
                        )
                    )
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to list brands from native core", t)
            FALLBACK_BRANDS
        }
    }

    fun encodeAcCommand(brandId: String, command: AcCommand): NativeResult<IrSignal> {
        if (!isNativeLoaded) {
            return NativeResult.Error("Native core library (libchilltimer_core.so) is not loaded.")
        }
        return try {
            parseSignalEnvelope(encodeAcCommandJson(brandId, command.toJson().toString()))
        } catch (t: Throwable) {
            NativeResult.Error("Native encodeAcCommand failed: ${t.message}")
        }
    }

    fun encodeBrandOff(brandId: String): NativeResult<IrSignal> {
        if (!isNativeLoaded) {
            return NativeResult.Error("Native core library (libchilltimer_core.so) is not loaded.")
        }
        return try {
            parseSignalEnvelope(encodeBrandOffJson(brandId))
        } catch (t: Throwable) {
            NativeResult.Error("Native encodeBrandOff failed: ${t.message}")
        }
    }

    fun parseCustomIr(format: String, input: String): NativeResult<List<IrSignal>> {
        if (!isNativeLoaded) {
            return NativeResult.Error("Native core library (libchilltimer_core.so) is not loaded.")
        }
        return try {
            val obj = JSONObject(parseCustomIrJson(format, input))
            if (!obj.optBoolean("ok", false)) {
                return NativeResult.Error(obj.optString("error", "Unable to parse IR signal"))
            }
            val arr = obj.getJSONArray("signals")
            val signals = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    add(IrSignal.fromJson(arr.getJSONObject(i)))
                }
            }
            if (signals.isEmpty()) {
                NativeResult.Error("No valid IR signals found in input.")
            } else {
                NativeResult.Success(signals)
            }
        } catch (t: Throwable) {
            NativeResult.Error("Native parseCustomIr failed: ${t.message}")
        }
    }

    fun computeNextTrigger(
        schedule: AcSchedule,
        nowEpochMs: Long,
        tzOffsetMins: Int,
    ): NativeResult<TriggerResult> {
        if (!isNativeLoaded) {
            return NativeResult.Error("Native core library (libchilltimer_core.so) is not loaded.")
        }
        return try {
            parseTriggerEnvelope(
                computeNextTriggerJson(schedule.toJson().toString(), nowEpochMs, tzOffsetMins)
            )
        } catch (t: Throwable) {
            NativeResult.Error("Native computeNextTrigger failed: ${t.message}")
        }
    }

    fun computeSleepTimer(
        durationMins: Int,
        nowEpochMs: Long,
        preFireReminderMins: Int,
    ): NativeResult<TriggerResult> {
        if (!isNativeLoaded) {
            val triggerMs = nowEpochMs + durationMins.coerceAtLeast(1) * 60_000L
            val reminderMs = if (preFireReminderMins > 0 && durationMins > preFireReminderMins) {
                triggerMs - preFireReminderMins * 60_000L
            } else {
                null
            }
            return NativeResult.Success(TriggerResult(triggerMs, reminderMs))
        }
        return try {
            parseTriggerEnvelope(
                computeSleepTimerJson(durationMins, nowEpochMs, preFireReminderMins)
            )
        } catch (t: Throwable) {
            NativeResult.Error("Native computeSleepTimer failed: ${t.message}")
        }
    }

    private fun parseSignalEnvelope(rawJson: String): NativeResult<IrSignal> {
        val obj = JSONObject(rawJson)
        if (!obj.optBoolean("ok", false)) {
            return NativeResult.Error(obj.optString("error", "Unknown IR encoding error"))
        }
        return NativeResult.Success(IrSignal.fromJson(obj.getJSONObject("signal")))
    }

    private fun parseTriggerEnvelope(rawJson: String): NativeResult<TriggerResult> {
        val obj = JSONObject(rawJson)
        if (!obj.optBoolean("ok", false)) {
            return NativeResult.Error(obj.optString("error", "Unknown schedule computation error"))
        }
        val triggerEpochMs = obj.getLong("trigger_epoch_ms")
        val reminderEpochMs = if (obj.isNull("reminder_epoch_ms")) {
            null
        } else {
            obj.optLong("reminder_epoch_ms").takeIf { it > 0L }
        }
        return NativeResult.Success(TriggerResult(triggerEpochMs, reminderEpochMs))
    }

    private val FALLBACK_BRANDS = listOf(
        BrandInfo("mhi_152", "Mitsubishi Heavy Industries (152-bit / ZM-S)", "MHI 152-bit 38 kHz protocol"),
        BrandInfo("mhi_88", "Mitsubishi Heavy Industries (88-bit / ZJ-S)", "MHI 88-bit 38 kHz protocol"),
        BrandInfo("midea", "Midea / Coolix", "Coolix 38 kHz protocol"),
        BrandInfo("gree", "Gree", "Gree 38 kHz protocol"),
        BrandInfo("daikin", "Daikin", "Daikin 38 kHz multi-frame protocol"),
        BrandInfo("panasonic", "Panasonic", "Panasonic 38 kHz AC protocol"),
        BrandInfo("mitsubishi", "Mitsubishi Electric (144-bit)", "Mitsubishi 144-bit 38 kHz protocol"),
        BrandInfo("mitsubishi_112", "Mitsubishi Electric (112-bit)", "Mitsubishi 112-bit 38 kHz protocol"),
        BrandInfo("lg", "LG", "LG 28-bit 38 kHz AC protocol"),
        BrandInfo("samsung", "Samsung", "Samsung 38 kHz AC protocol"),
        BrandInfo("haier", "Haier", "Haier 38 kHz AC protocol"),
        BrandInfo("toshiba", "Toshiba", "Toshiba 72-bit 38 kHz AC protocol"),
        BrandInfo("fujitsu", "Fujitsu General", "Fujitsu AR-RAH2E 38 kHz AC protocol"),
    )
}
