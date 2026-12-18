package no.bryggerkonkurranse.configuration

import jakarta.servlet.DispatcherType
import jakarta.servlet.http.HttpServletResponse
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.normalizeEmail
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.service.credentialDigest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.authentication.CredentialsExpiredException
import org.springframework.security.authentication.DisabledException
import org.springframework.security.authorization.AuthorizationDecision
import org.springframework.security.config.Customizer
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.core.Authentication
import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import java.util.UUID
import org.springframework.security.core.userdetails.User as SecurityUser

internal class SessionUser(
    val userId: UUID,
    email: String,
    password: String,
    val credentialStamp: String,
    authorities: Collection<GrantedAuthority>,
) : SecurityUser(email, password, authorities)

@Configuration
class SecurityConfiguration(
    private val accounts: LocalAccountRepository,
) {
    @Bean
    fun passwordEncoder(): PasswordEncoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()

    @Bean
    fun userDetailsService(): UserDetailsService =
        UserDetailsService { email ->
            val normalized = normalizeEmail(email)
            val account =
                accounts.findByEmail(normalized)
                    ?: throw UsernameNotFoundException("Unknown account")
            if (account.user.locked ||
                (
                    !account.user.isMaster() && account.user.organizations.isNotEmpty() &&
                        account.user.organizations.none { !it.organization.locked }
                )
            ) {
                throw DisabledException("Account is locked")
            }
            SessionUser(
                checkNotNull(account.user.id),
                normalized,
                account.passwordHash,
                credentialDigest(account.passwordHash),
                account.user.roleAuthorities(),
            )
        }

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http.cors(Customizer.withDefaults())
        http.requestCache { it.disable() }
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
                    "$AUTH_API_PATH/csrf",
                    "$AUTH_API_PATH/register",
                    "$AUTH_API_PATH/register-organization",
                    LOGIN_PATH,
                    "$AUTH_API_PATH/password-reset/request",
                    "$AUTH_API_PATH/password-reset/confirm",
                    "/v3/api-docs",
                    "/v3/api-docs/**",
                    "/v3/api-docs.yaml",
                    "/swagger-ui.html",
                    "/swagger-ui/**",
                ).permitAll()
                .requestMatchers(HttpMethod.GET, "$MESSAGES_API_PATH/{language}")
                .permitAll()
                .requestMatchers(HttpMethod.HEAD, "$MESSAGES_API_PATH/{language}")
                .permitAll()
                .requestMatchers(ADMIN_ORGANIZATIONS_API_PATH, "$ADMIN_ORGANIZATIONS_API_PATH/**")
                .access { authentication, _ -> authorize(authentication.get(), masterOnly = true) }
                .requestMatchers(HttpMethod.GET, STYLE_GUIDELINES_API_PATH, "$STYLE_GUIDELINES_API_PATH/**")
                .access { authentication, _ -> authorize(authentication.get()) }
                .requestMatchers(HttpMethod.HEAD, STYLE_GUIDELINES_API_PATH, "$STYLE_GUIDELINES_API_PATH/**")
                .access { authentication, _ -> authorize(authentication.get()) }
                .requestMatchers(
                    ADMIN_USERS_API_PATH,
                    "$ADMIN_USERS_API_PATH/**",
                    STYLE_GUIDELINES_API_PATH,
                    "$STYLE_GUIDELINES_API_PATH/**",
                ).access { authentication, _ -> authorize(authentication.get(), OrganizationRole.ADMIN) }
                .anyRequest()
                .access { authentication, _ -> authorize(authentication.get()) }
        }
        http.exceptionHandling { errors ->
            errors.authenticationEntryPoint { _, response, _ ->
                response.status = HttpServletResponse.SC_UNAUTHORIZED
            }
        }
    }

    private fun authorize(
        authentication: Authentication,
        requiredRole: OrganizationRole? = null,
        masterOnly: Boolean = false,
    ): AuthorizationDecision {
        val principal = authentication.principal
        if (principal !is SessionUser) {
            if (principal is SecurityUser) throw CredentialsExpiredException("Sign in again")
            return AuthorizationDecision(false)
        }
        val account = accounts.findByUserId(principal.userId)
        if (account == null || credentialDigest(account.passwordHash) != principal.credentialStamp) {
            throw CredentialsExpiredException("Sign in again")
        }
        val user = account.user
        if (user.locked || (!user.isMaster() && user.organizations.isNotEmpty() && user.organizations.none { !it.organization.locked })) {
            throw CredentialsExpiredException("Account is locked")
        }
        if (user.isMaster()) return AuthorizationDecision(true)
        if (masterOnly) return AuthorizationDecision(false)
        return AuthorizationDecision(requiredRole == null || user.organizations.any { !it.organization.locked && it.role == requiredRole })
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
