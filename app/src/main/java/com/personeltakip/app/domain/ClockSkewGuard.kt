package com.personeltakip.app.domain

data class ClockCheckResult(
    val isSuspicious: Boolean,
    val reason: String?
)

object ClockSkewGuard {
    fun evaluate(nowEpoch: Long, lastRecordedEpoch: Long?): ClockCheckResult {
        if (lastRecordedEpoch != null && nowEpoch < lastRecordedEpoch) {
            return ClockCheckResult(
                isSuspicious = true,
                reason = "Cihaz saati son kayıt zamanından geride görünüyor."
            )
        }
        if (lastRecordedEpoch != null && (nowEpoch - lastRecordedEpoch) > 24L * 60 * 60 * 1000) {
            return ClockCheckResult(
                isSuspicious = true,
                reason = "Son hareketten bu yana 24 saatten fazla zaman geçti; tarih/saat ayarını kontrol edin."
            )
        }
        return ClockCheckResult(isSuspicious = false, reason = null)
    }
}
