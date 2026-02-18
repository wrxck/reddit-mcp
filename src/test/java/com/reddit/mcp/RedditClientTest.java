package com.reddit.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RedditClientTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void validation_validSubreddit() {
        assertDoesNotThrow(() -> Validation.validateSubreddit("programming"));
        assertDoesNotThrow(() -> Validation.validateSubreddit("AskReddit"));
        assertDoesNotThrow(() -> Validation.validateSubreddit("test_sub"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ab cd", "a/b", "aaaaaaaaaaaaaaaaaaaaaa", "<script>", "r/programming"})
    void validation_invalidSubreddit_throws(String sub) {
        assertThrows(IllegalArgumentException.class, () -> Validation.validateSubreddit(sub));
    }

    @Test
    void validation_validUsername() {
        assertDoesNotThrow(() -> Validation.validateUsername("spez"));
        assertDoesNotThrow(() -> Validation.validateUsername("test-user_1"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ab", "a b", "aaaaaaaaaaaaaaaaaaaaa", "user/name"})
    void validation_invalidUsername_throws(String user) {
        assertThrows(IllegalArgumentException.class, () -> Validation.validateUsername(user));
    }

    @Test
    void validation_validThingId() {
        assertDoesNotThrow(() -> Validation.validateThingId("t3_abc123", "t3_"));
        assertDoesNotThrow(() -> Validation.validateThingId("t1_xyz", null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "t7_abc", "t3_ABC", "t3_ab cd"})
    void validation_invalidThingId_throws(String id) {
        assertThrows(IllegalArgumentException.class, () -> Validation.validateThingId(id, null));
    }

    @Test
    void validation_thingIdWrongPrefix_throws() {
        assertThrows(IllegalArgumentException.class,
                () -> Validation.validateThingId("t1_abc", "t3_"));
    }

    @Test
    void validation_validSort() {
        assertDoesNotThrow(() -> Validation.validateSort("hot"));
        assertDoesNotThrow(() -> Validation.validateSort("new"));
        assertDoesNotThrow(() -> Validation.validateSort(null));
    }

    @Test
    void validation_invalidSort_throws() {
        assertThrows(IllegalArgumentException.class, () -> Validation.validateSort("invalid"));
    }

    @Test
    void clampLimit_clampsRange() {
        assertEquals(1, Validation.clampLimit(0));
        assertEquals(1, Validation.clampLimit(-5));
        assertEquals(50, Validation.clampLimit(50));
        assertEquals(100, Validation.clampLimit(200));
    }

    @Test
    void clampDepth_clampsRange() {
        assertEquals(0, Validation.clampDepth(-1));
        assertEquals(5, Validation.clampDepth(5));
        assertEquals(10, Validation.clampDepth(15));
    }

    @Test
    void responseParser_extractPostSummaries() throws Exception {
        String json = """
                {
                  "data": {
                    "children": [
                      {
                        "data": {
                          "name": "t3_abc",
                          "title": "Test Post",
                          "author": "user1",
                          "subreddit": "test",
                          "score": 42,
                          "num_comments": 5,
                          "url": "https://example.com",
                          "selftext": "hello",
                          "created_utc": 1234567890.0,
                          "link_flair_text": "Discussion",
                          "over_18": false
                        }
                      }
                    ],
                    "after": "t3_next"
                  }
                }""";

        JsonNode data = MAPPER.readTree(json);
        List<Map<String, Object>> posts = ResponseParser.extractPostSummaries(data);

        assertEquals(1, posts.size());
        assertEquals("t3_abc", posts.get(0).get("id"));
        assertEquals("Test Post", posts.get(0).get("title"));
        assertEquals(42, posts.get(0).get("score"));
        assertEquals("t3_next", posts.get(0).get("_pagination_after"));
    }

    @Test
    void responseParser_extractPostSummaries_noPagination() throws Exception {
        String json = """
                {
                  "data": {
                    "children": [
                      {"data": {"name": "t3_x", "title": "", "author": "", "subreddit": "",
                                "score": 0, "num_comments": 0, "url": "", "selftext": "",
                                "created_utc": 0, "link_flair_text": "", "over_18": false}}
                    ],
                    "after": null
                  }
                }""";

        JsonNode data = MAPPER.readTree(json);
        List<Map<String, Object>> posts = ResponseParser.extractPostSummaries(data);
        assertFalse(posts.get(0).containsKey("_pagination_after"));
    }

    @Test
    void responseParser_flattenComments_basic() throws Exception {
        String json = """
                [
                  {
                    "kind": "t1",
                    "data": {
                      "name": "t1_abc",
                      "body": "great post",
                      "author": "commenter",
                      "score": 10,
                      "created_utc": 1234567890.0,
                      "author_flair_text": "",
                      "replies": ""
                    }
                  }
                ]""";

        JsonNode children = MAPPER.readTree(json);
        var comments = ResponseParser.flattenComments(children, 0, 3);
        assertEquals(1, comments.size());
        assertEquals("t1_abc", comments.get(0).get("id"));
        assertEquals("great post", comments.get(0).get("body"));
        assertEquals(0, comments.get(0).get("depth"));
    }

    @Test
    void responseParser_flattenComments_moreIndicator() throws Exception {
        String json = """
                [
                  {"kind": "more", "data": {"count": 15}}
                ]""";

        JsonNode children = MAPPER.readTree(json);
        var comments = ResponseParser.flattenComments(children, 0, 3);
        assertEquals(1, comments.size());
        assertEquals(15, comments.get(0).get("_moreReplies"));
    }

    @Test
    void responseParser_flattenComments_null() {
        var comments = ResponseParser.flattenComments(null, 0, 3);
        assertTrue(comments.isEmpty());
    }

    @Test
    void responseParser_extractUserProfile() throws Exception {
        String json = """
                {
                  "data": {
                    "name": "testuser",
                    "subreddit": {"public_description": "my bio"},
                    "link_karma": 1000,
                    "comment_karma": 5000,
                    "created_utc": 1234567890.0,
                    "verified": true,
                    "has_verified_email": true
                  }
                }""";

        JsonNode data = MAPPER.readTree(json);
        var profile = ResponseParser.extractUserProfile(data);
        assertEquals("testuser", profile.get("author"));
        assertEquals("my bio", profile.get("description"));
        assertEquals(1000, profile.get("linkKarma"));
    }

    @Test
    void redditApiException_message() {
        var ex = new RedditClient.RedditApiException("test error");
        assertEquals("test error", ex.getMessage());
    }

    @Test
    void redditApiException_withCause() {
        var cause = new RuntimeException("root cause");
        var ex = new RedditClient.RedditApiException("wrapper", cause);
        assertEquals("wrapper", ex.getMessage());
        assertSame(cause, ex.getCause());
    }
}
