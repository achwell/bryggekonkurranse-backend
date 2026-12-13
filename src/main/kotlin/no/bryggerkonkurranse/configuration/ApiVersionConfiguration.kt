package no.bryggerkonkurranse.configuration

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterProperties
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import org.springframework.security.web.util.matcher.OrRequestMatcher
import org.springframework.web.accept.ApiVersionStrategy
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.util.ServletRequestPathUtils

internal const val AUTH_VERSION = "1"
internal const val AUTH_V1_PATH = "/api/v$AUTH_VERSION/auth"
internal const val AUTH_API_PATH = "/api/v{version:[0-9][0-9.]*}/auth"
internal const val COMPETITIONS_API_PATH = "/api/v{version:[0-9][0-9.]*}/competitions"
internal const val STYLE_GUIDELINES_API_PATH = "/api/v{version:[0-9][0-9.]*}/style-guidelines"
internal const val ADMIN_USERS_API_PATH = "/api/v{version:[0-9][0-9.]*}/admin/users"
internal const val ADMIN_ORGANIZATIONS_API_PATH = "/api/v{version:[0-9][0-9.]*}/admin/organizations"
internal const val MESSAGES_API_PATH = "/api/v{version:[0-9][0-9.]*}/messages"
internal const val LOGIN_PATH = "$AUTH_API_PATH/login"
internal const val LOGOUT_PATH = "$AUTH_API_PATH/logout"

@Configuration
class ApiVersionConfiguration {
    @Bean
    fun sessionApiVersionFilter(
        @Qualifier("mvcApiVersionStrategy") apiVersionStrategy: ApiVersionStrategy,
        securityFilterProperties: SecurityFilterProperties,
    ): FilterRegistrationBean<OncePerRequestFilter> =
        FilterRegistrationBean<OncePerRequestFilter>(SessionApiVersionFilter(apiVersionStrategy)).apply {
            addUrlPatterns("/api/*")
            // Spring Security handles login and logout before the MVC controller can validate the version.
            order = securityFilterProperties.order - 1
        }
}

private class SessionApiVersionFilter(
    private val versions: ApiVersionStrategy,
) : OncePerRequestFilter() {
    private val sessionActions =
        PathPatternRequestMatcher.withDefaults().let { paths ->
            OrRequestMatcher(paths.matcher(HttpMethod.POST, LOGIN_PATH), paths.matcher(HttpMethod.POST, LOGOUT_PATH))
        }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean = !sessionActions.matches(request)

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        chain: FilterChain,
    ) {
        val hasParsedPath = ServletRequestPathUtils.hasParsedRequestPath(request)
        if (!hasParsedPath) ServletRequestPathUtils.parseAndCache(request)
        try {
            versions.resolveParseAndValidateVersion(request)
        } catch (exception: ResponseStatusException) {
            response.sendError(exception.statusCode.value(), exception.reason)
            return
        } finally {
            if (!hasParsedPath) ServletRequestPathUtils.clearParsedRequestPath(request)
        }
        chain.doFilter(request, response)
    }
}
