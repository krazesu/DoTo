package com.kraze.doto.security;

import com.kraze.doto.user.User;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {
    private static final String SECRET = "test-secret-test-secret-test-secret-0123456789";

    private final JwtService jwtService = new JwtService(SECRET, 15);

    private User user(Long id){
        User u = new User();
        u.setId(id);
        u.setUsername("kraze");
        return u;
    }

    @Test
    void generatedToken_containsTheUserId(){
        String token = jwtService.generateToken(user(42L));

        assertEquals(42L, jwtService.extractUserId(token));
    }

    @Test
    void tamperedToken_isRejected(){
        String token = jwtService.generateToken(user(42L)) + "x";

        assertThrows(JwtException.class, ()-> jwtService.extractUserId(token));
    }

    @Test
    void expiredToken_isRejected(){
        JwtService shortLived = new JwtService(SECRET, -1);
        String token = shortLived.generateToken(user(42L));

        assertThrows(JwtException.class, ()-> jwtService.extractUserId(token));
    }

    @Test
    void tokenSignedWIthAnotherSecret_isRejected(){
        JwtService other = new JwtService("another-secret-another-secret-another-secret-99", 15);
        String token = other.generateToken(user(42L));

        assertThrows(JwtException.class, ()-> jwtService.extractUserId(token));
    }
}
