package com.sanzenkai.mangatracker.core.data.network

import java.net.InetAddress
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SameOriginWebResourceFetcherTest {
    private val server = MockWebServer()

    @Before
    fun startServer() {
        server.start()
    }

    @After
    fun stopServer() {
        server.shutdown()
    }

    @Test
    fun fetchesBoundedSameHostGetAndAddsDocumentContentSecurityPolicy() {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/html; charset=utf-8")
                .setBody("<html><script>document.body.dataset.ready='true'</script></html>"),
        )
        val sourceUrl = server.url("/series").toString()

        val response = fetcher(sourceUrl).fetch(sourceUrl)

        assertNotNull(response)
        assertEquals("text/html", response?.mimeType)
        assertEquals("UTF-8", response?.encoding)
        assertTrue(response?.headers?.get("Content-Security-Policy").orEmpty().contains("connect-src"))
        assertTrue(String(response?.body ?: byteArrayOf()).contains("dataset.ready"))
        assertEquals(1, server.requestCount)
        assertEquals("GET", server.takeRequest().method)
    }

    @Test
    fun rejectsCrossHostRedirectsAndOversizedResponses() {
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", "https://other.example/redirected"),
        )
        val sourceUrl = server.url("/redirect").toString()
        val fetcher = fetcher(sourceUrl)

        assertNull(fetcher.fetch(sourceUrl))
        assertEquals(1, server.requestCount)
        server.takeRequest()

        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/javascript")
                .setBody("123456789"),
        )
        assertNull(fetcher(maxBytes = 8, sourceUrl = server.url("/large").toString())
            .fetch(server.url("/large").toString()))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun rejectsOtherHostsAndHttpsDowngradeBeforeConnecting() {
        val sourceUrl = "https://reader.example/manga/series"
        val fetcher = SameOriginWebResourceFetcher(
            sourceUrl = sourceUrl,
            hostResolver = PublicHostResolver {
                listOf(InetAddress.getByAddress(byteArrayOf(8, 8, 8, 8)))
            },
        )

        assertNull(fetcher.fetch("https://cdn.example/script.js"))
        assertNull(fetcher.fetch("http://reader.example/script.js"))
        assertNull(fetcher.fetch("https://reader.example:8443/script.js"))
        assertEquals(0, server.requestCount)
    }

    private fun fetcher(
        sourceUrl: String,
        maxBytes: Long = 1024,
    ) = SameOriginWebResourceFetcher(
        sourceUrl = sourceUrl,
        hostResolver = PublicHostResolver { host ->
            InetAddress.getAllByName(host).toList()
        },
        maxResponseBytes = maxBytes,
        isAllowedPort = { true },
    )
}
