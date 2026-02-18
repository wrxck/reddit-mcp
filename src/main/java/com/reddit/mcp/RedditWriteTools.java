package com.reddit.mcp;

import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;

import java.util.List;
import java.util.Map;

import static com.reddit.mcp.ResultHelper.*;

final class RedditWriteTools {

    private RedditWriteTools() {}

    static McpServerFeatures.SyncToolSpecification submitPost(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("submit_post")
                        .description("Submit a new post to a subreddit. WARNING: this publicly posts content under your Reddit account.")
                        .inputSchema(schema(Map.of(
                                "subreddit", Map.of("type", "string", "description", "Subreddit to post to (without r/)"),
                                "title", Map.of("type", "string", "description", "Post title"),
                                "kind", Map.of("type", "string", "description", "Post type: 'self' (text) or 'link' (URL)"),
                                "text", Map.of("type", "string", "description", "Post body text (for self posts)"),
                                "url", Map.of("type", "string", "description", "URL to link to (for link posts)"),
                                "nsfw", Map.of("type", "boolean", "description", "Mark as NSFW", "default", false),
                                "spoiler", Map.of("type", "boolean", "description", "Mark as spoiler", "default", false)
                        ), List.of("subreddit", "title", "kind")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String subreddit = getString(args, "subreddit");
                        String title = getString(args, "title");
                        String kind = getString(args, "kind");
                        String text = getOptionalString(args, "text", null);
                        String url = getOptionalString(args, "url", null);
                        boolean nsfw = getBoolean(args, "nsfw", false);
                        boolean spoiler = getBoolean(args, "spoiler", false);
                        return jsonResult(client.submitPost(subreddit, title, kind, text, url, nsfw, spoiler));
                    } catch (Exception e) {
                        return errorResult(e.getMessage());
                    }
                })
                .build();
    }

    static McpServerFeatures.SyncToolSpecification submitComment(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("submit_comment")
                        .description("Reply to a post or comment. WARNING: this publicly comments under your Reddit account.")
                        .inputSchema(schema(Map.of(
                                "thingId", Map.of("type", "string", "description", "ID of the post (t3_) or comment (t1_) to reply to"),
                                "text", Map.of("type", "string", "description", "Comment text (markdown supported)")
                        ), List.of("thingId", "text")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String thingId = getString(args, "thingId");
                        String text = getString(args, "text");
                        return jsonResult(client.submitComment(thingId, text));
                    } catch (Exception e) {
                        return errorResult(e.getMessage());
                    }
                })
                .build();
    }

    static McpServerFeatures.SyncToolSpecification vote(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("vote")
                        .description("Upvote, downvote, or remove vote on a post or comment")
                        .inputSchema(schema(Map.of(
                                "thingId", Map.of("type", "string", "description", "ID of the post or comment (t3_ or t1_ prefix)"),
                                "direction", Map.of("type", "integer", "description", "1 = upvote, 0 = remove vote, -1 = downvote")
                        ), List.of("thingId", "direction")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String thingId = getString(args, "thingId");
                        int direction = getInt(args, "direction", 0);
                        return jsonResult(client.vote(thingId, direction));
                    } catch (Exception e) {
                        return errorResult(e.getMessage());
                    }
                })
                .build();
    }

    static McpServerFeatures.SyncToolSpecification savePost(RedditClient client) {
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("save_post")
                        .description("Save or unsave a post or comment")
                        .inputSchema(schema(Map.of(
                                "thingId", Map.of("type", "string", "description", "ID of the post or comment to save"),
                                "unsave", Map.of("type", "boolean", "description", "Set to true to unsave", "default", false)
                        ), List.of("thingId")))
                        .build())
                .callHandler((exchange, request) -> {
                    try {
                        var args = request.arguments() != null ? request.arguments() : Map.<String, Object>of();
                        String thingId = getString(args, "thingId");
                        boolean unsave = getBoolean(args, "unsave", false);
                        return jsonResult(client.savePost(thingId, unsave));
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
