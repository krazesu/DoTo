package com.kraze.doto.realtime;

import com.kraze.doto.security.JwtService;
import com.kraze.doto.user.User;
import com.kraze.doto.user.UserRepository;
import com.kraze.doto.workspace.WorkspaceMemberRepository;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;

import java.util.OptionalLong;

@Slf4j
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {
    private final JwtService jwtService;
    private final UserRepository users;
    private final WorkspaceMemberRepository members;
    private final SubscriptionRegistry registry;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel){
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null){
            return message;
        }

        switch (accessor.getCommand()){
            case CONNECT, STOMP -> authenticate(accessor);
            case SUBSCRIBE -> authorizeSubscription(accessor);
            case UNSUBSCRIBE -> registry.unregister(accessor.getSessionId(), accessor.getSubscriptionId());
            case SEND -> throw new MessagingException("Clients cannot send messages. Use the REST API");
            default -> {}
        }
        return message;
    }

    //validate JWT from CONNECT
    private void authenticate(StompHeaderAccessor accessor){
        String header = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
        if(header == null || !header.startsWith("Bearer ")){
            throw new MessagingException("Missing or malformed Authorization header");
        }
        try{
            Long userId = jwtService.extractUserId(header.substring(7).trim());
            User user = users.findById(userId)
                    .orElseThrow(() -> new MessagingException("Unknown user"));

            accessor.setUser(new StompUser(user.getId(), user.getUsername()));
        }
        catch(JwtException | IllegalArgumentException e){
            log.warn("STOMP CONNECT rejected: {}", e.toString());
            throw new MessagingException("Invalid or expired Token");
        }
    }

    private void authorizeSubscription(StompHeaderAccessor accessor){
        if(!(accessor.getUser() instanceof StompUser user)){
            throw new MessagingException("Not authenticated");
        }
        String destination = accessor.getDestination();

        if (Topics.MEMBERSHIP_QUEUE.equals(destination) || Topics.NOTIFICATIONS_QUEUE.equals(destination)) {
            return;
        }

        OptionalLong workspaceId = Topics.workspaceIdOf(destination);
        if(workspaceId.isEmpty()){
            throw new MessagingException("Unknown destination: " + destination);
        }
        if(!members.existsByWorkspaceIdAndUserId(workspaceId.getAsLong(), user.id())){
            throw new MessagingException("You are not a member of this workspace");
        }

        registry.register(accessor.getSessionId(), accessor.getSubscriptionId(), user.id(), workspaceId.getAsLong());
        log.info("User {} subscribed to {}", user.id(), destination);
    }
}
