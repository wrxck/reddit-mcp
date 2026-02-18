package com.reddit.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.Console;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

final class RedditAuth {

    private static final Logger log = LoggerFactory.getLogger(RedditAuth.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String SCOPES = "identity read submit vote save history mysubreddits";

    static final Path CONFIG_DIR;
    static final Path CONFIG_FILE;
    static final Path TOKENS_FILE;

    static {
        String home = System.getProperty("user.home");
        if (home == null || home.isBlank()) {
            throw new IllegalStateException("user.home system property is not set");
        }
        CONFIG_DIR = Path.of(home, ".reddit-mcp");
        CONFIG_FILE = CONFIG_DIR.resolve("config.properties");
        TOKENS_FILE = CONFIG_DIR.resolve("tokens.json");
    }

    private RedditAuth() {}

    record Config(String clientId, int callbackPort) {}

    record Tokens(String accessToken, String refreshToken, long expiresAtEpochMs) {}

    static Config getConfig() {
        if (!Files.exists(CONFIG_FILE)) {
            throw new IllegalStateException(
                    "Config not found at " + CONFIG_FILE + ". Run with --init to set up.");
        }
        var props = new Properties();
        try (var reader = Files.newBufferedReader(CONFIG_FILE)) {
            props.load(reader);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read config: " + e.getMessage(), e);
        }
        String clientId = props.getProperty("clientId");
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalStateException("Missing clientId in config. Run with --init to reconfigure.");
        }
        int callbackPort = Integer.parseInt(props.getProperty("callbackPort", "0"));
        return new Config(clientId.trim(), callbackPort);
    }

    static Tokens getTokens() {
        if (!Files.exists(TOKENS_FILE)) {
            throw new IllegalStateException(
                    "No tokens found. Run with --auth to authenticate.");
        }
        try {
            var node = OBJECT_MAPPER.readTree(Files.readString(TOKENS_FILE));
            return new Tokens(
                    node.get("accessToken").asText(),
                    node.get("refreshToken").asText(),
                    node.get("expiresAtEpochMs").asLong());
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read tokens: " + e.getMessage(), e);
        }
    }

    static void saveTokens(Tokens tokens) throws IOException {
        ensureConfigDir();
        ObjectNode node = OBJECT_MAPPER.createObjectNode();
        node.put("accessToken", tokens.accessToken());
        node.put("refreshToken", tokens.refreshToken());
        node.put("expiresAtEpochMs", tokens.expiresAtEpochMs());
        Files.writeString(TOKENS_FILE, OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(node));
        Files.setPosixFilePermissions(TOKENS_FILE, PosixFilePermissions.fromString("rw-------"));
    }

    static void init(String claudeBinary) throws Exception {
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("No console available. Run --init from an interactive terminal.");
        }

        System.err.println("Reddit MCP Server — Setup");
        System.err.println("=========================");

        if (Files.exists(CONFIG_FILE)) {
            System.err.println("[skip] Config already exists at " + CONFIG_FILE);
        } else {
            setupConfig(console);
        }

        ClaudeRegistration.register(claudeBinary);

        if (!Files.exists(TOKENS_FILE)) {
            System.err.println();
            System.err.println("No tokens found — starting OAuth flow...");
            auth();
        } else {
            System.err.println("[skip] Tokens already exist at " + TOKENS_FILE);
        }

        System.err.println("Done. Restart Claude Code to use the reddit tools.");
    }

    static void auth() throws Exception {
        Config config = getConfig();
        var callbackFuture = new CompletableFuture<Map<String, String>>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", config.callbackPort()), 0);
        int port = server.getAddress().getPort();
        String redirectUri = "http://localhost:" + port + "/callback";

        byte[] stateBytes = new byte[16];
        new SecureRandom().nextBytes(stateBytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(stateBytes);

        server.createContext("/callback", exchange -> {
            try {
                Map<String, String> params = parseQuery(exchange.getRequestURI().getQuery());
                String html = """
                        <html><body style="font-family:sans-serif;text-align:center;padding:60px">
                        <h2>Reddit MCP — Authorisation Complete</h2>
                        <p>You can close this tab.</p>
                        </body></html>""";
                byte[] body = html.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.getResponseBody().close();
                callbackFuture.complete(params);
            } catch (Exception e) {
                callbackFuture.completeExceptionally(e);
            }
        });

        server.start();
        log.info("OAuth callback server listening on port {}", port);

        String authUrl = "https://www.reddit.com/api/v1/authorize"
                + "?client_id=" + config.clientId()
                + "&response_type=code"
                + "&state=" + state
                + "&redirect_uri=" + redirectUri
                + "&duration=permanent"
                + "&scope=" + SCOPES.replace(" ", "%20");

        System.err.println("Opening browser for Reddit authorisation...");
        System.err.println("If the browser doesn't open, visit:");
        System.err.println(authUrl);

        try {
            Desktop.getDesktop().browse(URI.create(authUrl));
        } catch (Exception e) {
            log.warn("Could not open browser automatically: {}", e.getMessage());
        }

        try {
            Map<String, String> params = callbackFuture.get(2, TimeUnit.MINUTES);

            if (params.containsKey("error")) {
                throw new IllegalStateException("OAuth error: " + params.get("error"));
            }

            String returnedState = params.get("state");
            if (!state.equals(returnedState)) {
                throw new SecurityException("OAuth state mismatch — possible CSRF attack");
            }

            String code = params.get("code");
            if (code == null || code.isBlank()) {
                throw new IllegalStateException("No authorisation code received");
            }

            exchangeCodeForTokens(config.clientId(), code, redirectUri);
            System.err.println("[done] Tokens saved to " + TOKENS_FILE);
        } finally {
            server.stop(1);
        }
    }

    static Tokens refreshAccessToken(String clientId, String refreshToken) throws Exception {
        String body = "grant_type=refresh_token&refresh_token=" + refreshToken;
        String basicAuth = Base64.getEncoder()
                .encodeToString((clientId + ":").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://www.reddit.com/api/v1/access_token"))
                .header("Authorization", "Basic " + basicAuth)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("User-Agent", "java:io.github.wrxck.reddit-mcp:v1.0.0")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IOException("Token refresh failed (HTTP " + response.statusCode() + "): " + response.body());
        }

        var node = OBJECT_MAPPER.readTree(response.body());
        if (node.has("error")) {
            throw new IOException("Token refresh error: " + node.get("error").asText());
        }

        String newAccessToken = node.get("access_token").asText();
        int expiresIn = node.get("expires_in").asInt();
        long expiresAtMs = Instant.now().plusSeconds(expiresIn).toEpochMilli();

        return new Tokens(newAccessToken, refreshToken, expiresAtMs);
    }

    private static void exchangeCodeForTokens(String clientId, String code, String redirectUri)
            throws Exception {
        String body = "grant_type=authorization_code"
                + "&code=" + code
                + "&redirect_uri=" + redirectUri;

        String basicAuth = Base64.getEncoder()
                .encodeToString((clientId + ":").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://www.reddit.com/api/v1/access_token"))
                .header("Authorization", "Basic " + basicAuth)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("User-Agent", "java:io.github.wrxck.reddit-mcp:v1.0.0")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IOException("Token exchange failed (HTTP " + response.statusCode() + "): " + response.body());
        }

        var node = OBJECT_MAPPER.readTree(response.body());
        if (node.has("error")) {
            throw new IOException("Token exchange error: " + node.get("error").asText());
        }

        String accessToken = node.get("access_token").asText();
        String refreshToken = node.get("refresh_token").asText();
        int expiresIn = node.get("expires_in").asInt();
        long expiresAtMs = Instant.now().plusSeconds(expiresIn).toEpochMilli();

        saveTokens(new Tokens(accessToken, refreshToken, expiresAtMs));
    }

    private static void setupConfig(Console console) throws IOException {
        int port = findAvailablePort();
        String redirectUri = "http://localhost:" + port + "/callback";

        System.err.println("1. Go to https://www.reddit.com/prefs/apps/");
        System.err.println("2. Fill in the form:");
        System.err.println("     name:         MCP");
        System.err.println("     type:         select 'installed app'");
        System.err.println("     description:  (leave blank)");
        System.err.println("     about url:    (leave blank)");
        System.err.println("     redirect uri: " + redirectUri);
        System.err.println("3. Click 'create app'");
        System.err.println("4. Copy the client ID shown under the app name");
        System.err.println();

        String clientId = prompt(console, "Client ID: ");
        if (clientId.isBlank()) {
            throw new IllegalArgumentException("Client ID is required");
        }

        ensureConfigDir();

        var props = new Properties();
        props.setProperty("clientId", clientId);
        props.setProperty("callbackPort", String.valueOf(port));
        try (var writer = Files.newBufferedWriter(CONFIG_FILE)) {
            props.store(writer, "Reddit MCP Server Configuration");
        }
        Files.setPosixFilePermissions(CONFIG_FILE, PosixFilePermissions.fromString("rw-------"));
        System.err.println("[done] Config saved to " + CONFIG_FILE);
    }

    private static int findAvailablePort() throws IOException {
        try (var socket = new java.net.ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    static void ensureConfigDir() throws IOException {
        if (!Files.exists(CONFIG_DIR)) {
            Files.createDirectories(CONFIG_DIR);
            Files.setPosixFilePermissions(CONFIG_DIR, PosixFilePermissions.fromString("rwx------"));
        }
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> params = new HashMap<>();
        if (query == null || query.isBlank()) return params;
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String value = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            params.put(key, value);
        }
        return params;
    }

    private static String prompt(Console console, String message) {
        System.err.print(message);
        String line = console.readLine();
        return line == null ? "" : line.trim();
    }
}
