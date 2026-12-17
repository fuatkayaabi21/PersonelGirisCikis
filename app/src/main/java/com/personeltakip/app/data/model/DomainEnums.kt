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
    PHOTO_BIO,
    MANUAL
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

enum class LeaveType(val displayLabel: String, val matrixCode: String) {
    ANNUAL("Yıllık İzin", "İ"),
    MEDICAL_REPORT("Sağlık Raporu", "R"),
    UNPAID("Ücretsiz İzin", "Üİ"),
    ADMINISTRATIVE("İdari İzin", "İD"),
    HOURLY_EXCUSE("Saatlik Mazeret", "SM")
}

enum class DailyMatrixCode(val code: String, val label: String) {
    PRESENT("G", "Geldi"),
    OVERTIME("FM", "Fazla Mesai"),
    REPORT("R", "Raporlu"),
    LEAVE("İ", "İzinli"),
    ABSENT("X", "Gelmedi"),
    HOLIDAY("T", "Resmi Tatil"),
    REST_DAY("HT", "Hafta Tatili"),
    OFF_ASSIGNMENT("—", "Görev Dışı")
}
