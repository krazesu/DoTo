package com.kraze.doto.realtime;

import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class SubscriptionRegistry {
    private record Entry(Long userId, Long workspaceId){}

    //key = sessionId|subscriptionId
    private final Map<String, Entry> subscriptions = new ConcurrentHashMap<>();

    //entries = workspaceId:userId
    private final Set<String> revoked = ConcurrentHashMap.newKeySet();

    private static String key(String sessionId, String subscriptionId){
        return sessionId + "|" + subscriptionId;
    }

    private static String revokedKey(Long workspaceId, Long userId){
        return workspaceId + ":" + userId;
    }

    public void register(String sessionId, String subscriptionId, Long userId, Long workspaceId){
        if (sessionId == null || subscriptionId == null) {
            return;
        }

        subscriptions.put(key(sessionId, subscriptionId), new Entry(userId, workspaceId));
    }

    public void unregister(String sessionId, String subscriptionId){
        if (sessionId == null || subscriptionId == null) {
            return;
        }

        subscriptions.remove(key(sessionId, subscriptionId));
    }

    //when a connection closes
    public void unregisterSession(String sessionId){
        if (sessionId == null) {
            return;
        }

        subscriptions.keySet().removeIf(k -> k.startsWith(sessionId + "|"));
    }

    //stop delivering messages for this workspace to the user
    public void revoke(Long workspaceId, Long userId){
        revoked.add(revokedKey(workspaceId, userId));
    }

    public void restore(Long workspaceId, Long userId){
        revoked.remove(revokedKey(workspaceId, userId));
    }

    public boolean isRevoked(String sessionId, String subscriptionId){
        if (sessionId == null || subscriptionId == null) {
            return false;
        }
        Entry entry = subscriptions.get(key(sessionId, subscriptionId));
        return entry != null && revoked.contains(revokedKey(entry.workspaceId(), entry.userId()));
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event){
        unregisterSession(event.getSessionId());
    }
}
