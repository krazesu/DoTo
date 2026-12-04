package com.kraze.doto.auth;

import com.kraze.doto.common.exception.ConflictException;
import com.kraze.doto.security.JwtService;
import com.kraze.doto.user.User;
import com.kraze.doto.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {
    @Mock UserRepository users;
    @Mock PasswordEncoder encoder;
    @Mock JwtService jwt;
    @InjectMocks AuthService authService;

    @Test
    void register_savesUserWithHashedPasswordAndNormalizedUsername() {
        when(users.existsByUsername("kraze")).thenReturn(false);
        when(encoder.encode("password123")).thenReturn("hashed");
        when(jwt.generateToken(any(User.class))).thenReturn("token-123");

        AuthResponse response = authService.register(new RegisterRequest("kraze", "password123", "Kriz Greg"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(users).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("kraze", saved.getUsername());
        assertEquals("hashed", saved.getPasswordHash());
        assertEquals("Kriz Greg", saved.getDisplayName());
        assertEquals("token-123", response.accessToken());
    }

    @Test
    void register_withTakenUsername_throwsConflictAndSavesNothing() {
        when(users.existsByUsername("kraze")).thenReturn(true);

        assertThrows(ConflictException.class, () -> authService.register(new RegisterRequest("kraze", "password123", "Kriz Greg")));
        verify(users, never()).save(any());
    }

    @Test
    void login_withCorrectPassword_returnsToken(){
        User user = new User();
        user.setUsername("kraze");
        user.setPasswordHash("hashed");
        when(users.findByUsername("kraze")).thenReturn(Optional.of(user));
        when(encoder.matches("password123", "hashed")).thenReturn(true);
        when(jwt.generateToken(any(User.class))).thenReturn("token-123");

        AuthResponse response = authService.login(new LoginRequest("kraze", "password123"));

        assertEquals("token-123", response.accessToken());
    }

    @Test
    void login_withWrongPassword_throwsBadCredentials() {
        User user = new User();
        user.setUsername("kraze");
        user.setPasswordHash("hashed");
        when(users.findByUsername("kraze")).thenReturn(Optional.of(user));
        when(encoder.matches("wrong", "hashed")).thenReturn(false);

        assertThrows(BadCredentialsException.class, () -> authService.login(new LoginRequest("kraze", "wrong")));
    }

    @Test
    void login_withUnknownUsername_throwsBadCredentials() {
        when(users.findByUsername("unknown")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class, () -> authService.login(new LoginRequest("unknown", "wrong")));
    }
}
