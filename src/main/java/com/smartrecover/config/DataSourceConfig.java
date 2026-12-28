package com.smartrecover.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;

/**
 * Configures PostgreSQL HikariCP DataSource from DATABASE_URL.
 * Production requires DATABASE_URL explicitly and never falls back to hardcoded local credentials.
 */
@Configuration
public class DataSourceConfig {

    private static final Logger log = LoggerFactory.getLogger(DataSourceConfig.class);
    private static final Set<String> LOCAL_PROFILES = Set.of("dev", "local", "test");

    @Value("${DATABASE_URL:}")
    private String databaseUrl;

    @Value("${DB_POOL_MAX_SIZE:5}")
    private int maxPoolSize;

    @Bean
    @Primary
    public DataSource dataSource(Environment environment) {
        HikariConfig config = new HikariConfig();

        String rawUrl = databaseUrl == null ? "" : databaseUrl.trim();
        if (!rawUrl.isEmpty()) {
            configureFromDatabaseUrl(config, rawUrl);
        } else if (isLocalProfile(environment)) {
            String host = environment.getProperty("DB_HOST", "localhost");
            String port = environment.getProperty("DB_PORT", "5432");
            String db = environment.getProperty("DB_NAME", "smartrecover");
            String user = environment.getProperty("DB_USER", "postgres");
            String password = environment.getProperty("DB_PASSWORD", "postgres");
            config.setJdbcUrl(String.format("jdbc:postgresql://%s:%s/%s", host, port, db));
            config.setUsername(user);
            config.setPassword(password);
            config.setDriverClassName("org.postgresql.Driver");
            log.info("Using local profile PostgreSQL datasource at {}:{}/{}", host, port, db);
        } else {
            throw new IllegalStateException(
                    "DATABASE_URL environment variable is required. " +
                    "Provide a PostgreSQL connection URI (postgresql://user:password@host:port/database?sslmode=require) " +
                    "or activate the 'dev'/'local' profile for local PostgreSQL defaults."
            );
        }

        config.setMaximumPoolSize(Math.max(2, Math.min(maxPoolSize, 20)));
        config.setMinimumIdle(1);
        config.setConnectionTimeout(20000);
        config.setIdleTimeout(300000);
        config.setMaxLifetime(1200000);
        config.setPoolName("smartrecover-hikari");

        return new HikariDataSource(config);
    }

    static void configureFromDatabaseUrl(HikariConfig config, String rawUrl) {
        try {
            String normalized = rawUrl;
            if (normalized.startsWith("jdbc:")) {
                normalized = normalized.substring("jdbc:".length());
            }
            String uriStr = normalized
                    .replaceFirst("^postgresql://", "http://")
                    .replaceFirst("^postgres://", "http://");

            URI uri = new URI(uriStr);
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                throw new IllegalArgumentException("Database host is missing");
            }
            int port = uri.getPort() > 0 ? uri.getPort() : 5432;
            String db = uri.getPath() == null ? "" : uri.getPath().replaceFirst("^/", "");
            if (db.isBlank()) {
                throw new IllegalArgumentException("Database name is missing");
            }

            String jdbcUrl = String.format("jdbc:postgresql://%s:%d/%s", host, port, db);
            String rawQuery = uri.getRawQuery();
            boolean hasSslMode = rawQuery != null && rawQuery.toLowerCase().contains("sslmode=");
            boolean isLocalHost = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host);

            if (rawQuery != null && !rawQuery.isBlank()) {
                jdbcUrl += "?" + rawQuery;
                if (!hasSslMode && !isLocalHost) {
                    jdbcUrl += "&sslmode=require";
                }
            } else if (!isLocalHost) {
                jdbcUrl += "?sslmode=require";
            }

            config.setJdbcUrl(jdbcUrl);
            config.setDriverClassName("org.postgresql.Driver");

            String rawUserInfo = uri.getRawUserInfo();
            if (rawUserInfo != null && !rawUserInfo.isBlank()) {
                String[] parts = rawUserInfo.split(":", 2);
                config.setUsername(decode(parts[0]));
                if (parts.length > 1) {
                    config.setPassword(decode(parts[1]));
                }
            }

            // Log host/port/db only — never log credentials or full URI
            log.info("Configured PostgreSQL datasource for host={} port={} db={}", host, port, db);
        } catch (Exception e) {
            // Intentionally do NOT include rawUrl or cause message containing credentials
            throw new IllegalStateException(
                    "Invalid DATABASE_URL format. Expected postgresql://<user>:<password>@<host>:<port>/<database>[?sslmode=require]."
            );
        }
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private boolean isLocalProfile(Environment environment) {
        return Arrays.stream(environment.getActiveProfiles())
                .anyMatch(LOCAL_PROFILES::contains);
    }
}
