package com.englishunlocked.identity.infrastructure.security

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtIssuerValidator
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.access.intercept.AuthorizationFilter
import org.springframework.web.servlet.HandlerExceptionResolver
import java.time.Clock
import java.time.Duration
import javax.crypto.spec.SecretKeySpec

/**
 * Mặc định mọi đường dẫn dưới `/api` cần JWT. Công khai: nhóm `/api/v1/auth`.
 * `/api/v1/users` cũ (deprecated) xem [LegacyUsersAccess]. Ngoài `/api` (actuator, …) giữ hành vi cũ.
 */
@Configuration
class SecurityConfig {
    private companion object {
        val LEGACY_CREATION_PROFILES = setOf("local", "test")
    }

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        jwtDecoder: JwtDecoder,
        environment: Environment,
        @Qualifier("handlerExceptionResolver") resolver: HandlerExceptionResolver,
    ): SecurityFilterChain {
        val entryPoint = ProblemAuthenticationEntryPoint()
        val legacyCreationAllowed = environment.activeProfiles.any { it in LEGACY_CREATION_PROFILES }
        return http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                it.requestMatchers("/api/v1/auth/**").permitAll()
                it.requestMatchers(HttpMethod.POST, LegacyUsersAccess.USERS_PATH).permitAll()
                it.requestMatchers(HttpMethod.GET, LegacyUsersAccess.USER_PATH).access(LegacyUsersAccess.ownerOnly)
                it.requestMatchers("/api/**").authenticated()
                it.anyRequest().permitAll()
            }.oauth2ResourceServer {
                it.jwt { jwt -> jwt.decoder(jwtDecoder) }
                it.authenticationEntryPoint(entryPoint)
            }.exceptionHandling {
                it.authenticationEntryPoint(entryPoint)
                it.accessDeniedHandler(LegacyUsersAccess.notFoundHandler(resolver))
            }.addFilterBefore(
                LegacyUsersAccess.CreationGuard(legacyCreationAllowed, resolver),
                AuthorizationFilter::class.java,
            ).build()
    }

    @Bean
    fun jwtDecoder(
        @Value("\${app.auth.jwt-secret:}") secret: String,
        clock: Clock,
    ): JwtDecoder {
        // Khóa rỗng chỉ xảy ra khi AuthStartupCheck đã chặn khởi động; giữ decoder lười để báo lỗi gộp.
        val key = SecretKeySpec(secret.ifEmpty { " " }.toByteArray(Charsets.UTF_8), "HmacSHA256")
        val decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build()
        val timestamps = JwtTimestampValidator(Duration.ZERO).apply { setClock(clock) }
        decoder.setJwtValidator(DelegatingOAuth2TokenValidator(timestamps, JwtIssuerValidator(JwtSessionIssuer.ISSUER)))
        return decoder
    }
}
