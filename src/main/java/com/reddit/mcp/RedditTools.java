package com.reddit.mcp;

import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;

import java.util.List;
import java.util.Map;

import static com.reddit.mcp.ResultHelper.*;

final class RedditTools {

    private RedditTools() {}

    static McpServerFeatures.SyncToolSpecification getSubredditPosts(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("get_subreddit_posts")
                        .description("Get posts from a subreddit")
                        .inputSchema(schema(Map.of(
                                "subreddit", Map.of("type", "string", "description", "Subreddit name (without r/)"),
                                "sort", Map.of("type", "string", "description", "Sort order: hot, new, top, rising, controversial", "default", "hot"),
                                "time", Map.of("type", "string", "description", "Time filter for top/controversial: hour, day, week, month, year, all"),
                                "limit", Map.of("type", "integer", "description", "Number of posts (1-100)", "default", 25),
                                "after", Map.of("type", "string", "description", "Pagination cursor from previous response")
                        ), List.of("subreddit")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String subreddit = getString(args, "subreddit");
                        String sort = getOptionalString(args, "sort", "hot");
                        String time = getOptionalString(args, "time", null);
                        int limit = getInt(args, "limit", 25);
                        String after = getOptionalString(args, "after", null);
                        return sanitizedResult(client.getSubredditPosts(subreddit, sort, time, limit, after));
                    } catch (Exception e) {
                        return errorResult(e.getMessage());
                    }
                })
                .build();
    }

    static McpServerFeatures.SyncToolSpecification getSubredditInfo(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("get_subreddit_info")
                        .description("Get information about a subreddit (subscribers, description, rules)")
                        .inputSchema(schema(Map.of(
                                "subreddit", Map.of("type", "string", "description", "Subreddit name (without r/)")
                        ), List.of("subreddit")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String subreddit = getString(args, "subreddit");
                        var info = client.getSubredditInfo(subreddit);
                        return sanitizedResult(List.of(info));
                    } catch (Exception e) {
                        return errorResult(e.getMessage());
                    }
                })
                .build();
    }

    static McpServerFeatures.SyncToolSpecification searchPosts(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("search_posts")
                        .description("Search for posts across Reddit or within a subreddit")
                        .inputSchema(schema(Map.of(
                                "query", Map.of("type", "string", "description", "Search query"),
                                "subreddit", Map.of("type", "string", "description", "Limit search to this subreddit"),
                                "sort", Map.of("type", "string", "description", "Sort: relevance, hot, top, new, comments"),
                                "time", Map.of("type", "string", "description", "Time filter: hour, day, week, month, year, all"),
                                "limit", Map.of("type", "integer", "description", "Number of results (1-100)", "default", 25),
                                "after", Map.of("type", "string", "description", "Pagination cursor")
                        ), List.of("query")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String query = getString(args, "query");
                        String subreddit = getOptionalString(args, "subreddit", null);
                        String sort = getOptionalString(args, "sort", null);
                        String time = getOptionalString(args, "time", null);
                        int limit = getInt(args, "limit", 25);
                        String after = getOptionalString(args, "after", null);
                        return sanitizedResult(client.searchPosts(query, subreddit, sort, time, limit, after));
                    } catch (Exception e) {
                        return errorResult(e.getMessage());
                    }
                })
                .build();
    }

    static McpServerFeatures.SyncToolSpecification searchSubreddits(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("search_subreddits")
                        .description("Search for subreddits by name or topic")
                        .inputSchema(schema(Map.of(
                                "query", Map.of("type", "string", "description", "Search query"),
                                "limit", Map.of("type", "integer", "description", "Number of results (1-100)", "default", 10)
                        ), List.of("query")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String query = getString(args, "query");
                        int limit = getInt(args, "limit", 10);
                        return sanitizedResult(client.searchSubreddits(query, limit));
                    } catch (Exception e) {
                        return errorResult(e.getMessage());
                    }
                })
                .build();
    }

    static McpServerFeatures.SyncToolSpecification readPost(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("read_post")
                        .description("Read a post and its comments")
                        .inputSchema(schema(Map.of(
                                "postId", Map.of("type", "string", "description", "Post ID (t3_xxxxx format)"),
                                "sort", Map.of("type", "string", "description", "Comment sort: best, top, new, controversial, old, qa", "default", "best"),
                                "depth", Map.of("type", "integer", "description", "Comment thread depth (0-10)", "default", 3),
                                "limit", Map.of("type", "integer", "description", "Number of top-level comments (1-100)", "default", 50)
                        ), List.of("postId")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String postId = getString(args, "postId");
                        String sort = getOptionalString(args, "sort", "best");
                        int depth = getInt(args, "depth", 3);
                        int limit = getInt(args, "limit", 50);
                        var post = client.readPost(postId, sort, depth, limit);
                        return sanitizedResult(List.of(post));
                    } catch (Exception e) {
                        return errorResult(e.getMessage());
                    }
                })
                .build();
    }

    static McpServerFeatures.SyncToolSpecification getUserProfile(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("get_user_profile")
                        .description("Get a Reddit user's profile (karma, account age, description)")
                        .inputSchema(schema(Map.of(
                                "username", Map.of("type", "string", "description", "Reddit username (without u/)")
                        ), List.of("username")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String username = getString(args, "username");
                        var profile = client.getUserProfile(username);
                        return sanitizedResult(List.of(profile));
                    } catch (Exception e) {
                        return errorResult(e.getMessage());
                    }
                })
                .build();
    }

    static McpServerFeatures.SyncToolSpecification getUserPosts(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("get_user_posts")
                        .description("Get posts submitted by a user")
                        .inputSchema(schema(Map.of(
                                "username", Map.of("type", "string", "description", "Reddit username (without u/)"),
                                "sort", Map.of("type", "string", "description", "Sort: hot, new, top, controversial"),
                                "limit", Map.of("type", "integer", "description", "Number of posts (1-100)", "default", 25),
                                "after", Map.of("type", "string", "description", "Pagination cursor")
                        ), List.of("username")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String username = getString(args, "username");
                        String sort = getOptionalString(args, "sort", null);
                        int limit = getInt(args, "limit", 25);
                        String after = getOptionalString(args, "after", null);
                        return sanitizedResult(client.getUserPosts(username, sort, limit, after));
                    } catch (Exception e) {
                        return errorResult(e.getMessage());
                    }
                })
                .build();
    }

    static McpServerFeatures.SyncToolSpecification getUserComments(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("get_user_comments")
                        .description("Get comments posted by a user")
                        .inputSchema(schema(Map.of(
                                "username", Map.of("type", "string", "description", "Reddit username (without u/)"),
                                "sort", Map.of("type", "string", "description", "Sort: hot, new, top, controversial"),
                                "limit", Map.of("type", "integer", "description", "Number of comments (1-100)", "default", 25),
                                "after", Map.of("type", "string", "description", "Pagination cursor")
                        ), List.of("username")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String username = getString(args, "username");
                        String sort = getOptionalString(args, "sort", null);
                        int limit = getInt(args, "limit", 25);
                        String after = getOptionalString(args, "after", null);
                        return sanitizedResult(client.getUserComments(username, sort, limit, after));
                    } catch (Exception e) {
                        return errorResult(e.getMessage());
                    }
                })
                .build();
    }

    @SuppressWarnings("unchecked")
    private static McpSchema.JsonSchema schema(Map<String, ?> properties, List<String> required) {
        return new McpSchema.JsonSchema("object",
                (Map<String, Object>) (Map<?, ?>) properties, required, false, null, null);
    }
}
