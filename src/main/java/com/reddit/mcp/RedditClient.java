package com.reddit.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class RedditClient {

    private static final Logger log = LoggerFactory.getLogger(RedditClient.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String BASE_URL = "https://oauth.reddit.com";
    private static final String USER_AGENT = "java:io.github.wrxck.reddit-mcp:v1.0.0";

    private final RedditAuth.Config config;
    private final RateLimiter rateLimiter;
    private final HttpClient httpClient;

    private String accessToken;
    private String refreshToken;
    private long expiresAtEpochMs;

    RedditClient(RedditAuth.Config config, RateLimiter rateLimiter) {
        this.config = config;
        this.rateLimiter = rateLimiter;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        var tokens = RedditAuth.getTokens();
        this.accessToken = tokens.accessToken();
        this.refreshToken = tokens.refreshToken();
        this.expiresAtEpochMs = tokens.expiresAtEpochMs();
    }

    JsonNode execute(String method, String path, Map<String, String> params) {
        rateLimiter.checkAndRecord();
        ensureValidToken();

        try {
            HttpRequest request = buildRequest(method, path, params);
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            updateRateLimitHeaders(response);

            if (response.statusCode() == 401) {
                refreshAccessToken();
                HttpRequest retry = buildRequest(method, path, params);
                response = httpClient.send(retry, HttpResponse.BodyHandlers.ofString());
                updateRateLimitHeaders(response);
            }

            if (response.statusCode() >= 400) {
                throw new RedditApiException("Reddit API error (HTTP " + response.statusCode() + "): "
                        + response.body());
            }

            return OBJECT_MAPPER.readTree(response.body());
        } catch (RedditApiException e) {
            throw e;
        } catch (Exception e) {
            throw new RedditApiException("Request failed: " + e.getMessage(), e);
        }
    }

    private HttpRequest buildRequest(String method, String path, Map<String, String> params) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .header("Authorization", "Bearer " + accessToken)
                .header("User-Agent", USER_AGENT)
                .timeout(Duration.ofSeconds(30));

        if ("GET".equals(method)) {
            StringBuilder url = new StringBuilder(BASE_URL).append(path);
            if (params != null && !params.isEmpty()) {
                url.append("?");
                params.forEach((k, v) -> {
                    if (url.charAt(url.length() - 1) != '?') url.append("&");
                    url.append(URLEncoder.encode(k, StandardCharsets.UTF_8))
                       .append("=")
                       .append(URLEncoder.encode(v, StandardCharsets.UTF_8));
                });
            }
            builder.uri(URI.create(url.toString())).GET();
        } else {
            builder.uri(URI.create(BASE_URL + path));
            if (params != null && !params.isEmpty()) {
                StringBuilder body = new StringBuilder();
                params.forEach((k, v) -> {
                    if (!body.isEmpty()) body.append("&");
                    body.append(URLEncoder.encode(k, StandardCharsets.UTF_8))
                        .append("=")
                        .append(URLEncoder.encode(v, StandardCharsets.UTF_8));
                });
                builder.header("Content-Type", "application/x-www-form-urlencoded")
                       .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
            } else {
                builder.header("Content-Type", "application/x-www-form-urlencoded")
                       .POST(HttpRequest.BodyPublishers.ofString(""));
            }
        }

        return builder.build();
    }

    private void updateRateLimitHeaders(HttpResponse<String> resp) {
        String remaining = resp.headers().firstValue("X-Ratelimit-Remaining").orElse(null);
        String reset = resp.headers().firstValue("X-Ratelimit-Reset").orElse(null);
        rateLimiter.updateFromHeaders(remaining, reset);
    }

    private synchronized void ensureValidToken() {
        if (System.currentTimeMillis() >= expiresAtEpochMs - 60_000) {
            refreshAccessToken();
        }
    }

    private synchronized void refreshAccessToken() {
        try {
            var tokens = RedditAuth.refreshAccessToken(config.clientId(), refreshToken);
            this.accessToken = tokens.accessToken();
            this.refreshToken = tokens.refreshToken();
            this.expiresAtEpochMs = tokens.expiresAtEpochMs();
            RedditAuth.saveTokens(tokens);
            log.info("Access token refreshed");
        } catch (Exception e) {
            throw new RedditApiException("Failed to refresh token: " + e.getMessage(), e);
        }
    }

    List<Map<String, Object>> getSubredditPosts(String subreddit, String sort, String time,
                                                 int limit, String after) {
        Validation.validateSubreddit(subreddit);
        Validation.validateSort(sort);
        limit = Validation.clampLimit(limit);

        var params = new LinkedHashMap<String, String>();
        params.put("limit", String.valueOf(limit));
        if (time != null) params.put("t", time);
        if (after != null) params.put("after", after);

        JsonNode data = execute("GET", "/r/" + subreddit + "/" + sort, params);
        return ResponseParser.extractPostSummaries(data);
    }

    Map<String, Object> getSubredditInfo(String subreddit) {
        Validation.validateSubreddit(subreddit);
        JsonNode data = execute("GET", "/r/" + subreddit + "/about", null);
        return ResponseParser.extractSubredditInfo(data);
    }

    List<Map<String, Object>> searchPosts(String query, String subreddit, String sort,
                                           String time, int limit, String after) {
        if (subreddit != null) Validation.validateSubreddit(subreddit);
        limit = Validation.clampLimit(limit);

        var params = new LinkedHashMap<String, String>();
        params.put("q", query);
        params.put("limit", String.valueOf(limit));
        if (sort != null) params.put("sort", sort);
        if (time != null) params.put("t", time);
        if (after != null) params.put("after", after);
        params.put("restrict_sr", subreddit != null ? "true" : "false");

        String path = subreddit != null ? "/r/" + subreddit + "/search" : "/search";
        JsonNode data = execute("GET", path, params);
        return ResponseParser.extractPostSummaries(data);
    }

    List<Map<String, Object>> searchSubreddits(String query, int limit) {
        limit = Validation.clampLimit(limit);
        var params = new LinkedHashMap<String, String>();
        params.put("q", query);
        params.put("limit", String.valueOf(limit));

        JsonNode data = execute("GET", "/subreddits/search", params);
        return ResponseParser.extractSubredditSummaries(data);
    }

    Map<String, Object> readPost(String postId, String sort, int depth, int limit) {
        Validation.validateThingId(postId, "t3_");
        limit = Validation.clampLimit(limit);
        depth = Validation.clampDepth(depth);

        var params = new LinkedHashMap<String, String>();
        params.put("sort", sort != null ? sort : "best");
        params.put("depth", String.valueOf(depth));
        params.put("limit", String.valueOf(limit));

        String id = postId.startsWith("t3_") ? postId.substring(3) : postId;
        JsonNode data = execute("GET", "/comments/" + id, params);

        var result = ResponseParser.extractPostDetail(data);
        if (data.isArray() && data.size() > 1) {
            JsonNode commentsNode = data.get(1).path("data").path("children");
            result.put("comments", ResponseParser.flattenComments(commentsNode, 0, depth));
        }
        return result;
    }

    Map<String, Object> getUserProfile(String username) {
        Validation.validateUsername(username);
        JsonNode data = execute("GET", "/user/" + username + "/about", null);
        return ResponseParser.extractUserProfile(data);
    }

    List<Map<String, Object>> getUserPosts(String username, String sort, int limit, String after) {
        Validation.validateUsername(username);
        limit = Validation.clampLimit(limit);

        var params = new LinkedHashMap<String, String>();
        params.put("limit", String.valueOf(limit));
        if (sort != null) params.put("sort", sort);
        if (after != null) params.put("after", after);

        JsonNode data = execute("GET", "/user/" + username + "/submitted", params);
        return ResponseParser.extractPostSummaries(data);
    }

    List<Map<String, Object>> getUserComments(String username, String sort, int limit, String after) {
        Validation.validateUsername(username);
        limit = Validation.clampLimit(limit);

        var params = new LinkedHashMap<String, String>();
        params.put("limit", String.valueOf(limit));
        if (sort != null) params.put("sort", sort);
        if (after != null) params.put("after", after);

        JsonNode data = execute("GET", "/user/" + username + "/comments", params);
        return ResponseParser.extractCommentSummaries(data);
    }

    Map<String, Object> submitPost(String subreddit, String title, String kind,
                                    String text, String url, boolean nsfw, boolean spoiler) {
        Validation.validateSubreddit(subreddit);
        if (!"self".equals(kind) && !"link".equals(kind)) {
            throw new IllegalArgumentException("kind must be 'self' or 'link'");
        }

        var params = new LinkedHashMap<String, String>();
        params.put("sr", subreddit);
        params.put("title", title);
        params.put("kind", kind);
        if ("self".equals(kind) && text != null) params.put("text", text);
        if ("link".equals(kind) && url != null) params.put("url", url);
        if (nsfw) params.put("nsfw", "true");
        if (spoiler) params.put("spoiler", "true");

        JsonNode data = execute("POST", "/api/submit", params);

        var result = new LinkedHashMap<String, Object>();
        if (data.has("json")) {
            JsonNode json = data.path("json").path("data");
            result.put("id", json.path("name").asText(""));
            result.put("url", json.path("url").asText(""));
        }
        result.put("success", true);
        return result;
    }

    Map<String, Object> submitComment(String thingId, String text) {
        Validation.validateThingId(thingId, null);

        var params = new LinkedHashMap<String, String>();
        params.put("thing_id", thingId);
        params.put("text", text);

        JsonNode data = execute("POST", "/api/comment", params);

        var result = new LinkedHashMap<String, Object>();
        JsonNode things = data.path("json").path("data").path("things");
        if (things.isArray() && !things.isEmpty()) {
            JsonNode comment = things.get(0).path("data");
            result.put("id", comment.path("name").asText(""));
        }
        result.put("success", true);
        return result;
    }

    Map<String, Object> vote(String thingId, int direction) {
        Validation.validateThingId(thingId, null);
        if (direction < -1 || direction > 1) {
            throw new IllegalArgumentException("direction must be -1, 0, or 1");
        }

        var params = new LinkedHashMap<String, String>();
        params.put("id", thingId);
        params.put("dir", String.valueOf(direction));

        execute("POST", "/api/vote", params);
        return Map.of("success", true, "thingId", thingId, "direction", direction);
    }

    Map<String, Object> savePost(String thingId, boolean unsave) {
        Validation.validateThingId(thingId, null);

        var params = new LinkedHashMap<String, String>();
        params.put("id", thingId);

        String endpoint = unsave ? "/api/unsave" : "/api/save";
        execute("POST", endpoint, params);
        return Map.of("success", true, "thingId", thingId, "action", unsave ? "unsaved" : "saved");
    }

    static final class RedditApiException extends RuntimeException {
        RedditApiException(String message) { super(message); }
        RedditApiException(String message, Throwable cause) { super(message, cause); }
    }
}
