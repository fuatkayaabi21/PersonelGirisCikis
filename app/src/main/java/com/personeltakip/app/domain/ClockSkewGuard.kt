package com.personeltakip.app.domain

data class ClockCheckResult(
    val isSuspicious: Boolean,
    val reason: String?
)

object ClockSkewGuard {
    fun evaluate(nowEpoch: Long, lastRecordedEpoch: Long?): ClockCheckResult {
        if (lastRecordedEpoch != null && nowEpoch < lastRecordedEpoch - 60_000L) {
            return ClockCheckResult(
                isSuspicious = true,
                reason = "Cihaz saati son kayıt zamanından geride görünüyor; tarih ve saat ayarını kontrol edin."
            )
        }
        return ClockCheckResult(isSuspicious = false, reason = null)
    }

    fun evaluateServerOffset(deviceEpoch: Long, serverEpoch: Long?): ClockCheckResult {
        if (serverEpoch != null && serverEpoch > 0L) {
            val diffMs = kotlin.math.abs(deviceEpoch - serverEpoch)
            if (diffMs > 120_000L) {
                val mins = diffMs / 60_000L
                return ClockCheckResult(
                    isSuspicious = true,
                    reason = "Cihaz saati sunucu saatinden ~$mins dk sapmış görünüyor."
                )
            }
        }
        return ClockCheckResult(isSuspicious = false, reason = null)
    }
}
