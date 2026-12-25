package com.bidlive.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Normalizes Render/Neon postgres:// or postgresql:// DATABASE_URL values into Spring Boot JDBC properties.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String databaseUrl = environment.getProperty("DATABASE_URL");
        if (databaseUrl == null || databaseUrl.isBlank()) {
            return;
        }

        if (databaseUrl.startsWith("jdbc:")) {
            Map<String, Object> props = new HashMap<>();
            props.put("spring.datasource.url", databaseUrl);
            environment.getPropertySources().addFirst(new MapPropertySource("bidliveDatabaseUrl", props));
            return;
        }

        if (databaseUrl.startsWith("postgres://") || databaseUrl.startsWith("postgresql://")) {
            URI uri = URI.create(databaseUrl);
            String host = uri.getHost();
            int port = uri.getPort() > 0 ? uri.getPort() : 5432;
            String path = uri.getPath();
            String query = uri.getQuery();

            StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://")
                    .append(host)
                    .append(":")
                    .append(port)
                    .append(path != null ? path : "");
            if (query != null && !query.isBlank()) {
                jdbcUrl.append("?").append(query);
            }

            Map<String, Object> props = new HashMap<>();
            props.put("spring.datasource.url", jdbcUrl.toString());

            String userInfo = uri.getRawUserInfo();
            if (userInfo != null && !userInfo.isBlank()) {
                String[] parts = userInfo.split(":", 2);
                String existingUser = environment.getProperty("DATABASE_USERNAME");
                if (existingUser == null || existingUser.isBlank()) {
                    props.put("spring.datasource.username", URLDecoder.decode(parts[0], StandardCharsets.UTF_8));
                }
                if (parts.length > 1) {
                    String existingPass = environment.getProperty("DATABASE_PASSWORD");
                    if (existingPass == null || existingPass.isBlank()) {
                        props.put("spring.datasource.password", URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
                    }
                }
            }

            environment.getPropertySources().addFirst(new MapPropertySource("bidliveDatabaseUrl", props));
        }
    }
}
