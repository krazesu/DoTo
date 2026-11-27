package com.kraze.doto.realtime;

import java.security.Principal;

public record StompUser(Long id, String username) implements Principal {

    @Override
    public String getName() {
        return String.valueOf(id);
    }
}
