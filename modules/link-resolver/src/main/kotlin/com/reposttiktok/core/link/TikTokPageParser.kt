package com.reposttiktok.core.link

import org.json.JSONException
import org.json.JSONObject

/**
 * Reads the data block that a public TikTok video page embeds for its own player.
 * Adapted from resolvers.js in Archimetrix/Ultimate-Downloader (Apache-2.0); rewritten in Kotlin.
 */
object TikTokPageParser {
    fun parse(html: String): RemoteVideo {
        var status = 0
        var item: JSONObject? = null
        script(html, "__UNIVERSAL_DATA_FOR_REHYDRATION__")?.optJSONObject("__DEFAULT_SCOPE__")?.let { scope ->
            for (key in listOf("webapp.video-detail", "webapp.reflow.video.detail")) {
                val detail = scope.optJSONObject(key) ?: continue
                status = detail.optInt("statusCode")
                item = detail.optJSONObject("itemInfo")?.optJSONObject("itemStruct")
                if (item != null) break
            }
        }
        if (item == null) {
            val module = script(html, "SIGI_STATE")?.optJSONObject("ItemModule")
            item = module?.keys()?.asSequence()?.firstOrNull()?.let { module.optJSONObject(it.toString()) }
        }
        return read(item ?: throw LinkException(when (status) {
            10204, 10216 -> LinkError.UNAVAILABLE
            10222 -> LinkError.PRIVATE
            else -> LinkError.NO_VIDEO_DATA
        }))
    }

    private fun script(html: String, id: String): JSONObject? {
        val at = html.indexOf("id=\"$id\"").takeIf { it >= 0 } ?: return null
        val start = html.indexOf('>', at).takeIf { it >= 0 } ?: return null
        val end = html.indexOf("</script>", start).takeIf { it >= 0 } ?: return null
        return try { JSONObject(html.substring(start + 1, end)) } catch (_: JSONException) { null }
    }

    private fun read(item: JSONObject): RemoteVideo {
        if (item.optBoolean("privateItem")) throw LinkException(LinkError.PRIVATE)
        if (item.optJSONObject("imagePost") != null) throw LinkException(LinkError.PHOTO_POST)
        val video = item.optJSONObject("video") ?: throw LinkException(LinkError.NO_VIDEO_DATA)
        val variants = video.optJSONArray("bitrateInfo")
        // Highest resolution first, then H.264 (plays everywhere) before H.265, then bitrate.
        val best = (0 until (variants?.length() ?: 0)).mapNotNull { variants?.optJSONObject(it) }
            .sortedWith(
                compareByDescending<JSONObject> { it.optJSONObject("PlayAddr")?.optInt("Height") ?: 0 }
                    .thenBy { HEVC.containsMatchIn(it.optString("CodecType")) }
                    .thenByDescending { it.optInt("Bitrate") },
            )
            .flatMap { urls(it.opt("PlayAddr")) }
        val candidates = (best + urls(video.opt("playAddr")) + urls(video.opt("PlayAddrStruct")) + urls(video.opt("downloadAddr")))
            .filter { it.startsWith("https://") }.distinct()
        if (candidates.isEmpty()) throw LinkException(LinkError.NO_VIDEO_DATA)
        return RemoteVideo(
            id = item.optString("id"),
            author = item.optJSONObject("author")?.optString("uniqueId") ?: item.optString("author"),
            candidates = candidates,
        )
    }

    private fun urls(value: Any?): List<String> = when (value) {
        is String -> listOf(value)
        is JSONObject -> value.optJSONArray("UrlList")?.let { list -> (0 until list.length()).map { list.optString(it) } }.orEmpty()
        else -> emptyList()
    }

    private val HEVC = Regex("265|hvc|hev|bytevc", RegexOption.IGNORE_CASE)
}
