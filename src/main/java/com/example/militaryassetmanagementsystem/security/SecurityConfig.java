package com.example.militaryassetmanagementsystem.security;

import com.example.militaryassetmanagementsystem.audit.AuditRequestFilter;
import com.example.militaryassetmanagementsystem.audit.AuditService;
import com.example.militaryassetmanagementsystem.config.AppProperties;
import com.example.militaryassetmanagementsystem.repository.AppUserRepository;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * RBAC middleware. Spring Security's filter chain authenticates every request from its bearer JWT
 * and enforces the role rules below before a controller is reached. Base-level scoping is then
 * enforced in the service layer by {@link AccessGuard}, and controllers carry {@code @PreAuthorize}
 * as a second line of defence.
 *
 * <pre>
 *   Module                     ADMIN  BASE_COMMANDER  LOGISTICS_OFFICER
 *   Dashboard                    Y      Y (own base)         N
 *   Purchases                    Y      Y (own base)    Y (own base)
 *   Transfers                    Y      Y (own base)    Y (own base)
 *   Assignments / Expenditures   Y      Y (own base)         N
 *   Users, Audit log             Y           N               N
 *   Bases / equipment types      Y      read only       read only
 * </pre>
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String ADMIN = "ADMIN";
    private static final String COMMANDER = "BASE_COMMANDER";
    private static final String LOGISTICS = "LOGISTICS_OFFICER";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AuditService auditService, AppUserRepository users) throws Exception {
        http
                .csrf(csrf -> csrf.disable()) // stateless bearer-token API, no cookies -> CSRF not applicable
                .cors(cors -> {
                })
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/auth/login", "/actuator/health", "/actuator/health/**", "/error").permitAll()
                        .requestMatchers("/api/dashboard/**").hasAnyRole(ADMIN, COMMANDER)
                        .requestMatchers("/api/purchases/**", "/api/transfers/**").hasAnyRole(ADMIN, COMMANDER, LOGISTICS)
                        .requestMatchers("/api/assignments/**", "/api/expenditures/**").hasAnyRole(ADMIN, COMMANDER)
                        .requestMatchers("/api/users/**", "/api/audit-logs/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/bases/**", "/api/equipment-types/**").authenticated()
                        .requestMatchers("/api/bases/**", "/api/equipment-types/**").hasRole(ADMIN)
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(rs -> rs.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                // check revocation and audit inside the chain so both see the authenticated user and 401/403 outcomes
                .addFilterAfter(new TokenRevocationFilter(users), BearerTokenAuthenticationFilter.class)
                .addFilterAfter(new AuditRequestFilter(auditService), TokenRevocationFilter.class);
        return http.build();
    }

    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            String role = jwt.getClaimAsString(CurrentUser.CLAIM_ROLE);
            return role == null ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + role));
        });
        return converter;
    }

    @Bean
    SecretKey jwtSigningKey(AppProperties props) {
        byte[] bytes = props.jwt().secret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) must be at least 32 bytes for HS256");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSigningKey) {
        return NimbusJwtDecoder.withSecretKey(jwtSigningKey).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(AppProperties props) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(props.cors().allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
