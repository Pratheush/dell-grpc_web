package com.mylearning.stock_trading_client;

import com.mylearning.grpc.StockTradingServiceGrpc;
import io.grpc.ManagedChannel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.grpc.client.ChannelBuilderOptions;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.grpc.client.interceptor.security.BearerTokenAuthenticationInterceptor;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;
import java.util.Objects;

/**
 * 🔹 Flow Recap (Easy to Remember)
 * 1. User opens client (stock_trading_client) → served on port 8081.
 * 2. Client redirects to OAuth2 server (oauth_server) on port 8082.
 * 3. User logs in → OAuth2 server issues authorization code → client exchanges for token.
 * 4. Client stores token in session → attaches token to gRPC stub.
 * 5. Client calls gRPC resource server (stock_trading_server) on port 9090 with token.
 * 6. Resource server validates token → returns stock data.
 * 7. Client maps gRPC response → displays in stocks.html.
 */
@Configuration
public class StockClientConfig {

    private final SecurityContextHolderStrategy securityContextHolderStrategy = SecurityContextHolder.getContextHolderStrategy();

    /**
     * Purpose: Extracts the current user’s OAuth2 access token from the security context.
     * Steps:
     * - Gets the authenticated user from SecurityContextHolder.
     * - If it’s an OAuth2AuthenticationToken, builds an OAuth2AuthorizeRequest.
     * - Uses OAuth2AuthorizedClientManager to authorize and fetch the client.
     * - Returns the access token string.
     * Why needed: This is how you attach the user’s token to gRPC calls so the resource server can validate it.
     * @param oAuth2AuthorizedClientManager
     * @return
     */
    String token(OAuth2AuthorizedClientManager oAuth2AuthorizedClientManager){
        Authentication authenticatedUser = this.securityContextHolderStrategy.getContext().getAuthentication();
        if(authenticatedUser instanceof OAuth2AuthenticationToken oAuth2AuthenticationToken){

            String clientId = oAuth2AuthenticationToken.getAuthorizedClientRegistrationId();

            OAuth2AuthorizeRequest oAuth2AuthorizeRequest = OAuth2AuthorizeRequest.withClientRegistrationId(clientId)
                    .principal(authenticatedUser)
                    .build();

            OAuth2AuthorizedClient oAuth2AuthorizedClient = oAuth2AuthorizedClientManager.authorize(oAuth2AuthorizeRequest);

            String tokenValue = Objects.requireNonNull(oAuth2AuthorizedClient).getAccessToken().getTokenValue();
            return tokenValue;

        }
        return null;
    }

    /**
     * Purpose: Creates a gRPC blocking stub for StockTradingService.
     * Steps:
     * - Builds a BearerTokenAuthenticationInterceptor that injects the token into gRPC metadata.
     * - Configures ChannelBuilderOptions with that interceptor.
     * - Creates a ManagedChannel to localhost:9090 (your resource server).
     * - Returns a StockTradingServiceGrpc.StockTradingServiceBlockingStub.
     * Why needed: This is the bridge between your client and the gRPC resource server. It ensures every gRPC call carries the OAuth2 token.
     *
     * @param factory
     * @param oauth2AuthorizedClientManager
     * @return
     */
    @Bean
    @Lazy
    public StockTradingServiceGrpc.StockTradingServiceBlockingStub blockingStub(GrpcChannelFactory factory , OAuth2AuthorizedClientManager oauth2AuthorizedClientManager){

        BearerTokenAuthenticationInterceptor bearerTokenAuthenticationInterceptor
                = new BearerTokenAuthenticationInterceptor(() -> this.token(oauth2AuthorizedClientManager));

        ChannelBuilderOptions channelBuilderOptions = ChannelBuilderOptions
                .defaults()
                .withInterceptors(List.of(bearerTokenAuthenticationInterceptor));

        //ManagedChannel channel = factory.createChannel("localhost:9090"); // this is used when we are not using security based authentication : token
        ManagedChannel channel = factory.createChannel("localhost:9090", channelBuilderOptions);
        return StockTradingServiceGrpc.newBlockingStub(channel);
    }

    /**
     * Purpose: Configures Spring Security for the client web app.
     * Key parts:
     *  - .authorizeHttpRequests() → permits static resources and /client/ endpoint, requires authentication for others.
     *  - .sessionManagement() → sets session policy to ALWAYS (session created for each login).
     *  - .oauth2Login() → configures OAuth2 login:
     *      1. Custom login page at /oauth2/authorization/my-oidc-stock-trading-client.
     *      2. Authorization endpoint base URI /oauth2/authorization.
     *      3. Redirection endpoint /oauth2/code/*.
     *  - .oauth2Client(Customizer.withDefaults()) → enables OAuth2 client support.
     * Why needed: This ensures your client app can redirect users to the OAuth2 server, handle the authorization code flow, and store tokens in session.
     *
     * loginPage("/oauth2/authorization/my-oidc-stock-trading-client")
     * This is the client-side entry point that triggers the OAuth2 login flow.
     * When a user hits this URL, Spring Security redirects them to the authorization server (http://localhost:8082/oauth2/authorize) with the proper client ID and scopes.
     * Matches your application.properties client registration.
     *
     * authorizationEndpoint().baseUri("/oauth2/authorization")
     * This is the local client-side endpoint where Spring Security builds the authorization request before redirecting to the server.
     * It must match the loginPage prefix.
     * You also correctly set the authorizationRequestRepository() to store state in the session.
     *
     * redirectionEndpoint().baseUri("/oauth2/code/*")
     * This is the callback endpoint where the authorization server sends the authorization code.
     * It must match the redirect URI you configured in application.properties
     * "spring.security.oauth2.client.registration.my-oidc-client.redirect-uri=http://localhost:8081/login/oauth2/code/my-oidc-stock-trading-client"
     * Spring expands /oauth2/code/* to handle /login/oauth2/code/{registrationId} automatically.
     *
     * The OAuth2 Authorization Code flow requirements:
     * Login page → triggers flow.
     * Authorization endpoint → builds request.
     * Redirection endpoint → handles callback with code.
     *
     * 🔹 Easy way to remember
     * Login page = where the user starts (/oauth2/authorization/{clientId}).
     * Authorization endpoint = where Spring builds the request (/oauth2/authorization).
     * Redirection endpoint = where the server calls back (/oauth2/code/*).
     *
     * @param httpSecurity
     * @return
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity){
        return httpSecurity
                .authorizeHttpRequests(authorizationManagerRequestMatcherRegistry ->
                        authorizationManagerRequestMatcherRegistry
                                .requestMatchers("/client/","/css/**","/js/**","/images/**","/oauth2/authorization/**").permitAll()
                                .anyRequest().authenticated())
                .sessionManagement(httpSecuritySessionManagementConfigurer ->
                        httpSecuritySessionManagementConfigurer.sessionCreationPolicy(SessionCreationPolicy.ALWAYS))
                .oauth2Login(httpSecurityOAuth2LoginConfigurer ->
                        httpSecurityOAuth2LoginConfigurer.loginPage("/oauth2/authorization/my-oidc-stock-trading-client")   // ➡️ Redirect to: http://localhost:8082/oauth2/authorize
                                .authorizationEndpoint(authorizationEndpointConfig ->
                                        authorizationEndpointConfig.baseUri("/oauth2/authorization")    // 👉 Entry point for OAuth login
                                                .authorizationRequestRepository(authorizationRequestRepository()))
                                .redirectionEndpoint(redirectionEndpointConfig ->
                                        redirectionEndpointConfig.baseUri("/oauth2/code/*")))   // 👉 Handles callback from OAuth server
                .oauth2Client(Customizer.withDefaults())
                .build();
    }

    /**
     * authorizationRequestRepository()
     * Returns HttpSessionOAuth2AuthorizationRequestRepository.
     * Purpose: Stores OAuth2 authorization requests in the HTTP session.
     * Why needed: Required for the authorization_code flow to track state between request and callback.
     * @return
     */
    @Bean
    public HttpSessionOAuth2AuthorizationRequestRepository authorizationRequestRepository(){
        return new HttpSessionOAuth2AuthorizationRequestRepository();
    }
}