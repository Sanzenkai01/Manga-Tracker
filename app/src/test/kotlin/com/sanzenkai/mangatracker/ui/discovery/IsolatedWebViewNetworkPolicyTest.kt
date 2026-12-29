package com.sanzenkai.mangatracker.ui.discovery

import com.sanzenkai.mangatracker.core.data.network.PublicHostResolver
import java.net.InetAddress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IsolatedWebViewNetworkPolicyTest {
    private val publicResolver = PublicHostResolver {
        listOf(InetAddress.getByAddress(byteArrayOf(8, 8, 8, 8)))
    }

    @Test
    fun allowsOnlyPublicRequestsOnTheOriginalHostWithoutHttpsDowngrade() {
        val policy = IsolatedWebViewNetworkPolicy(
            requestedUrl = "https://reader.example/manga/series",
            hostResolver = publicResolver,
        )

        assertTrue(policy.allows("https://reader.example/assets/app.js"))
        assertFalse(policy.allows("https://cdn.example/assets/app.js"))
        assertFalse(policy.allows("http://reader.example/assets/app.js"))
        assertFalse(policy.allows("https://reader.example:8443/assets/app.js"))
        assertFalse(policy.allows("https://user@reader.example/assets/app.js"))
    }

    @Test
    fun rejectsPrivateAddressesAndStopsAtTheRequestBudget() {
        val privateHostPolicy = IsolatedWebViewNetworkPolicy(
            requestedUrl = "https://reader.example/manga/series",
            hostResolver = PublicHostResolver {
                listOf(InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
            },
        )
        val boundedPolicy = IsolatedWebViewNetworkPolicy(
            requestedUrl = "https://reader.example/manga/series",
            hostResolver = publicResolver,
            maxRequests = 2,
        )

        assertFalse(privateHostPolicy.allows("https://reader.example/manga/series"))
        assertTrue(boundedPolicy.allows("https://reader.example/manga/series"))
        assertTrue(boundedPolicy.allows("https://reader.example/assets/app.js"))
        assertFalse(boundedPolicy.allows("https://reader.example/api/chapters"))
    }

    @Test
    fun navigationChecksDoNotConsumeTheResourceRequestBudget() {
        val policy = IsolatedWebViewNetworkPolicy(
            requestedUrl = "https://reader.example/manga/series",
            hostResolver = publicResolver,
            maxRequests = 1,
        )

        assertTrue(policy.allows("https://reader.example/manga/series", countRequest = false))
        assertTrue(policy.allows("https://reader.example/manga/series", countRequest = false))
        assertTrue(policy.allows("https://reader.example/assets/app.js"))
        assertFalse(policy.allows("https://reader.example/api/chapters"))
    }
}
