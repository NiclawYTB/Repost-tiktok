package com.reposttiktok.core.link

import com.reposttiktok.core.validation.TikTokUrlValidator
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale

/** [cookies] are the anonymous ones set by the page itself; they are kept in memory only. */
data class RemoteVideo(
    val id: String,
    val author: String,
    val candidates: List<String>,
    val cookies: Map<String, String> = emptyMap(),
) {
    /** Safe on any file system: page data is untrusted. */
    val fileName: String get() = listOf("tiktok", author, id)
        .map { it.replace(Regex("[^A-Za-z0-9_-]"), "").take(40) }.filter { it.isNotEmpty() }.joinToString("_") + ".mp4"
}

enum class LinkError {
    INVALID_LINK, UNAVAILABLE, PRIVATE, LOGIN_REQUIRED, PHOTO_POST, RATE_LIMITED, REFUSED, NO_VIDEO_DATA, TOO_LARGE, NETWORK
}

class LinkException(val error: LinkError, cause: Throwable? = null) : IOException(error.name, cause)

/**
 * Imports a public TikTok video by reading its web page, with no account and no retry around a refusal.
 * Calls block: run them on an I/O thread.
 */
class TikTokVideoSource(
    private val userAgent: String? = null,
    private val open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) {
    fun resolve(link: String): RemoteVideo {
        var url = pageUrl(link) ?: throw LinkException(LinkError.INVALID_LINK)
        val cookies = linkedMapOf<String, String>()
        repeat(MAX_REDIRECTS + 1) {
            val next = request(url, cookies) { connection ->
                connection.headerFields.filterKeys { it.equals("Set-Cookie", ignoreCase = true) }.values.flatten().forEach { line ->
                    val pair = line.substringBefore(';')
                    if ('=' in pair) cookies[pair.substringBefore('=').trim()] = pair.substringAfter('=').trim()
                }
                when (val code = connection.responseCode) {
                    200 -> return TikTokPageParser.parse(readPage(connection)).copy(cookies = cookies.toMap())
                    in REDIRECTS -> redirect(url, connection)
                    else -> throw LinkException(errorFor(code))
                }
            }
            url = pageUrl(next) ?: throw LinkException(LinkError.REFUSED)
            if (URI(url).path.orEmpty().startsWith("/login")) throw LinkException(LinkError.LOGIN_REQUIRED)
        }
        throw LinkException(LinkError.REFUSED)
    }

    /** [onProgress] receives bytes read and the total (-1 if unknown). It may throw to cancel. */
    fun download(video: RemoteVideo, target: File, maxBytes: Long, onProgress: (Long, Long) -> Unit = { _, _ -> }) {
        val part = File(target.path + ".part")
        var last = LinkException(LinkError.NO_VIDEO_DATA)
        try {
            // TikTok lists several mirrors of the same file: one of them may be down.
            for (candidate in video.candidates.filter(::isMediaUrl).take(MAX_CANDIDATES)) {
                try {
                    fetch(candidate, video.cookies, part, maxBytes, onProgress)
                    if (target.exists()) target.delete()
                    if (!part.renameTo(target)) throw LinkException(LinkError.NETWORK)
                    return
                } catch (e: LinkException) {
                    if (e.error == LinkError.TOO_LARGE || e.error == LinkError.RATE_LIMITED) throw e
                    last = e
                }
            }
            throw last
        } finally {
            part.delete()
        }
    }

    private fun fetch(start: String, cookies: Map<String, String>, part: File, maxBytes: Long, onProgress: (Long, Long) -> Unit) {
        var url = start
        repeat(MAX_REDIRECTS + 1) {
            val next = request(url, cookies) { connection ->
                when (val code = connection.responseCode) {
                    200 -> { save(connection, part, maxBytes, onProgress); return }
                    in REDIRECTS -> redirect(url, connection)
                    else -> throw LinkException(errorFor(code))
                }
            }
            if (!isMediaUrl(next)) throw LinkException(LinkError.REFUSED)
            url = next
        }
        throw LinkException(LinkError.REFUSED)
    }

    private fun save(connection: HttpURLConnection, part: File, maxBytes: Long, onProgress: (Long, Long) -> Unit) {
        val type = connection.contentType.orEmpty().lowercase(Locale.ROOT)
        if (!type.startsWith("video/") && !type.startsWith("application/octet-stream")) throw LinkException(LinkError.REFUSED)
        val total = connection.contentLengthLong
        if (total > maxBytes) throw LinkException(LinkError.TOO_LARGE)
        var done = 0L
        connection.inputStream.use { input ->
            part.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    done += count
                    if (done > maxBytes) throw LinkException(LinkError.TOO_LARGE)
                    output.write(buffer, 0, count)
                    onProgress(done, total)
                }
            }
        }
        if (done == 0L || (total >= 0 && done != total)) throw LinkException(LinkError.NETWORK)
    }

    private inline fun <T> request(url: String, cookies: Map<String, String>, block: (HttpURLConnection) -> T): T {
        val connection = try { open(URL(url)) } catch (e: IOException) { throw LinkException(LinkError.NETWORK, e) }
        try {
            connection.instanceFollowRedirects = false // every hop is checked before it is followed
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            userAgent?.let { connection.setRequestProperty("User-Agent", it) }
            connection.setRequestProperty("Referer", "https://www.tiktok.com/")
            if (cookies.isNotEmpty() && isWithin(URI(url).host, "tiktok.com")) {
                connection.setRequestProperty("Cookie", cookies.entries.joinToString("; ") { "${it.key}=${it.value}" })
            }
            return block(connection)
        } catch (e: LinkException) {
            throw e
        } catch (e: IOException) {
            throw LinkException(LinkError.NETWORK, e)
        } finally {
            connection.disconnect()
        }
    }

    private fun redirect(from: String, connection: HttpURLConnection): String =
        try {
            URI(from).resolve(connection.getHeaderField("Location").orEmpty()).toString()
        } catch (e: IllegalArgumentException) {
            throw LinkException(LinkError.REFUSED, e)
        }

    private fun readPage(connection: HttpURLConnection): String {
        val output = ByteArrayOutputStream()
        connection.inputStream.use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
                if (output.size() > MAX_PAGE_BYTES) throw LinkException(LinkError.NO_VIDEO_DATA)
            }
        }
        return output.toString("UTF-8")
    }

    private fun pageUrl(value: String): String? =
        (TikTokUrlValidator.validate(value) as? TikTokUrlValidator.Result.Valid)?.normalized

    private fun isMediaUrl(value: String): Boolean {
        val uri = try { URI(value) } catch (_: Exception) { return false }
        return uri.scheme.equals("https", ignoreCase = true) && uri.rawUserInfo == null &&
            (uri.port == -1 || uri.port == 443) && MEDIA_HOSTS.any { isWithin(uri.host, it) }
    }

    private fun isWithin(host: String?, domain: String): Boolean {
        val name = host?.lowercase(Locale.ROOT) ?: return false
        return name == domain || name.endsWith(".$domain")
    }

    private fun errorFor(code: Int) = when (code) {
        404, 410 -> LinkError.UNAVAILABLE
        429 -> LinkError.RATE_LIMITED
        else -> if (code >= 500) LinkError.NETWORK else LinkError.REFUSED
    }

    private companion object {
        const val MAX_REDIRECTS = 5
        const val MAX_CANDIDATES = 4
        const val MAX_PAGE_BYTES = 5 * 1024 * 1024
        const val TIMEOUT_MS = 20_000
        val REDIRECTS = setOf(301, 302, 303, 307, 308)
        val MEDIA_HOSTS = listOf(
            "tiktok.com", "tiktokcdn.com", "tiktokcdn-us.com", "tiktokcdn-eu.com", "tiktokv.com", "tiktokv.us", "tiktokv.eu",
            "byteoversea.com", "ibytedtos.com", "muscdn.com",
        )
    }
}
