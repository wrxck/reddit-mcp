package com.reddit.mcp;

import java.io.IOException;
import java.nio.file.Path;

final class ClaudeRegistration {

    private static final String MCP_SERVER_NAME = "reddit";

    private ClaudeRegistration() {}

    static void register(String claudeBinary) throws IOException, InterruptedException {
        if (claudeBinary == null || claudeBinary.isBlank()) {
            claudeBinary = findClaudeBinary();
        }

        if (claudeBinary == null) {
            System.err.println("[skip] Claude Code binary not found. Register manually:");
            printManualRegistration();
            return;
        }

        if (isAlreadyRegistered(claudeBinary)) {
            System.err.println("[skip] Already registered with Claude Code");
            return;
        }

        String jarPath = resolveJarPath();
        System.err.println("Registering with Claude Code...");

        var process = new ProcessBuilder(
                claudeBinary, "mcp", "add",
                "--scope", "user",
                "--transport", "stdio",
                MCP_SERVER_NAME, "--",
                "java", "-jar", jarPath)
                .inheritIO()
                .start();

        int exitCode = process.waitFor();
        if (exitCode == 0) {
            System.err.println("[done] Registered as '" + MCP_SERVER_NAME + "'");
        } else {
            System.err.println("[fail] Registration failed (exit " + exitCode + "). Register manually:");
            printManualRegistration();
        }
    }

    private static String findClaudeBinary() {
        String[] candidates = {
                "claude",
                System.getProperty("user.home") + "/.local/bin/claude",
                "/usr/local/bin/claude",
                "/usr/bin/claude"
        };
        for (String candidate : candidates) {
            try {
                var process = new ProcessBuilder(candidate, "--version")
                        .redirectErrorStream(true)
                        .start();
                int exit = process.waitFor();
                if (exit == 0) return candidate;
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static boolean isAlreadyRegistered(String claudeBinary) {
        try {
            var process = new ProcessBuilder(claudeBinary, "mcp", "list")
                    .redirectErrorStream(true)
                    .start();
            String output = new String(process.getInputStream().readAllBytes());
            process.waitFor();
            return output.contains(MCP_SERVER_NAME + ":");
        } catch (Exception e) {
            return false;
        }
    }

    static String resolveJarPath() {
        String jarPath = ClaudeRegistration.class.getProtectionDomain()
                .getCodeSource().getLocation().getPath();
        if (jarPath.endsWith(".jar")) {
            return Path.of(jarPath).toAbsolutePath().toString();
        }
        return Path.of("target", "reddit-mcp-1.0.0.jar").toAbsolutePath().toString();
    }

    private static void printManualRegistration() {
        String jarPath = resolveJarPath();
        System.err.println("  claude mcp add --scope user --transport stdio reddit -- \\");
        System.err.println("    java -jar " + jarPath);
    }
}
