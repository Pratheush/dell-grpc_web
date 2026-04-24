package com.mylearning.stock_trading_server;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.grpc.server.GlobalServerInterceptor;
import org.springframework.grpc.server.security.AuthenticationProcessInterceptor;
import org.springframework.grpc.server.security.GrpcSecurity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 🔹 Flow Recap (Easy to Remember)
 * Client (stock_trading_client) → User requests /client/AMZN.
 * Client redirects to OAuth2 server (oauth_server) → user logs in, gets token.
 * Client attaches token to gRPC stub → calls GetStockPrice on resource server (stock_trading_server).
 * Resource server validates token using JWKS from oauth_server.
 * If valid → fetches stock from DB → returns StockPriceResponse.
 * Client maps response → shows in stocks.html.
 *
 */
@Configuration
@EnableWebSecurity
public class StockTradingSecurity {

    /**
     * @GlobalServerInterceptor → This interceptor applies to all gRPC calls globally.
     * authorizeRequests() → Defines which gRPC methods require authentication:
     *      - StockTradingService/GetStockPrice → must be authenticated (requires valid JWT).
     *      - grpc.*.* → all other gRPC methods → permitAll (no authentication required) (system-level reflection or health checks).
     *      - allRequests().denyAll() → deny everything else by default.
     * oauth2ResourceServer().jwt() → Configures this gRPC server as an OAuth2 resource server that validates JWT tokens.
     * It uses the jwk-set-uri and issuer-uri from application.properties to validate tokens.
     * Why needed: This ensures only authenticated clients (with valid tokens from your oauth_server) can call GetStockPrice.
     * @param grpcSecurity
     * @return
     * @throws Exception
     */
    @Bean
    @GlobalServerInterceptor
        // this is global interceptor we can also do per channel interceptor
    AuthenticationProcessInterceptor authenticationProcessInterceptor(GrpcSecurity grpcSecurity) throws Exception{
        return grpcSecurity
                .authorizeRequests(requestMapperConfigurer ->
                        requestMapperConfigurer
                                //.methods("StockTradingService/GetStockPrice").authenticated()
                                //.methods("com.mylearning.stock_trading_server.**").authenticated()
                                .methods("com.mylearning.stock_trading_server.StockTradingService/GetStockPrice").authenticated()
                                .methods("grpc.*/*").permitAll()
                                .allRequests().denyAll()

                )
                //.httpBasic(Customizer.withDefaults()) // not using basic auth
                .oauth2ResourceServer(oAuth2ResourceServerConfigurer ->
                        oAuth2ResourceServerConfigurer.jwt(Customizer.withDefaults())) // using oauth2 resource server
                .build();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/h2-console/**").permitAll()
                        .anyRequest().authenticated()
                )
                .csrf(csrf -> csrf.disable())
                .headers(headers -> headers.frameOptions(Customizer.withDefaults()).disable()); // allow H2 console frames
        return http.build();
    }
}
