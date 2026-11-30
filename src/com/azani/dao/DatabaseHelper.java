package com.azani.dao;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Creates JDBC connections using environment variables or the project .env file. */
public final class DatabaseHelper {
    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/azani_isp";

    private DatabaseHelper() {}

    public static Connection getConnection() throws SQLException {
        Map<String, String> fileSettings;
        try {
            fileSettings = readEnvFile(Path.of(".env"));
        } catch (IOException e) {
            throw new SQLException("Could not read the .env database settings file.", e);
        }

        String url = setting("DB_URL", fileSettings, DEFAULT_URL);
        String user = setting("DB_USER", fileSettings, null);
        String password = setting("DB_PASSWORD", fileSettings, null);
        if (user == null || password == null) {
            throw new SQLException("Database credentials are missing. Set DB_USER and DB_PASSWORD in the environment or .env file.");
        }

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return DriverManager.getConnection(url, user, password);
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL JDBC Driver is missing from the classpath.", e);
        }
    }

    private static String setting(String key, Map<String, String> fileSettings, String defaultValue) {
        String value = System.getenv(key);
        if (value != null && !value.isBlank()) return value.trim();
        value = fileSettings.get(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    /** Reads simple KEY=value entries; environment variables override these values. */
    private static Map<String, String> readEnvFile(Path path) throws IOException {
        Map<String, String> settings = new HashMap<>();
        if (!Files.isRegularFile(path)) return settings;

        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        for (String line : lines) {
            String entry = line.trim();
            if (entry.isEmpty() || entry.startsWith("#")) continue;
            int separator = entry.indexOf('=');
            if (separator <= 0) continue;

            String key = entry.substring(0, separator).trim();
            String value = entry.substring(separator + 1).trim();
            if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
                    || (value.startsWith("'") && value.endsWith("'")))) {
                value = value.substring(1, value.length() - 1);
            }
            settings.put(key, value);
        }
        return settings;
    }
}
