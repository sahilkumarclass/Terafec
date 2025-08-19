package com.sahilkumar.pathfinderaibackend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.lang.NonNull;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(@NonNull MessageBrokerRegistry config) {
        // Enables a simple in-memory broker for topics
        config.enableSimpleBroker("/topic");
        // Prefix for client to send messages to server annotated methods
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(@NonNull StompEndpointRegistry registry) {
        // Endpoint for websocket handshake + SockJS fallback
        registry.addEndpoint("/ws-sim")
                .setAllowedOriginPatterns("http://localhost:8000", "http://127.0.0.1:8000", "null", "*")
                .withSockJS();
    }
}

