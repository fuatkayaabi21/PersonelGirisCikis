package com.personeltakip.app.data.model

enum class UserRole {
    ADMIN,
    HR
}

enum class EventType {
    IN,
    OUT,
    BREAK_START,
    BREAK_END,
    TASK_OUT,
    TASK_IN
}

enum class AuthMethod {
    TC4_PIN,
    NFC,
    QR,
    PHOTO_BIO
}

enum class SyncStatus {
    PENDING,
    SYNCED,
    FAILED
}

enum class HolidayType {
    OFFICIAL,
    RELIGIOUS,
    ADMINISTRATIVE
}

enum class HolidaySource {
    ONLINE_SEED,
    MANUAL_BULK,
    BUNDLED_FALLBACK
}

enum class TabletUsageMode {
    KIOSK,
    HANDHELD
}

enum class AiAssistantMode {
    LOCAL_RULE_ENGINE,
    EXTERNAL_LLM
}
