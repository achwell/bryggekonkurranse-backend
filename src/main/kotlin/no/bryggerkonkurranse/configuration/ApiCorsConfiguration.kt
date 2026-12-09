package no.bryggerkonkurranse.configuration

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.springframework.web.cors.CorsConfiguration as SpringCorsConfiguration

@ConfigurationProperties("app.cors")
data class ApiCorsProperties(
    val allowedOrigins: List<String> = emptyList(),
    val allowedOriginPatterns: List<String> = emptyList(),
)

@Configuration
@EnableConfigurationProperties(ApiCorsProperties::class)
class ApiCorsConfiguration(
    private val properties: ApiCorsProperties,
) {
    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val configuration =
            SpringCorsConfiguration().apply {
                allowedOrigins = properties.allowedOrigins
                allowedOriginPatterns = properties.allowedOriginPatterns
                allowedMethods = listOf("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                allowedHeaders = listOf("Accept", "Content-Type", "Accept-Language", "X-CSRF-TOKEN")
                allowCredentials = true
                maxAge = 3600
            }
        return UrlBasedCorsConfigurationSource().apply {
            registerCorsConfiguration("/**", configuration)
        }
    }
}
