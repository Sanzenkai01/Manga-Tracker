package com.sanzenkai.mangatracker.core.data.network

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class SafeWebResource(
    val statusCode: Int,
    val reasonPhrase: String,
    val mimeType: String,
    val encoding: String?,
    val headers: Map<String, String>,
    val body: ByteArray,
)

class SameOriginWebResourceFetcher(
    sourceUrl: String,
    private val hostResolver: PublicHostResolver = DnsPublicHostResolver(),
    private val maxResponseBytes: Long = MAX_RESPONSE_BYTES,
    private val isAllowedPort: (Int) -> Boolean = { it == 80 || it == 443 },
) {
    private val source = sourceUrl.trim().toHttpUrlOrNull()
    private val sourceHost = source?.host
    private val client = OkHttpClient.Builder()
        .dns(
            object : Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    if (!hostname.equals(sourceHost, ignoreCase = true)) {
                        throw UnknownHostException("Unvalidated WebView resource host.")
                    }
                    return hostResolver.resolvePublicAddresses(hostname)
                        ?.takeIf { it.isNotEmpty() }
                        ?.toList()
                        ?: throw UnknownHostException("WebView resource host is not public.")
                }
            },
        )
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    init {
        require(maxResponseBytes in 1..MAX_RESPONSE_BYTES) {
            "Maximum WebView resource size must be positive and within the safe limit."
        }
    }

    fun fetch(rawUrl: String): SafeWebResource? {
        val source = source ?: return null
        val url = rawUrl.trim().toHttpUrlOrNull() ?: return null
        if (url.host != sourceHost ||
            url.username.isNotEmpty() ||
            url.password.isNotEmpty() ||
            (source.isHttps && !url.isHttps) ||
            !isAllowedPort(url.port)
        ) {
            return null
        }
        val response = try {
            client.newCall(
                Request.Builder()
                    .url(url)
                    .header("Accept", "*/*")
                    .get()
                    .build(),
            ).execute()
        } catch (_: IOException) {
            return null
        }
        return response.use { openResponse ->
            if (!openResponse.isSuccessful) return null
            val body = openResponse.body ?: return null
            if (body.contentLength() > maxResponseBytes) return null
            val bytes = try {
                body.byteStream().use { input ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var totalBytesRead = 0L
                    while (true) {
                        val bytesRead = input.read(buffer)
                        if (bytesRead < 0) break
                        totalBytesRead += bytesRead
                        if (totalBytesRead > maxResponseBytes) return null
                        output.write(buffer, 0, bytesRead)
                    }
                    output.toByteArray()
                }
            } catch (_: IOException) {
                return null
            }
            val contentType = body.contentType()
            val mimeType = contentType?.let { "${it.type}/${it.subtype}" }
                ?: "application/octet-stream"
            val hostOrigin = "${url.scheme}://${url.host}" +
                if (url.port == 80 || url.port == 443) "" else ":${url.port}"
            val headers = buildMap {
                put("Cache-Control", "no-store")
                if (mimeType == "text/html" || mimeType == "application/xhtml+xml") {
                    put(
                        "Content-Security-Policy",
                        "default-src 'self' data: blob:; " +
                            "script-src 'self' 'unsafe-inline' 'unsafe-eval'; " +
                            "style-src 'self' 'unsafe-inline'; " +
                            "connect-src $hostOrigin; img-src 'self' data: blob:; " +
                            "font-src 'self' data:; media-src 'self' data: blob:; " +
                            "frame-src 'self'; form-action 'self'; object-src 'none'; base-uri 'self'",
                    )
                }
            }
            SafeWebResource(
                statusCode = openResponse.code,
                reasonPhrase = openResponse.message.ifBlank { "OK" },
                mimeType = mimeType,
                encoding = contentType?.charset()?.name(),
                headers = headers,
                body = bytes,
            )
        }
    }

    private companion object {
        const val MAX_RESPONSE_BYTES = 2L * 1024 * 1024
    }
}
