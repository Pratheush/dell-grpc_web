package com.mylearning.oauth_server;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.oauth2.server.authorization.OAuth2AuthorizationServerConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.web.SecurityFilterChain;


import java.util.Set;
import java.util.stream.Collectors;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final UserRepo userRepo;

    @Bean
    public CustomUserDetailsService customUserDetailsService() {
        return new CustomUserDetailsService(userRepo);
    }

    /**
     * You have two filter chains:
     * authorizationServerSecurityFilterChain (Order 1)
     * Purpose: Handles OAuth2 Authorization Server endpoints (/oauth2/authorize, /oauth2/token, etc.).
     * Configures:
     * - OAuth2AuthorizationServerConfigurer → sets up authorization server + OIDC support.
     * - .authorizeHttpRequests().anyRequest().authenticated() → all auth server endpoints require authentication.
     * - .csrf().ignoringRequestMatchers(...) → disables CSRF for token endpoints.
     * - .formLogin(loginPage("/login")) → uses your custom login page.
     * 👉 This chain ensures your OAuth2 server logic works correctly.
     * @param httpSecurity
     * @return
     * @throws Exception
     */
    @Bean
    @Order(1)
    public SecurityFilterChain authorizationServerSecurityFilterChain(HttpSecurity httpSecurity) throws Exception {

        // configuring what security and endpoint what we need to setup
        OAuth2AuthorizationServerConfigurer oAuth2AuthorizationServerConfigurer = new OAuth2AuthorizationServerConfigurer();

        httpSecurity
                .securityMatcher(oAuth2AuthorizationServerConfigurer.getEndpointsMatcher())
                .with(oAuth2AuthorizationServerConfigurer, oauth2AuthorizationServerConfigurer ->
                        oauth2AuthorizationServerConfigurer.oidc(Customizer.withDefaults()))
                .authorizeHttpRequests(authorizationManagerRequestMatcherRegistry ->
                        authorizationManagerRequestMatcherRegistry.anyRequest().authenticated())
                .csrf(httpSecurityCsrfConfigurer ->
                        httpSecurityCsrfConfigurer.ignoringRequestMatchers(oAuth2AuthorizationServerConfigurer.getEndpointsMatcher()))
                //.formLogin(Customizer.withDefaults());
                .formLogin(httpSecurityFormLoginConfigurer -> httpSecurityFormLoginConfigurer.loginPage("/login").permitAll());

        return httpSecurity.build();
    }

    /**
     * defaultSecurityFilterChain (Order 2)
     * Purpose: Handles your app’s normal web endpoints (like /login, static resources).
     * Configures:
     *  - .authorizeHttpRequests().requestMatchers("/login","/error","/css/**","/js/**","/image/**").permitAll() → allows login page and static files without authentication.
     *  - .formLogin(loginPage("/login").permitAll()) → ensures unauthenticated users are redirected to your custom login page.
     *  - .authenticationProvider(authenticationProvider()) → plugs in your custom user authentication logic.
     * 👉 This chain ensures your login page and static resources are accessible.
      * @param httpSecurity
     * @return
     * @throws Exception
     */
    @Bean
    @Order(2)
    public SecurityFilterChain defaultSecurityFilterChain(HttpSecurity httpSecurity) throws Exception {
        httpSecurity
                .authorizeHttpRequests(authorizationManagerRequestMatcherRegistry ->
                        authorizationManagerRequestMatcherRegistry.requestMatchers("/login", "/error", "/css/**", "/js/**", "/image/**").permitAll()
                )
                //.formLogin(Customizer.withDefaults())
                .formLogin(httpSecurityFormLoginConfigurer ->
                        httpSecurityFormLoginConfigurer.loginPage("/login").permitAll())
                .authenticationProvider(authenticationProvider());
        return httpSecurity.build();
    }

    /**
     * PasswordEncoder: BCrypt encoder for hashing passwords securely.
     * @return
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        //return PasswordEncoderFactories.createDelegatingPasswordEncoder();
        return new BCryptPasswordEncoder();
    }

    /**
     * OAuth2TokenCustomizer<JwtEncodingContext>: Adds authorities claim into JWT access tokens so resource servers know user roles.
     * @return
     */
    @Bean
    public OAuth2TokenCustomizer<JwtEncodingContext> tokenCustomizer() {
        return jwtEncodingContext -> {
            Authentication jwtEncodingContextPrincipal = jwtEncodingContext.getPrincipal();
            if (OAuth2TokenType.ACCESS_TOKEN.equals(jwtEncodingContext.getTokenType())) {
                Set<String> authorities = jwtEncodingContextPrincipal.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .collect(Collectors.toSet());
                jwtEncodingContext.getClaims().claim("authorities", authorities);
            }
        };
    }

    /**
     * AuthenticationProvider: Integrates with your custom user details service for authentication.
     * AuthenticationProvider: Uses DaoAuthenticationProvider with your CustomUserDetailsService + PasswordEncoder to authenticate users.
     * @return
     */
    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authenticationProvider = new DaoAuthenticationProvider(customUserDetailsService());
        authenticationProvider.setPasswordEncoder(passwordEncoder());
        return authenticationProvider;
    }
}
