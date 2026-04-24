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

@Configuration
public class StockClientConfig {

    private final SecurityContextHolderStrategy securityContextHolderStrategy = SecurityContextHolder.getContextHolderStrategy();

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
                        httpSecurityOAuth2LoginConfigurer.loginPage("/oauth2/authorization/my-oidc-stock-trading-client")
                                .authorizationEndpoint(authorizationEndpointConfig ->
                                        authorizationEndpointConfig.baseUri("/oauth2/authorization")
                                                .authorizationRequestRepository(authorizationRequestRepository()))
                                .redirectionEndpoint(redirectionEndpointConfig ->
                                        redirectionEndpointConfig.baseUri("/oauth2/code/*")))
                .oauth2Client(Customizer.withDefaults())
                .build();
    }


    @Bean
    public HttpSessionOAuth2AuthorizationRequestRepository authorizationRequestRepository(){
        return new HttpSessionOAuth2AuthorizationRequestRepository();
    }
}