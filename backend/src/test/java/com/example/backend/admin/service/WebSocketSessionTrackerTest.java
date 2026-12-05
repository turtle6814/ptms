package com.example.backend.admin.service;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WebSocketSessionTrackerTest {

    @Test
    void tracksUniqueConnectedSessionsAndHandlesDuplicateDisconnects() {
        WebSocketSessionTracker tracker = new WebSocketSessionTracker();
        assertEquals(0, tracker.getActiveConnectionCount());

        tracker.handleSessionConnected(new SessionConnectedEvent(this, stompFrame(StompCommand.CONNECTED, "s1")));
        tracker.handleSessionConnected(new SessionConnectedEvent(this, stompFrame(StompCommand.CONNECTED, "s2")));
        assertEquals(2, tracker.getActiveConnectionCount());

        tracker.handleSessionDisconnected(
                new SessionDisconnectEvent(this, stompFrame(StompCommand.DISCONNECT, "s1"), "s1", CloseStatus.NORMAL));
        tracker.handleSessionDisconnected(
                new SessionDisconnectEvent(this, stompFrame(StompCommand.DISCONNECT, "s1"), "s1", CloseStatus.NORMAL));
        assertEquals(1, tracker.getActiveConnectionCount());
    }

    private Message<byte[]> stompFrame(StompCommand command, String sessionId) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId(sessionId);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
