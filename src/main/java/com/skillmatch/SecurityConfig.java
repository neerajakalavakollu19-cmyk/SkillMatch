package com.skillmatch;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import java.util.List;

@Configuration
class SecurityConfig {
    @Bean PasswordEncoder passwords() { return new BCryptPasswordEncoder(); }

    @Bean SecretKeySpec jwtKey(@Value("${app.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) throw new IllegalArgumentException("JWT_SECRET must contain at least 32 bytes");
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean JwtEncoder encoder(SecretKeySpec key) { return new NimbusJwtEncoder(new ImmutableSecret<>(key)); }

    @Bean JwtDecoder decoder(SecretKeySpec key) {
        var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("skillmatch"));
        return decoder;
    }

    @Bean SecurityFilterChain security(HttpSecurity http, Accounts accounts) throws Exception {
        return http.csrf(csrf -> csrf.ignoringRequestMatchers("/api/**"))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(
                "default-src 'self'; img-src 'self' blob:; script-src 'self'; style-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'")))
            .authorizeHttpRequests(rules -> rules
                .requestMatchers("/","/login","/register","/forgot-password","/verify","/reset-password","/workspace/**",
                    "/access-denied","/style.css","/app.js","/hero.webp","/inter-latin.woff2","/error",
                    "/swagger-ui/**","/swagger-ui.html","/v3/api-docs/**").permitAll()
                .requestMatchers("/api/auth/login","/api/auth/verify","/api/auth/forgot","/api/auth/reset",
                    "/api/candidates/register","/api/recruiters/register").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/candidates/**").hasRole("CANDIDATE")
                .requestMatchers("/api/recruiter/**").hasRole("RECRUITER")
                .requestMatchers(HttpMethod.POST,"/api/jobs").hasRole("RECRUITER")
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth -> oauth.jwt(config -> config.jwtAuthenticationConverter(jwt -> {
                Account account = accounts.findById(Long.parseLong(jwt.getSubject()))
                    .filter(a -> a.enabled && Integer.toString(a.tokenVersion).equals(jwt.getClaimAsString("ver")))
                    .orElseThrow(() -> new org.springframework.security.oauth2.server.resource.InvalidBearerTokenException("Account access has changed"));
                return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + account.role)), account.id.toString());
            }))).build();
    }

    static String issue(JwtEncoder encoder, Account account) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("skillmatch").subject(account.id.toString())
            .issuedAt(now).expiresAt(now.plus(2, ChronoUnit.HOURS))
            .claim("ver", Integer.toString(account.tokenVersion)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
    }
}
