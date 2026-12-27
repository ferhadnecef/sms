package org.fossify.messages.helpers

object OtpExtractor {
    private val OTP_KEYWORDS = Regex(
        """(?iu)\b(код\w*|парол\w*|подтвер\w*|провер\w*|вериф\w*|однораз\w*|otp|code|pin|passcode|verif\w*|confirm\w*|auth\w*|login|kod\w*|şifr\w*|təsdiq\w*|doğrulama|onay|رمز\w*|كود\w*|تحقق|تأكيد)\b"""
    )

    // Matches 4-8 digit codes or 3-3 hyphenated codes not attached to prices, dates, times, phone prefixes, or masked cards.
    private val CODE_CANDIDATE = Regex(
        """(?<![\d*+./:])(\d{3}-\d{3}|\d{4,8})(?![\d./:%])"""
    )

    private val CURRENCY_AFTER = Regex(
        """^\s*(?:azn|rub|usd|eur|try|uah|kzt|byn|р\.?|руб|₽|\$|€|£|₼|₺)\b""",
        RegexOption.IGNORE_CASE
    )

    fun extract(body: String): String? {
        if (body.isBlank()) return null
        val hasKeyword = OTP_KEYWORDS.containsMatchIn(body)
        if (!hasKeyword && body.length > 140) return null

        val candidates = CODE_CANDIDATE.findAll(body).mapNotNull { m ->
            val raw = m.groupValues[1]
            val after = body.substring(m.range.last + 1)
            if (CURRENCY_AFTER.containsMatchIn(after)) return@mapNotNull null
            val digits = raw.replace("-", "")
            if (digits.length !in 4..8) return@mapNotNull null
            // Skip obvious years like 1990..2099 when not paired with a keyword
            val asInt = digits.toIntOrNull()
            if (!hasKeyword && digits.length == 4 && asInt != null && asInt in 1990..2099) {
                return@mapNotNull null
            }
            digits to m.range.first
        }.toList()

        if (candidates.isEmpty()) return null
        if (hasKeyword) {
            val kwMatch = OTP_KEYWORDS.find(body)
            if (kwMatch != null) {
                // Prefer the code closest to the keyword, breaking ties by preferring 6-digit then 4-digit codes.
                return candidates.minByOrNull { (code, pos) ->
                    val dist = kotlin.math.abs(pos - kwMatch.range.first)
                    val lenPenalty = if (code.length == 6) 0 else if (code.length == 4) 10 else 20
                    dist + lenPenalty
                }?.first
            }
        }
        return candidates.firstOrNull { it.first.length in listOf(6, 4, 5, 8, 7) }?.first
    }
}
