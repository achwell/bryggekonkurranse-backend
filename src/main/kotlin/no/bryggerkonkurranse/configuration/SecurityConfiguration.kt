package no.bryggerkonkurranse.configuration

import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.Timer
import jakarta.servlet.DispatcherType
import jakarta.servlet.http.HttpServletResponse
import no.bryggerkonkurranse.model.OrganizationRole
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.http.HttpMethod
import org.springframework.security.authentication.CredentialsExpiredException
import org.springframework.security.authentication.dao.DaoAuthenticationProvider
import org.springframework.security.config.Customizer
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.userdetails.UserDetailsPasswordService
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.crypto.password.DelegatingPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import java.util.UUID
import org.springframework.security.core.userdetails.User as SecurityUser
import org.springframework.security.crypto.password.PasswordEncoder as SpringPasswordEncoder

internal class SessionUser(
    val userId: UUID,
    email: String,
    password: String,
    var credentialStamp: String,
    authorities: Collection<GrantedAuthority>,
) : SecurityUser(email, password, authorities)

@Configuration
class SecurityConfiguration(
    private val authorization: SessionAuthorizationService,
) {
    @Bean
    fun passwordEncoder(meterRegistry: MeterRegistry): PasswordEncoder {
        val currentId = "pbkdf2@SpringSecurity_v5_8"
        val current = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()
        val legacy = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()
        val delegate =
            DelegatingPasswordEncoder(currentId, mapOf(currentId to current)).apply {
                setDefaultPasswordEncoderForMatches(legacy)
            }
        return MeteredPasswordEncoder(delegate, meterRegistry)
    }

    @Bean
    fun passwordAuthenticationProvider(
        userDetailsService: UserDetailsService,
        passwordEncoder: PasswordEncoder,
        passwordUpgrader: UserDetailsPasswordService,
    ): DaoAuthenticationProvider =
        DaoAuthenticationProvider(userDetailsService).apply {
            setPasswordEncoder(passwordEncoder)
            setUserDetailsPasswordService(passwordUpgrader)
        }

    @Bean
    @Order(0)
    fun managementSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http.securityMatcher(EndpointRequest.to("health", "prometheus"))
        http.authorizeHttpRequests { auth -> auth.anyRequest().permitAll() }
        http.csrf { it.disable() }
        return http.build()
    }

    @Bean
    @Order(1)
    fun securityFilterChain(
        http: HttpSecurity,
        passwordAuthenticationProvider: DaoAuthenticationProvider,
    ): SecurityFilterChain {
        http.cors(Customizer.withDefaults())
        http.requestCache { it.disable() }
        http.authenticationProvider(passwordAuthenticationProvider)
        configureAccess(http)
        configurePasswordSessions(http)
        return http.build()
    }

    private fun configureAccess(http: HttpSecurity) {
        http.authorizeHttpRequests { auth ->
            auth
                .dispatcherTypeMatchers(DispatcherType.ERROR)
                .permitAll()
                .requestMatchers(
                    HttpMethod.GET,
                    "/v3/api-docs",
                    "/v3/api-docs/**",
                    "/v3/api-docs.yaml",
                    "/swagger-ui.html",
                    "/swagger-ui/**",
                ).permitAll()
                .requestMatchers(
                    HttpMethod.HEAD,
                    "/v3/api-docs",
                    "/v3/api-docs/**",
                    "/v3/api-docs.yaml",
                    "/swagger-ui.html",
                    "/swagger-ui/**",
                ).permitAll()
                .requestMatchers(HttpMethod.GET, "$AUTH_API_PATH/csrf")
                .permitAll()
                .requestMatchers(HttpMethod.HEAD, "$AUTH_API_PATH/csrf")
                .permitAll()
                .requestMatchers(
                    HttpMethod.POST,
                    "$AUTH_API_PATH/register",
                    "$AUTH_API_PATH/register-organization",
                    LOGIN_PATH,
                    "$AUTH_API_PATH/password-reset/request",
                    "$AUTH_API_PATH/password-reset/confirm",
                ).permitAll()
                .requestMatchers(HttpMethod.GET, "$MESSAGES_API_PATH/{language}")
                .permitAll()
                .requestMatchers(HttpMethod.HEAD, "$MESSAGES_API_PATH/{language}")
                .permitAll()
                .requestMatchers(ADMIN_ORGANIZATIONS_API_PATH, "$ADMIN_ORGANIZATIONS_API_PATH/**")
                .access { authentication, _ -> authorization.authorize(authentication.get(), masterOnly = true) }
                .requestMatchers(HttpMethod.GET, STYLE_GUIDELINES_API_PATH, "$STYLE_GUIDELINES_API_PATH/**")
                .access { authentication, _ -> authorization.authorize(authentication.get()) }
                .requestMatchers(HttpMethod.HEAD, STYLE_GUIDELINES_API_PATH, "$STYLE_GUIDELINES_API_PATH/**")
                .access { authentication, _ -> authorization.authorize(authentication.get()) }
                .requestMatchers(STYLE_GUIDELINES_API_PATH, "$STYLE_GUIDELINES_API_PATH/**")
                .access { authentication, _ -> authorization.authorize(authentication.get(), OrganizationRole.ADMIN) }
                .requestMatchers(
                    ADMIN_USERS_API_PATH,
                    "$ADMIN_USERS_API_PATH/**",
                ).access { authentication, _ -> authorization.authorize(authentication.get(), OrganizationRole.ADMIN) }
                .requestMatchers(
                    AUTH_API_PATH,
                    "$AUTH_API_PATH/**",
                    COMPETITIONS_API_PATH,
                    "$COMPETITIONS_API_PATH/**",
                    MESSAGES_API_PATH,
                    "$MESSAGES_API_PATH/**",
                ).access { authentication, _ -> authorization.authorize(authentication.get()) }
                .anyRequest()
                .denyAll()
        }
        http.exceptionHandling { errors ->
            errors.authenticationEntryPoint { _, response, _ ->
                response.status = HttpServletResponse.SC_UNAUTHORIZED
            }
        }
    }

    private fun configurePasswordSessions(http: HttpSecurity) {
        http.formLogin { form ->
            form
                .loginPage("/")
                .loginProcessingUrl(LOGIN_PATH)
                .usernameParameter("email")
                .successHandler { _, response, _ -> response.status = HttpServletResponse.SC_NO_CONTENT }
                .failureHandler { _, response, _ -> response.status = HttpServletResponse.SC_UNAUTHORIZED }
        }
        http.logout { logout ->
            logout
                .logoutRequestMatcher(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, LOGOUT_PATH))
                .logoutSuccessHandler { _, response, _ -> response.status = HttpServletResponse.SC_NO_CONTENT }
        }
    }
}

private class MeteredPasswordEncoder(
    private val delegate: SpringPasswordEncoder,
    private val meterRegistry: MeterRegistry,
) : PasswordEncoder {
    override fun encode(rawPassword: CharSequence?): String? = timed("encode") { delegate.encode(rawPassword) }

    override fun matches(
        rawPassword: CharSequence?,
        encodedPassword: String?,
    ): Boolean = timed("matches") { delegate.matches(rawPassword, encodedPassword) }

    override fun upgradeEncoding(encodedPassword: String?): Boolean = delegate.upgradeEncoding(encodedPassword)

    private inline fun <T> timed(
        operation: String,
        block: () -> T,
    ): T {
        val sample = Timer.start(meterRegistry)
        try {
            return block()
        } finally {
            sample.stop(Timer.builder("app.security.password_hash").tag("operation", operation).register(meterRegistry))
        }
    }
}
