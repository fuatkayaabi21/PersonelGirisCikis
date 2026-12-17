package com.personeltakip.app.domain

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.personeltakip.app.data.model.IntegrationConfig
import com.personeltakip.app.data.model.TabletUsageMode

data class HardwareHealthStatus(
    val isCharging: Boolean = true,
    val batteryPercent: Int = 100,
    val temperatureCelsius: Float = 25.0f,
    val warningMessage: String? = null
)

data class GeofenceCheckResult(
    val allowed: Boolean,
    val message: String? = null
)

fun applyKioskScreenFlag(activity: Activity, mode: TabletUsageMode) {
    if (mode == TabletUsageMode.KIOSK) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
        activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

object KioskHardwareGuard {

    fun isLockTaskActive(activity: Activity): Boolean {
        val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    fun applyScreenPinning(activity: Activity, enable: Boolean) {
        runCatching {
            val active = isLockTaskActive(activity)
            if (enable && !active) {
                activity.startLockTask()
            } else if (!enable && active) {
                activity.stopLockTask()
            }
        }
    }

    fun readBatteryAndThermalStatus(
        context: Context,
        monitorEnabled: Boolean
    ): HardwareHealthStatus {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return HardwareHealthStatus()

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 100

        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 250)
        val tempC = tempTenths / 10.0f

        if (!monitorEnabled) {
            return HardwareHealthStatus(isCharging, percent, tempC, null)
        }

        val warning = when {
            tempC >= 45.0f -> "Cihaz Isınma Uyarısı (${"%.1f".format(tempC)}°C) — Havalandırmayı kontrol edin."
            !isCharging && percent <= 20 -> "Şarj Kesildi & Düşük Pil (%$percent) — Güç kablosunu kontrol edin."
            else -> null
        }

        return HardwareHealthStatus(
            isCharging = isCharging,
            batteryPercent = percent,
            temperatureCelsius = tempC,
            warningMessage = warning
        )
    }

    /**
     * Elde Taşıma Modunda Kurum Wi-Fi SSID veya GPS konum çiti doğrulaması yapar.
     * Konum izni henüz verilmemişse sistemi kilitlemek yerine uyarı döndürür.
     */
    @Suppress("MissingPermission", "DEPRECATION")
    fun verifyHandheldLocation(
        context: Context,
        mode: TabletUsageMode,
        config: IntegrationConfig
    ): GeofenceCheckResult {
        if (mode != TabletUsageMode.HANDHELD || !config.handheldGeofenceEnabled) {
            return GeofenceCheckResult(allowed = true)
        }

        val targetSsid = config.allowedWifiSsid.trim()
        val hasGpsTarget = config.geofenceLat != 0.0 || config.geofenceLon != 0.0
        if (targetSsid.isEmpty() && !hasGpsTarget) {
            return GeofenceCheckResult(allowed = true)
        }

        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            return GeofenceCheckResult(
                allowed = true,
                message = "Uyarı: Konum izni verilmediği için Wi-Fi/GPS çiti denetlenemedi."
            )
        }

        if (targetSsid.isNotEmpty()) {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val rawSsid = wifiManager?.connectionInfo?.ssid?.trim('"').orEmpty()
            if (rawSsid.isNotEmpty() && !rawSsid.equals("<unknown ssid>", ignoreCase = true)) {
                if (rawSsid.equals(targetSsid, ignoreCase = true)) {
                    return GeofenceCheckResult(allowed = true)
                }
            }
        }

        if (hasGpsTarget) {
            val locManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            val bestLoc = providers.mapNotNull { prov ->
                runCatching { locManager?.getLastKnownLocation(prov) }.getOrNull()
            }.maxByOrNull { it.time }

            if (bestLoc != null) {
                val results = FloatArray(1)
                Location.distanceBetween(
                    bestLoc.latitude,
                    bestLoc.longitude,
                    config.geofenceLat,
                    config.geofenceLon,
                    results
                )
                val distMeters = results[0]
                if (distMeters <= config.geofenceRadiusMeters.coerceAtLeast(30)) {
                    return GeofenceCheckResult(allowed = true)
                }
                return GeofenceCheckResult(
                    allowed = false,
                    message = "Kurum konumu dışındasınız (${distMeters.toInt()} m). İşlem engellendi."
                )
            }
        }

        return if (targetSsid.isNotEmpty()) {
            GeofenceCheckResult(
                allowed = false,
                message = "İşlem için '$targetSsid' kurum Wi-Fi ağına bağlı olmalısınız."
            )
        } else {
            GeofenceCheckResult(
                allowed = false,
                message = "GPS konumu doğrulanamadı; kurum alanında olduğunuzdan emin olun."
            )
        }
    }
}
