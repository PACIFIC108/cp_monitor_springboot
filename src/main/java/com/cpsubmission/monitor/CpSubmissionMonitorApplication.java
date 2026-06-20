package com.cpsubmission.monitor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CpSubmissionMonitorApplication {
    public static void main(String[] args) {
        // Load .env variables into system properties so Spring Boot can resolve them
        try {
            java.nio.file.Path envPath = java.nio.file.Paths.get(".env");
            if (!java.nio.file.Files.exists(envPath)) {
                envPath = java.nio.file.Paths.get("../.env");
            }
            if (!java.nio.file.Files.exists(envPath)) {
                envPath = java.nio.file.Paths.get("../Backend/.env");
            }
            
            if (java.nio.file.Files.exists(envPath)) {
                java.nio.file.Files.lines(envPath)
                    .map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .forEach(line -> {
                        int delim = line.indexOf('=');
                        if (delim > 0) {
                            String key = line.substring(0, delim).trim();
                            String value = line.substring(delim + 1).trim();
                            // Strip surrounding quotes if present
                            if (value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
                                value = value.substring(1, value.length() - 1);
                            } else if (value.startsWith("'") && value.endsWith("'") && value.length() >= 2) {
                                value = value.substring(1, value.length() - 1);
                            }
                            System.setProperty(key, value);
                        }
                    });
                System.out.println("Loaded environment variables from: " + envPath.toAbsolutePath());
            } else {
                System.out.println("No .env file found. Relying on system environment variables.");
            }
        } catch (Exception e) {
            System.err.println("Note: Failed to load .env file: " + e.getMessage());
        }

        SpringApplication.run(CpSubmissionMonitorApplication.class, args);
    }
}
