package com.reposttiktok.core.link

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URL
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs against a local server: "https://host/path" is served as "/host/path". Nothing reaches TikTok. */
class TikTokVideoSourceTest {
    private val routes = mutableMapOf<String, (HttpExchange) -> Unit>()
    private val seen = mutableMapOf<String, String?>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { x ->
            seen[x.requestURI.path] = x.requestHeaders.getFirst("Cookie")
            routes[x.requestURI.path]?.invoke(x) ?: x.sendResponseHeaders(404, -1)
            x.close()
        }
        start()
    }
    private val source = TikTokVideoSource {
        URL("http://127.0.0.1:${server.address.port}/${it.host}${it.file}").openConnection() as HttpURLConnection
    }
    private val target = File.createTempFile("video", ".mp4").also { it.delete() }

    @After fun stop() { server.stop(0); target.delete() }

    private fun reply(code: Int, body: String = "", vararg headers: Pair<String, String>): (HttpExchange) -> Unit = { x ->
        headers.forEach { x.responseHeaders.add(it.first, it.second) }
        x.sendResponseHeaders(code, if (body.isEmpty()) -1 else body.toByteArray().size.toLong())
        if (body.isNotEmpty()) x.responseBody.write(body.toByteArray())
    }
    private fun page(detail: String) =
        """<html><script id="__UNIVERSAL_DATA_FOR_REHYDRATION__" type="application/json">{"__DEFAULT_SCOPE__":{"webapp.video-detail":$detail}}</script></html>"""
    private fun item(video: String) = page("""{"statusCode":0,"itemInfo":{"itemStruct":{"id":"123456","author":{"uniqueId":"demo"},"video":$video}}}""")
    private fun failure(block: () -> Unit) = assertThrows(LinkException::class.java) { block() }.error

    @Test fun followsShortLinkAndDownloadsWithPageCookie() {
        routes["/vm.tiktok.com/abc/"] = reply(301, "", "Location" to "https://www.tiktok.com/@demo/video/123456")
        routes["/www.tiktok.com/@demo/video/123456"] =
            reply(200, item("""{"playAddr":"https://v16-webapp.tiktok.com/v.mp4"}"""), "Set-Cookie" to "tt_chain_token=abc; Path=/")
        routes["/v16-webapp.tiktok.com/v.mp4"] = reply(200, "DATA", "Content-Type" to "video/mp4")
        val video = source.resolve("https://vm.tiktok.com/abc/")
        assertEquals("tiktok_demo_123456.mp4", video.fileName)
        source.download(video, target, 100)
        assertArrayEquals("DATA".toByteArray(), target.readBytes())
        assertEquals("tt_chain_token=abc", seen["/v16-webapp.tiktok.com/v.mp4"])
        assertFalse(File(target.path + ".part").exists())
    }

    @Test fun prefersResolutionThenH264() {
        val video = TikTokPageParser.parse(item("""{"bitrateInfo":[
            {"Bitrate":9,"CodecType":"h264","PlayAddr":{"Height":720,"UrlList":["https://a.tiktokcdn.com/720"]}},
            {"Bitrate":9,"CodecType":"h265_hvc1","PlayAddr":{"Height":1080,"UrlList":["https://a.tiktokcdn.com/hevc"]}},
            {"Bitrate":5,"CodecType":"h264","PlayAddr":{"Height":1080,"UrlList":["https://a.tiktokcdn.com/1080"]}}]}"""))
        assertEquals(listOf("1080", "hevc", "720"), video.candidates.map { it.substringAfterLast('/') })
    }

    @Test fun triesNextMirrorAndNeverSendsCookiesOutsideTikTok() {
        routes["/b.tiktokcdn.com/v"] = reply(200, "OK", "Content-Type" to "video/mp4")
        val video = RemoteVideo("1", "a", listOf("https://a.tiktokcdn.com/v", "https://b.tiktokcdn.com/v"), mapOf("k" to "v"))
        source.download(video, target, 100)
        assertTrue(target.exists())
        assertEquals(null, seen["/b.tiktokcdn.com/v"])
    }

    @Test fun refusesRedirectsAndMediaOutsideTikTok() {
        routes["/vm.tiktok.com/x"] = reply(302, "", "Location" to "https://evil.example/")
        assertEquals(LinkError.REFUSED, failure { source.resolve("https://vm.tiktok.com/x") })
        assertEquals(LinkError.NO_VIDEO_DATA, failure { source.download(RemoteVideo("1", "a", listOf("https://evil.example/v.mp4", "http://a.tiktokcdn.com/v")), target, 100) })
        routes["/a.tiktokcdn.com/r"] = reply(302, "", "Location" to "https://127.0.0.1/secret")
        assertEquals(LinkError.REFUSED, failure { source.download(RemoteVideo("1", "a", listOf("https://a.tiktokcdn.com/r")), target, 100) })
        assertFalse(seen.keys.any { "evil" in it || "secret" in it })
    }

    @Test fun reportsClearErrors() {
        val url = "https://www.tiktok.com/@a/video/1"; val path = "/www.tiktok.com/@a/video/1"
        fun errorOf(route: (HttpExchange) -> Unit): LinkError { routes[path] = route; return failure { source.resolve(url) } }
        assertEquals(LinkError.PRIVATE, errorOf(reply(200, page("""{"statusCode":10222}"""))))
        assertEquals(LinkError.UNAVAILABLE, errorOf(reply(200, page("""{"statusCode":10204}"""))))
        assertEquals(LinkError.NO_VIDEO_DATA, errorOf(reply(200, "<html>check</html>")))
        assertEquals(LinkError.RATE_LIMITED, errorOf(reply(429)))
        assertEquals(LinkError.REFUSED, errorOf(reply(403)))
        assertEquals(LinkError.LOGIN_REQUIRED, errorOf(reply(302, "", "Location" to "/login?x=1")))
        assertEquals(LinkError.INVALID_LINK, failure { source.resolve("https://example.com/video/1") })
    }

    @Test fun enforcesSizeLimitAndCancellation() {
        routes["/a.tiktokcdn.com/v"] = reply(200, "0123456789", "Content-Type" to "video/mp4")
        val video = RemoteVideo("1", "a", listOf("https://a.tiktokcdn.com/v"))
        assertEquals(LinkError.TOO_LARGE, failure { source.download(video, target, 5) })
        assertThrows(IllegalStateException::class.java) { source.download(video, target, 100) { _, _ -> error("cancelled") } }
        assertFalse(target.exists() || File(target.path + ".part").exists())
    }

    @Test fun fileNameCannotEscapeFolder() {
        assertEquals("tiktok_etcpasswd_1.mp4", RemoteVideo("1", "../etc/passwd", emptyList()).fileName)
    }
}
