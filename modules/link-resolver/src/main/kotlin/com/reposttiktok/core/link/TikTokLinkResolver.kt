package com.reposttiktok.core.link

import com.reposttiktok.core.validation.TikTokUrlValidator
import java.net.URI

/** Coordinates authorized providers; intentionally does not scrape private endpoints or bypass checks. */
class TikTokLinkResolver(private val providers: List<AuthorizedMediaProvider> = emptyList()) {
    suspend fun resolve(input: String): Resolution {
        val validation = TikTokUrlValidator.validate(input)
        if (validation !is TikTokUrlValidator.Result.Valid) return Resolution.Failure(FailureReason.INVALID_LINK)
        val videoId = VIDEO_PATH.find(URI(validation.normalized).rawPath.orEmpty())?.groupValues?.get(1)
            ?: return Resolution.Failure(FailureReason.NOT_A_VIDEO_LINK)
        for (provider in providers) {
            when (val result = provider.resolve(validation.normalized, videoId)) {
                ProviderResult.NotAvailable -> continue
                is ProviderResult.Available -> {
                    if (!isHttpsMediaUrl(result.mediaUrl)) continue
                    return Resolution.Ready(validation.normalized, videoId, result.mediaUrl, result.displayName?.take(120))
                }
                is ProviderResult.Rejected -> return Resolution.Failure(result.reason)
            }
        }
        return Resolution.Failure(FailureReason.NO_AUTHORIZED_SOURCE)
    }
    private fun isHttpsMediaUrl(value: String): Boolean = runCatching {
        val uri = URI(value)
        uri.scheme.equals("https", true) && uri.host != null && uri.rawUserInfo == null
    }.getOrDefault(false)
    companion object { private val VIDEO_PATH = Regex("""/video/(\d{5,30})(?:/|$)""") }
}
fun interface AuthorizedMediaProvider { suspend fun resolve(canonicalPageUrl: String, videoId: String): ProviderResult }
sealed interface ProviderResult {
    data object NotAvailable : ProviderResult
    data class Available(val mediaUrl: String, val displayName: String? = null) : ProviderResult
    data class Rejected(val reason: FailureReason) : ProviderResult
}
sealed interface Resolution {
    data class Ready(val canonicalPageUrl: String, val videoId: String, val mediaUrl: String, val displayName: String?) : Resolution
    data class Failure(val reason: FailureReason) : Resolution
}
enum class FailureReason { INVALID_LINK, NOT_A_VIDEO_LINK, PRIVATE_OR_UNAVAILABLE, AUTH_REQUIRED, RATE_LIMITED, NO_AUTHORIZED_SOURCE, PROVIDER_ERROR }
