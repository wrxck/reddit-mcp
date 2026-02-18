package com.reddit.mcp;

import java.util.List;
import java.util.regex.Pattern;

final class Validation {

    static final Pattern SUBREDDIT_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{1,21}$");
    static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{3,20}$");
    static final Pattern THING_ID_PATTERN = Pattern.compile("^t[1-6]_[a-z0-9]+$");

    private static final List<String> VALID_SORTS = List.of(
            "hot", "new", "top", "rising", "controversial", "best");

    private Validation() {}

    static void validateSubreddit(String subreddit) {
        if (!SUBREDDIT_PATTERN.matcher(subreddit).matches()) {
            throw new IllegalArgumentException("Invalid subreddit name: " + subreddit);
        }
    }

    static void validateUsername(String username) {
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new IllegalArgumentException("Invalid username: " + username);
        }
    }

    static void validateThingId(String id, String requiredPrefix) {
        if (!THING_ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid thing ID: " + id);
        }
        if (requiredPrefix != null && !id.startsWith(requiredPrefix)) {
            throw new IllegalArgumentException("Thing ID must start with " + requiredPrefix + ": " + id);
        }
    }

    static void validateSort(String sort) {
        if (sort != null && !VALID_SORTS.contains(sort)) {
            throw new IllegalArgumentException("Invalid sort: " + sort);
        }
    }

    static int clampLimit(int limit) {
        return Math.max(1, Math.min(100, limit));
    }

    static int clampDepth(int depth) {
        return Math.max(0, Math.min(10, depth));
    }
}
