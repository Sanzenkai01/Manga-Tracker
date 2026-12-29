package com.sanzenkai.mangatracker.ui.discovery

import com.sanzenkai.mangatracker.core.data.network.PublicHostResolver
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.net.URISyntaxException
import java.util.concurrent.atomic.AtomicInteger

internal class IsolatedWebViewNetworkPolicy(
    requestedUrl: String,
    private val hostResolver: PublicHostResolver,
    private val maxRequests: Int = MAX_REQUESTS,
) {
    private val sourceUri = parseUrl(requestedUrl)
    private val sourceHost = sourceUri?.host?.let(DomainNormalizer::normalizeHost)
    private val requests = AtomicInteger()

    fun allows(
        rawUrl: String,
        countRequest: Boolean = true,
        checkPublicHost: Boolean = true,
    ): Boolean {
        if (countRequest && requests.incrementAndGet() > maxRequests) return false
        val source = sourceUri ?: return false
        val target = parseUrl(rawUrl) ?: return false
        val targetHost = target.host?.let(DomainNormalizer::normalizeHost)
            ?: return false
        val scheme = target.scheme.lowercase()
        val sourceScheme = source.scheme.lowercase()
        if (targetHost != sourceHost ||
            target.rawUserInfo != null ||
            scheme !in setOf("http", "https") ||
            (sourceScheme == "https" && scheme != "https") ||
            !hasAllowedPort(target, scheme)
        ) {
            return false
        }
        if (!checkPublicHost) return true
        val addresses = hostResolver.resolvePublicAddresses(targetHost) ?: return false
        return addresses.isNotEmpty() && addresses.all(::isPublicAddress)
    }

    private fun hasAllowedPort(uri: URI, scheme: String): Boolean =
        uri.port == -1 || (scheme == "http" && uri.port == 80) ||
            (scheme == "https" && uri.port == 443)

    private fun isPublicAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return false
        }
        val bytes = address.address
        if (bytes.size == 4) {
            val first = bytes[0].toInt() and 0xff
            val second = bytes[1].toInt() and 0xff
            val third = bytes[2].toInt() and 0xff
            return first != 0 &&
                first < 224 &&
                !(first == 100 && second in 64..127) &&
                !(first == 192 &&
                    ((second == 0 && (third == 0 || third == 2)) ||
                        (second == 88 && third == 99))) &&
                !(first == 198 &&
                    (second == 18 || second == 19 || second == 51 && third == 100)) &&
                !(first == 203 && second == 0 && third == 113) &&
                first < 240
        }
        if (address is Inet6Address) {
            val first = bytes[0].toInt() and 0xff
            val second = bytes[1].toInt() and 0xff
            if (first == 0xfc || first == 0xfd ||
                (first == 0xfe && second in 0x80..0xbf)
            ) {
                return false
            }
            if (bytes.take(10).all { it.toInt() == 0 } &&
                bytes[10].toInt() == -1 &&
                bytes[11].toInt() == -1
            ) {
                return isPublicAddress(InetAddress.getByAddress(bytes.copyOfRange(12, 16)))
            }
        }
        return true
    }

    private companion object {
        const val MAX_REQUESTS = 64

        fun parseUrl(rawUrl: String): URI? = try {
            URI(rawUrl.trim()).takeIf {
                it.isAbsolute && it.host != null && it.rawUserInfo == null
            }
        } catch (_: URISyntaxException) {
            null
        }
    }
}
