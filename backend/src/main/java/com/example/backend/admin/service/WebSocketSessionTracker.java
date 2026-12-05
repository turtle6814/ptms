package com.example.backend.admin.service;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class WebSocketSessionTracker {

    private final Set<String> activeSessionIds = ConcurrentHashMap.newKeySet();

    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        if (accessor.getSessionId() != null) {
            activeSessionIds.add(accessor.getSessionId());
        }
    }

    @EventListener
    public void handleSessionDisconnected(SessionDisconnectEvent event) {
        if (event.getSessionId() != null) {
            activeSessionIds.remove(event.getSessionId());
        }
    }

    public int getActiveConnectionCount() {
        return activeSessionIds.size();
    }
}
