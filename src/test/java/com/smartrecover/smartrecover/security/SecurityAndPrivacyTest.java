package com.smartrecover.smartrecover.security;

import com.smartrecover.config.DataSourceConfig;
import com.smartrecover.smartrecover.dto.FoundItemDto;
import com.smartrecover.smartrecover.dto.LostItemDto;
import com.smartrecover.smartrecover.dto.PublicUserDto;
import com.smartrecover.smartrecover.entity.FoundItem;
import com.smartrecover.smartrecover.entity.LostItem;
import com.smartrecover.smartrecover.entity.User;
import com.zaxxer.hikari.HikariConfig;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

class SecurityAndPrivacyTest {

    @Test
    void jwtUtil_rejectsMissingAndShortSecret() {
        JwtUtil missing = new JwtUtil();
        ReflectionTestUtils.setField(missing, "secret", "");
        ReflectionTestUtils.setField(missing, "expirationTime", 60000L);
        assertThrows(IllegalStateException.class, missing::validateConfiguration);

        JwtUtil tooShort = new JwtUtil();
        ReflectionTestUtils.setField(tooShort, "secret", "short-secret");
        ReflectionTestUtils.setField(tooShort, "expirationTime", 60000L);
        assertThrows(IllegalStateException.class, tooShort::validateConfiguration);
    }

    @Test
    void jwtUtil_generatesValidatesAndRejectsExpiredToken() {
        JwtUtil valid = new JwtUtil();
        ReflectionTestUtils.setField(valid, "secret", "A".repeat(48));
        ReflectionTestUtils.setField(valid, "expirationTime", 60000L);
        valid.validateConfiguration();

        String token = valid.generateToken("alice@campus.edu");
        assertTrue(valid.validateToken(token, "alice@campus.edu"));
        assertFalse(valid.validateToken(token, "bob@campus.edu"));
        assertFalse(valid.validateToken("invalid.token.value", "alice@campus.edu"));

        JwtUtil expired = new JwtUtil();
        ReflectionTestUtils.setField(expired, "secret", "A".repeat(48));
        ReflectionTestUtils.setField(expired, "expirationTime", -1000L);
        String expiredToken = expired.generateToken("alice@campus.edu");
        assertFalse(valid.validateToken(expiredToken, "alice@campus.edu"));
    }

    @Test
    void dataSourceConfig_parsesPostgresUrlAddsSslAndRedactsErrorSecrets() throws Exception {
        HikariConfig config = new HikariConfig();
        Method m = DataSourceConfig.class.getDeclaredMethod("configureFromDatabaseUrl", HikariConfig.class, String.class);
        m.setAccessible(true);

        m.invoke(null, config, "postgresql://dbuser:p%40ss@db.example.com:5432/smartrecover");
        assertEquals("jdbc:postgresql://db.example.com:5432/smartrecover?sslmode=require", config.getJdbcUrl());
        assertEquals("dbuser", config.getUsername());
        assertEquals("p@ss", config.getPassword());

        try {
            m.invoke(null, new HikariConfig(), "postgresql://secretUser:superSecretPass@bad host/db");
            fail("Expected IllegalStateException");
        } catch (java.lang.reflect.InvocationTargetException e) {
            String msg = e.getCause().getMessage();
            assertFalse(msg.contains("superSecretPass"));
            assertFalse(msg.contains("secretUser"));
        }
    }

    @Test
    void publicDtos_neverExposeSensitiveUserFields() {
        User user = new User();
        user.setId(5L);
        user.setName("Alice");
        user.setEmail("alice@campus.edu");
        user.setPassword("hashed-secret");
        user.setPhone("555-9999");
        user.setRegNo("REG-42");
        user.setRole("ADMIN");

        LostItem lost = new LostItem();
        lost.setId(1L);
        lost.setItemName("Laptop");
        lost.setReportedBy(user);

        FoundItem found = new FoundItem();
        found.setId(2L);
        found.setItemName("Laptop");
        found.setReportedBy(user);

        LostItemDto lostDto = LostItemDto.from(lost);
        FoundItemDto foundDto = FoundItemDto.from(found);
        PublicUserDto pub = lostDto.reportedBy();

        assertEquals(5L, pub.id());
        assertEquals("Alice", pub.name());
        assertEquals(PublicUserDto.class, foundDto.reportedBy().getClass());
        String serialized = pub.toString();
        assertFalse(serialized.contains("alice@campus.edu"));
        assertFalse(serialized.contains("hashed-secret"));
        assertFalse(serialized.contains("555-9999"));
        assertFalse(serialized.contains("REG-42"));
    }
}
