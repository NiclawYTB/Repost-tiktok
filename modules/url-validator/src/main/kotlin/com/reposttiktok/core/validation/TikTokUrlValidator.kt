package com.reposttiktok.core.validation
import java.net.URI
import java.util.Locale

/** Pure JVM URL-shape validation only; no redirect resolution or download permission. */
object TikTokUrlValidator {
    const val MAX_URL_LENGTH = 2_048
    private const val ROOT_HOST = "tiktok.com"
    sealed interface Result {
        data class Valid(val original: String, val normalized: String, val host: String) : Result
        data class Invalid(val reason: Reason) : Result
    }
    enum class Reason { EMPTY, TOO_LONG, CONTROL_CHARACTER, MALFORMED, HTTPS_REQUIRED, HOST_MISSING_OR_INVALID, HOST_NOT_ALLOWED, CREDENTIALS_NOT_ALLOWED, PORT_NOT_ALLOWED, IP_ADDRESS_NOT_ALLOWED }

    fun validate(input: String): Result {
        val raw = input.trim()
        if (raw.isEmpty()) return Result.Invalid(Reason.EMPTY)
        if (raw.length > MAX_URL_LENGTH) return Result.Invalid(Reason.TOO_LONG)
        if (raw.any { it.isISOControl() }) return Result.Invalid(Reason.CONTROL_CHARACTER)
        val uri = try { URI(raw) } catch (_: Exception) { return Result.Invalid(Reason.MALFORMED) }
        if (!uri.scheme.equals("https", ignoreCase = true)) return Result.Invalid(Reason.HTTPS_REQUIRED)
        if (uri.rawUserInfo != null) return Result.Invalid(Reason.CREDENTIALS_NOT_ALLOWED)
        val host = uri.host?.lowercase(Locale.ROOT) ?: return Result.Invalid(Reason.HOST_MISSING_OR_INVALID)
        if (host.startsWith("[") || host.matches(Regex("""\d{1,3}(\.\d{1,3}){3}"""))) return Result.Invalid(Reason.IP_ADDRESS_NOT_ALLOWED)
        if (uri.port != -1 && uri.port != 443) return Result.Invalid(Reason.PORT_NOT_ALLOWED)
        if (host != ROOT_HOST && !host.endsWith(".$ROOT_HOST")) return Result.Invalid(Reason.HOST_NOT_ALLOWED)
        // Built from the raw parts: URI's multi-argument constructor would escape "%" a second time.
        val normalized = URI(buildString {
            append("https://").append(host).append(uri.rawPath?.ifEmpty { "/" } ?: "/")
            uri.rawQuery?.let { append('?').append(it) }
            uri.rawFragment?.let { append('#').append(it) }
        }).toASCIIString()
        return Result.Valid(raw, normalized, host)
    }
}
