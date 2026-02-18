package com.reddit.mcp;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ResponseParser {

    private ResponseParser() {}

    static List<Map<String, Object>> extractPostSummaries(JsonNode data) {
        JsonNode children = data.path("data").path("children");
        var results = new ArrayList<Map<String, Object>>();
        for (JsonNode child : children) {
            JsonNode d = child.path("data");
            var post = new LinkedHashMap<String, Object>();
            post.put("id", d.path("name").asText(""));
            post.put("title", d.path("title").asText(""));
            post.put("author", d.path("author").asText(""));
            post.put("subreddit", d.path("subreddit").asText(""));
            post.put("score", d.path("score").asInt(0));
            post.put("numComments", d.path("num_comments").asInt(0));
            post.put("url", d.path("url").asText(""));
            post.put("selftext", d.path("selftext").asText(""));
            post.put("created", d.path("created_utc").asDouble(0));
            post.put("linkFlairText", d.path("link_flair_text").asText(""));
            post.put("over18", d.path("over_18").asBoolean(false));
            results.add(post);
        }

        String after = data.path("data").path("after").asText(null);
        if (after != null && !results.isEmpty()) {
            results.getLast().put("_pagination_after", after);
        }
        return results;
    }

    static List<Map<String, Object>> flattenComments(JsonNode children, int currentDepth, int maxDepth) {
        var results = new ArrayList<Map<String, Object>>();
        if (children == null || !children.isArray()) return results;

        for (JsonNode child : children) {
            String kind = child.path("kind").asText("");
            if ("more".equals(kind)) {
                int count = child.path("data").path("count").asInt(0);
                if (count > 0) {
                    results.add(Map.of("_moreReplies", count));
                }
                continue;
            }

            JsonNode d = child.path("data");
            var comment = new LinkedHashMap<String, Object>();
            comment.put("id", d.path("name").asText(""));
            comment.put("body", d.path("body").asText(""));
            comment.put("author", d.path("author").asText(""));
            comment.put("score", d.path("score").asInt(0));
            comment.put("created", d.path("created_utc").asDouble(0));
            comment.put("depth", currentDepth);
            comment.put("authorFlairText", d.path("author_flair_text").asText(""));

            if (currentDepth < maxDepth) {
                JsonNode replies = d.path("replies").path("data").path("children");
                if (replies.isArray() && !replies.isEmpty()) {
                    comment.put("replies", flattenComments(replies, currentDepth + 1, maxDepth));
                }
            } else {
                int replyCount = d.path("replies").path("data").path("children").size();
                if (replyCount > 0) {
                    comment.put("_moreReplies", replyCount);
                }
            }

            results.add(comment);
        }
        return results;
    }

    static Map<String, Object> extractSubredditInfo(JsonNode data) {
        JsonNode about = data.path("data");
        var result = new LinkedHashMap<String, Object>();
        result.put("displayName", about.path("display_name").asText(""));
        result.put("title", about.path("title").asText(""));
        result.put("description", about.path("public_description").asText(""));
        result.put("publicDescription", about.path("description").asText(""));
        result.put("subscribers", about.path("subscribers").asInt(0));
        result.put("activeUsers", about.path("accounts_active").asInt(0));
        result.put("created", about.path("created_utc").asDouble(0));
        result.put("over18", about.path("over18").asBoolean(false));
        result.put("subredditType", about.path("subreddit_type").asText(""));
        return result;
    }

    static List<Map<String, Object>> extractSubredditSummaries(JsonNode data) {
        JsonNode children = data.path("data").path("children");
        var results = new ArrayList<Map<String, Object>>();
        for (JsonNode child : children) {
            JsonNode d = child.path("data");
            var sub = new LinkedHashMap<String, Object>();
            sub.put("displayName", d.path("display_name").asText(""));
            sub.put("title", d.path("title").asText(""));
            sub.put("description", d.path("public_description").asText(""));
            sub.put("subscribers", d.path("subscribers").asInt(0));
            sub.put("over18", d.path("over18").asBoolean(false));
            sub.put("url", d.path("url").asText(""));
            results.add(sub);
        }
        return results;
    }

    static Map<String, Object> extractPostDetail(JsonNode data) {
        var result = new LinkedHashMap<String, Object>();
        if (!data.isArray() || data.isEmpty()) return result;

        JsonNode postData = data.get(0).path("data").path("children").path(0).path("data");
        result.put("id", postData.path("name").asText(""));
        result.put("title", postData.path("title").asText(""));
        result.put("author", postData.path("author").asText(""));
        result.put("selftext", postData.path("selftext").asText(""));
        result.put("url", postData.path("url").asText(""));
        result.put("score", postData.path("score").asInt(0));
        result.put("upvoteRatio", postData.path("upvote_ratio").asDouble(0));
        result.put("numComments", postData.path("num_comments").asInt(0));
        result.put("subreddit", postData.path("subreddit").asText(""));
        result.put("created", postData.path("created_utc").asDouble(0));
        result.put("linkFlairText", postData.path("link_flair_text").asText(""));
        result.put("over18", postData.path("over_18").asBoolean(false));
        result.put("spoiler", postData.path("spoiler").asBoolean(false));
        return result;
    }

    static Map<String, Object> extractUserProfile(JsonNode data) {
        JsonNode about = data.path("data");
        var result = new LinkedHashMap<String, Object>();
        result.put("author", about.path("name").asText(""));
        result.put("description", about.path("subreddit").path("public_description").asText(""));
        result.put("linkKarma", about.path("link_karma").asInt(0));
        result.put("commentKarma", about.path("comment_karma").asInt(0));
        result.put("created", about.path("created_utc").asDouble(0));
        result.put("verified", about.path("verified").asBoolean(false));
        result.put("hasVerifiedEmail", about.path("has_verified_email").asBoolean(false));
        return result;
    }

    static List<Map<String, Object>> extractCommentSummaries(JsonNode data) {
        JsonNode children = data.path("data").path("children");
        var results = new ArrayList<Map<String, Object>>();
        for (JsonNode child : children) {
            JsonNode d = child.path("data");
            var comment = new LinkedHashMap<String, Object>();
            comment.put("id", d.path("name").asText(""));
            comment.put("body", d.path("body").asText(""));
            comment.put("author", d.path("author").asText(""));
            comment.put("subreddit", d.path("subreddit").asText(""));
            comment.put("score", d.path("score").asInt(0));
            comment.put("created", d.path("created_utc").asDouble(0));
            comment.put("linkTitle", d.path("link_title").asText(""));
            comment.put("linkId", d.path("link_id").asText(""));
            results.add(comment);
        }
        return results;
    }
}
