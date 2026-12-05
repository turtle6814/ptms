package com.example.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.Arrays;
import java.util.Set;
import java.util.regex.Pattern;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final Pattern ALLOWED_SUBSCRIBE_DESTINATION = Pattern.compile(
            "^/topic/event/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    private static final Set<StompCommand> ALLOWED_CLIENT_COMMANDS = Set.of(
            StompCommand.CONNECT,
            StompCommand.STOMP,
            StompCommand.SUBSCRIBE,
            StompCommand.UNSUBSCRIBE,
            StompCommand.DISCONNECT);

    @Value("${app.websocket.allowed-origins:http://localhost:3000,http://localhost:5173,http://localhost}")
    private String[] allowedOrigins;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Enable a simple memory-based message broker to carry messages back to the
        // client on destinations prefixed with /topic
        config.enableSimpleBroker("/topic");
        // Designate the /app prefix for messages that are bound for methods annotated
        // with @MessageMapping
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(normalizeOrigins(allowedOrigins));
    }

    static String[] normalizeOrigins(String[] origins) {
        return Arrays.stream(origins)
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toArray(String[]::new);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(inboundSecurityInterceptor());
    }

    static ChannelInterceptor inboundSecurityInterceptor() {
        return new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor stompAccessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (stompAccessor != null) {
                    StompCommand command = stompAccessor.getCommand();
                    if (command == null) {
                        if (SimpMessageType.HEARTBEAT.equals(stompAccessor.getMessageType())) {
                            return message;
                        }
                        throw new MessageDeliveryException(message, "Unsupported STOMP frame");
                    }
                    if (!ALLOWED_CLIENT_COMMANDS.contains(command)
                            || SimpMessageType.MESSAGE.equals(stompAccessor.getMessageType())) {
                        throw new MessageDeliveryException(message, "Clients are not permitted to send STOMP command: " + command);
                    }
                    if (StompCommand.SUBSCRIBE.equals(command)) {
                        String destination = stompAccessor.getDestination();
                        if (destination == null || !ALLOWED_SUBSCRIBE_DESTINATION.matcher(destination).matches()) {
                            throw new MessageDeliveryException(message, "Subscription destination is not allowed");
                        }
                    }
                    return message;
                }

                SimpMessageType messageType = SimpMessageHeaderAccessor.getMessageType(message.getHeaders());
                if (SimpMessageType.MESSAGE.equals(messageType)) {
                    throw new MessageDeliveryException(message, "Clients are not permitted to send messages");
                }
                return message;
            }
        };
    }
}
