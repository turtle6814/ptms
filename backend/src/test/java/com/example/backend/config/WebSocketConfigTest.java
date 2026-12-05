package com.example.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
    void allowsSubscribeToEventTopic() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/event/" + UUID.randomUUID());
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertSame(message, interceptor.preSend(message, channel));
    }

    @Test
    void blocksSubscribeToDisallowedOrWildcardDestinations() {
        for (String destination : new String[]{"/topic/other", "/topic/event/*", "/topic/event/", null}) {
            StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
            if (destination != null) {
                accessor.setDestination(destination);
            }
            Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

            assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(message, channel));
        }
    }

    @Test
    void allowsConnectAndHeartbeatFrames() {
        StompHeaderAccessor connectAccessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<byte[]> connectMessage = MessageBuilder.createMessage(new byte[0], connectAccessor.getMessageHeaders());
        assertSame(connectMessage, interceptor.preSend(connectMessage, channel));

        Message<byte[]> heartbeatMessage = MessageBuilder.withPayload(new byte[0]).build();
        assertSame(heartbeatMessage, interceptor.preSend(heartbeatMessage, channel));
    }
}
