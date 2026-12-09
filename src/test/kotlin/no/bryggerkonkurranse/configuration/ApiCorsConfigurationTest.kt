package no.bryggerkonkurranse.configuration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.mock.web.MockHttpServletRequest

class ApiCorsConfigurationTest {
    @Test
    fun `cors allows each configured frontend origin with cookies and csrf`() {
        for (origin in listOf(
            "http://localhost:5173",
            "https://test.bryggerkonkurranse.no",
            "https://bryggerkonkurranse.no",
        )) {
            val source = ApiCorsConfiguration(ApiCorsProperties(listOf(origin))).corsConfigurationSource()
            val request = MockHttpServletRequest("OPTIONS", "/api/v1/auth/login")
            val configuration = source.getCorsConfiguration(request)

            assertNotNull(configuration)
            assertEquals(origin, configuration?.checkOrigin(origin))
            assertNull(configuration?.checkOrigin("https://untrusted.example"))
            assertEquals(true, configuration?.allowCredentials)
            assertNotNull(configuration?.checkHttpMethod(HttpMethod.POST))
            assertNotNull(configuration?.checkHeaders(listOf("X-CSRF-TOKEN")))
            assertFalse(configuration?.allowedOrigins?.contains("*") ?: true)
        }
    }

    @Test
    fun `cors allows loopback origins on dynamic ports`() {
        val source =
            ApiCorsConfiguration(
                ApiCorsProperties(allowedOriginPatterns = listOf("http://127.0.0.1:*")),
            ).corsConfigurationSource()
        val origin = "http://127.0.0.1:43127"
        val configuration = source.getCorsConfiguration(MockHttpServletRequest("GET", "/api/v1/auth/me"))

        assertEquals(origin, configuration?.checkOrigin(origin))
        assertNull(configuration?.checkOrigin("http://untrusted.example:43127"))
    }
}
