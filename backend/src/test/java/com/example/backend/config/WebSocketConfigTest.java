package com.example.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.OriginHandshakeInterceptor;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class WebSocketConfigTest {

    private final ChannelInterceptor interceptor = WebSocketConfig.inboundSecurityInterceptor();
    private final MessageChannel channel = mock(MessageChannel.class);

    @Test
    void blocksClientSendToTopicDestination() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/topic/event/" + UUID.randomUUID());
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(message, channel));
    }

    @Test
    void blocksClientSendToAppDestination() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/app/anything");
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(message, channel));
    }

    @Test
    void blocksForgedStompMessageAndDisallowedCommands() {
        for (StompCommand command : new StompCommand[]{
                StompCommand.MESSAGE,
                StompCommand.BEGIN,
                StompCommand.COMMIT,
                StompCommand.ABORT,
                StompCommand.ACK,
                StompCommand.NACK,
                StompCommand.ERROR,
                StompCommand.CONNECTED
        }) {
            StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
            accessor.setDestination("/topic/event/" + UUID.randomUUID());
            Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

            assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(message, channel),
                    "Expected STOMP command to be blocked: " + command);
        }

        SimpMessageHeaderAccessor rawMessageAccessor = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        rawMessageAccessor.setDestination("/topic/event/" + UUID.randomUUID());
        Message<byte[]> rawMessage = MessageBuilder.createMessage(new byte[0], rawMessageAccessor.getMessageHeaders());
        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(rawMessage, channel));
    }

    @Test
    void allowsSubscribeToEventTopic() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/event/" + UUID.randomUUID());
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertSame(message, interceptor.preSend(message, channel));
    }

    @Test
    void blocksSubscribeToDisallowedOrNonUuidDestinations() {
        for (String destination : new String[]{
                "/topic/other",
                "/topic/event/*",
                "/topic/event/",
                "/topic/event/not-a-uuid",
                "/topic/event/abc123",
                null
        }) {
            StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
            if (destination != null) {
                accessor.setDestination(destination);
            }
            Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

            assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(message, channel),
                    "Expected subscription destination to be blocked: " + destination);
        }
    }

    @Test
    void allowsLifecycleCommandsAndHeartbeatFrames() {
        for (StompCommand command : new StompCommand[]{
                StompCommand.CONNECT,
                StompCommand.STOMP,
                StompCommand.UNSUBSCRIBE,
                StompCommand.DISCONNECT
        }) {
            StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
            Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
            assertSame(message, interceptor.preSend(message, channel));
        }

        StompHeaderAccessor stompHeartbeat = StompHeaderAccessor.createForHeartbeat();
        Message<byte[]> stompHeartbeatMessage = MessageBuilder.createMessage(new byte[0], stompHeartbeat.getMessageHeaders());
        assertSame(stompHeartbeatMessage, interceptor.preSend(stompHeartbeatMessage, channel));

        Message<byte[]> plainHeartbeatMessage = MessageBuilder.withPayload(new byte[0]).build();
        assertSame(plainHeartbeatMessage, interceptor.preSend(plainHeartbeatMessage, channel));
    }

    @Test
    void configuredInternalProxiesAndSameOriginHttpsHandshakeWorkSecurely() throws Exception {
        // Load actual application.properties to verify native proxy strategy + regex escaping
        Properties props = new Properties();
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("application.properties")) {
            props.load(in);
        }
        assertEquals("native", props.getProperty("server.forward-headers-strategy"));

        Pattern internalProxies = Pattern.compile(props.getProperty("server.tomcat.remoteip.internal-proxies"));
        for (String trusted : new String[]{
                "10.0.1.5", "172.18.0.2", "192.168.1.10", "100.64.0.12", "100.127.255.1", "127.0.0.1", "::1"
        }) {
            assertTrue(internalProxies.matcher(trusted).matches(), "Expected internal proxy to match: " + trusted);
        }
        for (String untrusted : new String[]{"203.0.113.42", "100.63.0.1", "100.128.0.1", "172.32.0.1"}) {
            assertFalse(internalProxies.matcher(untrusted).matches(), "Expected public IP to be rejected: " + untrusted);
        }

        String[] defaultOrigins = WebSocketConfig.normalizeOrigins(
                new String[]{"http://localhost:3000", "http://localhost:5173", "http://localhost"});
        OriginHandshakeInterceptor handshakeInterceptor = new OriginHandshakeInterceptor(List.of(defaultOrigins));
        WebSocketHandler wsHandler = mock(WebSocketHandler.class);

        // Once RemoteIpValve applies X-Forwarded-Proto=https, same-origin Render wss:// handshakes succeed
        MockHttpServletRequest renderReq = new MockHttpServletRequest("GET", "/ws");
        renderReq.setScheme("https");
        renderReq.setServerName("ptms-app.onrender.com");
        renderReq.setServerPort(443);
        renderReq.addHeader("Host", "ptms-app.onrender.com");
        renderReq.addHeader("Origin", "https://ptms-app.onrender.com");

        MockHttpServletResponse renderRes = new MockHttpServletResponse();
        boolean allowed = handshakeInterceptor.beforeHandshake(
                new ServletServerHttpRequest(renderReq),
                new ServletServerHttpResponse(renderRes),
                wsHandler,
                new HashMap<>());
        assertTrue(allowed, "Same-origin HTTPS WebSocket handshake behind proxy should succeed");

        // Cross-origin attacker must still be rejected with 403
        MockHttpServletRequest evilReq = new MockHttpServletRequest("GET", "/ws");
        evilReq.setScheme("https");
        evilReq.setServerName("ptms-app.onrender.com");
        evilReq.setServerPort(443);
        evilReq.addHeader("Host", "ptms-app.onrender.com");
        evilReq.addHeader("Origin", "https://evil.example");

        MockHttpServletResponse evilRes = new MockHttpServletResponse();
        boolean evilAllowed = handshakeInterceptor.beforeHandshake(
                new ServletServerHttpRequest(evilReq),
                new ServletServerHttpResponse(evilRes),
                wsHandler,
                new HashMap<>());
        assertFalse(evilAllowed, "Cross-origin WebSocket handshake must be rejected");
        assertEquals(HttpStatus.FORBIDDEN.value(), evilRes.getStatus());
    }
}
