package dev.reposttiktok.overlay

import android.net.Uri

/** Lightweight input validation only; this does not resolve or download URLs. */
object TikTokUrlValidator {
    private val allowedHosts = setOf("tiktok.com", "www.tiktok.com", "m.tiktok.com", "vm.tiktok.com", "vt.tiktok.com")

    fun isValid(raw: String): Boolean {
        if (raw.isBlank() || raw.length > 2048) return false
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return false
        return scheme == "https" && (host in allowedHosts || host.endsWith(".tiktok.com"))
    }
}
