package com.personeltakip.app.data.model

data class IntegrationConfig(
    val institutionName: String = "KURUMSAL PDKS",
    val institutionLogoPath: String = "",
    val webhookUrl: String = "",
    val adminEmail: String = "",
    val holidayApiUrl: String = "",
    val aiMode: AiAssistantMode = AiAssistantMode.LOCAL_RULE_ENGINE,
    val externalAiEndpoint: String = "",
    val externalAiApiKey: String = "",

    // Çoklu kapı & cihaz etiketi (gateLabel cihaza özeldir)
    val gateLabel: String = "Ana Kapı",
    val multiGateSheetsSyncEnabled: Boolean = false,

    // İK + Yönetici ortak ayarlanabilir modüller
    val multiShiftEnabled: Boolean = false,
    val flexibleShiftFeatureEnabled: Boolean = false,
    val fixedBreakDeductionEnabled: Boolean = false,
    val autoShiftCloseEnabled: Boolean = false,
    val autoShiftCloseHours: Int = 14,
    val customRestDayEnabled: Boolean = false,
    val assignmentEndDateEnabled: Boolean = false,
    val ttsGreetingEnabled: Boolean = false,
    val kioskAnnouncementEnabled: Boolean = false,
    val kioskAnnouncementText: String = "",

    // Yalnızca Yönetici (ADMIN) ayarlanabilir güvenlik & donanım modülleri
    val frontCameraProofEnabled: Boolean = false,
    val kioskLockTaskEnabled: Boolean = false,
    val prominentConfirmCardEnabled: Boolean = true,
    val kioskLeaveBalanceQueryEnabled: Boolean = false,
    val kioskAttendanceStatusQueryEnabled: Boolean = false,
    val burnInSaverEnabled: Boolean = false,
    val burnInIdleSeconds: Int = 180,
    val doubleTapGuardEnabled: Boolean = true,
    val doubleTapGuardMinutes: Int = 15,
    val handheldGeofenceEnabled: Boolean = false,
    val allowedWifiSsid: String = "",
    val geofenceLat: Double = 0.0,
    val geofenceLon: Double = 0.0,
    val geofenceRadiusMeters: Int = 150,
    val externalScannerModeEnabled: Boolean = true,
    val autoNightBackupEnabled: Boolean = false,
    val autoNightBackupHour: Int = 2,
    val bootAutoStartEnabled: Boolean = false,
    val powerThermalMonitorEnabled: Boolean = true,

    // Acil durum kurtarma kodu (PUK)
    val emergencyPukCode: String = ""
)
