package com.cinema.booking.security;

import com.cinema.booking.entity.Role;
import com.cinema.booking.entity.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private String secret;
    private User user;

    @BeforeEach
    void setUp() {
        secret = Encoders.BASE64.encode(Jwts.SIG.HS256.key().build().getEncoded());
        user = new User();
        user.setEmail("a@b.com");
        user.setRole(Role.CUSTOMER);
    }

    @Test
    void generatedTokenIsValidAndContainsUsername() {
        JwtService jwt = new JwtService(secret, 60_000);
        String token = jwt.generateToken(user);
        assertEquals("a@b.com", jwt.extractUsername(token));
        assertTrue(jwt.isValid(token, user));
    }

    @Test
    void expiredTokenIsInvalid() {
        JwtService jwt = new JwtService(secret, -1000);
        assertFalse(jwt.isValid(jwt.generateToken(user), user));
    }

    @Test
    void tamperedTokenIsInvalid() {
        JwtService jwt = new JwtService(secret, 60_000);
        String token = jwt.generateToken(user);
        assertFalse(jwt.isValid(token.substring(0, token.length() - 3) + "abc", user));
    }

    @Test
    void tokenForAnotherUserIsInvalid() {
        JwtService jwt = new JwtService(secret, 60_000);
        String token = jwt.generateToken(user);
        User other = new User();
        other.setEmail("x@y.com");
        other.setRole(Role.CUSTOMER);
        assertFalse(jwt.isValid(token, other));
    }
}
