package com.kraze.doto.realtime;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RevokedSubscriptionInterceptor implements ChannelInterceptor {
    private final SubscriptionRegistry registry;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel){
        MessageHeaders headers = message.getHeaders();
        if(SimpMessageHeaderAccessor.getMessageType(headers) != SimpMessageType.MESSAGE){
            return message;
        }

        String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(headers);
        return registry.isRevoked(sessionId, subscriptionId)? null: message;
    }

}
