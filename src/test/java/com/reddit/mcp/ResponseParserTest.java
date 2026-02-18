package com.reddit.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ResponseParserTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void extractSubredditInfo_parsesAllFields() throws Exception {
        String json = """
                {
                  "data": {
                    "display_name": "java",
                    "title": "Java Programming",
                    "public_description": "All things Java",
                    "description": "Full sidebar description",
                    "subscribers": 250000,
                    "accounts_active": 1200,
                    "created_utc": 1201000000.0,
                    "over18": false,
                    "subreddit_type": "public"
                  }
                }""";

        JsonNode data = MAPPER.readTree(json);
        var info = ResponseParser.extractSubredditInfo(data);

        assertEquals("java", info.get("displayName"));
        assertEquals("Java Programming", info.get("title"));
        assertEquals("All things Java", info.get("description"));
        assertEquals("Full sidebar description", info.get("publicDescription"));
        assertEquals(250000, info.get("subscribers"));
        assertEquals(1200, info.get("activeUsers"));
        assertFalse((boolean) info.get("over18"));
        assertEquals("public", info.get("subredditType"));
    }

    @Test
    void extractSubredditSummaries_parsesList() throws Exception {
        String json = """
                {
                  "data": {
                    "children": [
                      {
                        "data": {
                          "display_name": "java",
                          "title": "Java",
                          "public_description": "Java things",
                          "subscribers": 250000,
                          "over18": false,
                          "url": "/r/java/"
                        }
                      },
                      {
                        "data": {
                          "display_name": "kotlin",
                          "title": "Kotlin",
                          "public_description": "Kotlin things",
                          "subscribers": 80000,
                          "over18": false,
                          "url": "/r/kotlin/"
                        }
                      }
                    ]
                  }
                }""";

        JsonNode data = MAPPER.readTree(json);
        var subs = ResponseParser.extractSubredditSummaries(data);

        assertEquals(2, subs.size());
        assertEquals("java", subs.get(0).get("displayName"));
        assertEquals(250000, subs.get(0).get("subscribers"));
        assertEquals("kotlin", subs.get(1).get("displayName"));
    }

    @Test
    void extractPostDetail_parsesFullPost() throws Exception {
        String json = """
                [
                  {
                    "data": {
                      "children": [
                        {
                          "data": {
                            "name": "t3_abc123",
                            "title": "Test Post Title",
                            "author": "poster",
                            "selftext": "Post body text",
                            "url": "https://example.com",
                            "score": 150,
                            "upvote_ratio": 0.95,
                            "num_comments": 42,
                            "subreddit": "test",
                            "created_utc": 1700000000.0,
                            "link_flair_text": "Discussion",
                            "over_18": false,
                            "spoiler": true
                          }
                        }
                      ]
                    }
                  },
                  {
                    "data": {
                      "children": []
                    }
                  }
                ]""";

        JsonNode data = MAPPER.readTree(json);
        var post = ResponseParser.extractPostDetail(data);

        assertEquals("t3_abc123", post.get("id"));
        assertEquals("Test Post Title", post.get("title"));
        assertEquals("poster", post.get("author"));
        assertEquals("Post body text", post.get("selftext"));
        assertEquals(150, post.get("score"));
        assertEquals(0.95, post.get("upvoteRatio"));
        assertEquals(42, post.get("numComments"));
        assertTrue((boolean) post.get("spoiler"));
    }

    @Test
    void extractPostDetail_emptyArray_returnsEmptyMap() throws Exception {
        JsonNode data = MAPPER.readTree("[]");
        var post = ResponseParser.extractPostDetail(data);
        assertTrue(post.isEmpty());
    }

    @Test
    void extractPostDetail_notArray_returnsEmptyMap() throws Exception {
        JsonNode data = MAPPER.readTree("{}");
        var post = ResponseParser.extractPostDetail(data);
        assertTrue(post.isEmpty());
    }

    @Test
    void extractCommentSummaries_parsesList() throws Exception {
        String json = """
                {
                  "data": {
                    "children": [
                      {
                        "data": {
                          "name": "t1_abc",
                          "body": "Great post!",
                          "author": "commenter1",
                          "subreddit": "test",
                          "score": 25,
                          "created_utc": 1700000000.0,
                          "link_title": "Original Post",
                          "link_id": "t3_xyz"
                        }
                      },
                      {
                        "data": {
                          "name": "t1_def",
                          "body": "I disagree",
                          "author": "commenter2",
                          "subreddit": "test",
                          "score": -3,
                          "created_utc": 1700001000.0,
                          "link_title": "Original Post",
                          "link_id": "t3_xyz"
                        }
                      }
                    ]
                  }
                }""";

        JsonNode data = MAPPER.readTree(json);
        var comments = ResponseParser.extractCommentSummaries(data);

        assertEquals(2, comments.size());
        assertEquals("t1_abc", comments.get(0).get("id"));
        assertEquals("Great post!", comments.get(0).get("body"));
        assertEquals("t3_xyz", comments.get(0).get("linkId"));
        assertEquals(-3, comments.get(1).get("score"));
    }

    @Test
    void flattenComments_nestedReplies() throws Exception {
        String json = """
                [
                  {
                    "kind": "t1",
                    "data": {
                      "name": "t1_parent",
                      "body": "top comment",
                      "author": "user1",
                      "score": 10,
                      "created_utc": 1700000000.0,
                      "author_flair_text": "Mod",
                      "replies": {
                        "data": {
                          "children": [
                            {
                              "kind": "t1",
                              "data": {
                                "name": "t1_child",
                                "body": "reply",
                                "author": "user2",
                                "score": 5,
                                "created_utc": 1700001000.0,
                                "author_flair_text": "",
                                "replies": ""
                              }
                            }
                          ]
                        }
                      }
                    }
                  }
                ]""";

        JsonNode children = MAPPER.readTree(json);
        var comments = ResponseParser.flattenComments(children, 0, 3);

        assertEquals(1, comments.size());
        assertEquals("t1_parent", comments.get(0).get("id"));
        assertEquals(0, comments.get(0).get("depth"));
        assertEquals("Mod", comments.get(0).get("authorFlairText"));

        @SuppressWarnings("unchecked")
        var replies = (List<Map<String, Object>>) comments.get(0).get("replies");
        assertNotNull(replies);
        assertEquals(1, replies.size());
        assertEquals("t1_child", replies.get(0).get("id"));
        assertEquals(1, replies.get(0).get("depth"));
    }

    @Test
    void flattenComments_depthLimitReached_showsMoreIndicator() throws Exception {
        String json = """
                [
                  {
                    "kind": "t1",
                    "data": {
                      "name": "t1_deep",
                      "body": "at max depth",
                      "author": "user1",
                      "score": 1,
                      "created_utc": 1700000000.0,
                      "author_flair_text": "",
                      "replies": {
                        "data": {
                          "children": [
                            {
                              "kind": "t1",
                              "data": {
                                "name": "t1_hidden",
                                "body": "hidden reply",
                                "author": "user2",
                                "score": 1,
                                "created_utc": 1700001000.0,
                                "author_flair_text": "",
                                "replies": ""
                              }
                            }
                          ]
                        }
                      }
                    }
                  }
                ]""";

        JsonNode children = MAPPER.readTree(json);
        // depth 0 with maxDepth 0 means no nesting
        var comments = ResponseParser.flattenComments(children, 0, 0);

        assertEquals(1, comments.size());
        assertFalse(comments.get(0).containsKey("replies"));
        assertEquals(1, comments.get(0).get("_moreReplies"));
    }

    @Test
    void flattenComments_moreWithZeroCount_skipped() throws Exception {
        String json = """
                [
                  {"kind": "more", "data": {"count": 0}}
                ]""";

        JsonNode children = MAPPER.readTree(json);
        var comments = ResponseParser.flattenComments(children, 0, 3);
        assertTrue(comments.isEmpty());
    }

    @Test
    void extractPostSummaries_emptyChildren() throws Exception {
        String json = """
                {
                  "data": {
                    "children": [],
                    "after": null
                  }
                }""";

        JsonNode data = MAPPER.readTree(json);
        var posts = ResponseParser.extractPostSummaries(data);
        assertTrue(posts.isEmpty());
    }
}
