package com.reddit.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.jackson.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RedditMcpServer {

    private static final Logger log = LoggerFactory.getLogger(RedditMcpServer.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static String resolveVersion() {
        String v = RedditMcpServer.class.getPackage().getImplementationVersion();
        return v != null ? v : "dev";
    }

    public static void main(String[] args) {
        try {
            if (args.length > 0) {
                if ("--init".equals(args[0])) {
                    String claudeBinary = null;
                    for (int i = 1; i < args.length - 1; i++) {
                        if ("--claude-binary".equals(args[i])) {
                            claudeBinary = args[i + 1];
                            break;
                        }
                    }
                    RedditAuth.init(claudeBinary);
                    return;
                }
                if ("--auth".equals(args[0])) {
                    RedditAuth.auth();
                    return;
                }
            }

            var config = RedditAuth.getConfig();
            var rateLimiter = new RateLimiter();
            var client = new RedditClient(config, rateLimiter);

            startServer(client);
        } catch (Exception e) {
            log.error("Failed to start Reddit MCP server", e);
            System.exit(1);
        }
    }

    private static void startServer(RedditClient client) {
        var transport = new StdioServerTransportProvider(
                new JacksonMcpJsonMapper(OBJECT_MAPPER));

        McpSyncServer server = McpServer.sync(transport)
                .serverInfo("reddit", resolveVersion())
                .capabilities(ServerCapabilities.builder()
                        .tools(true)
                        .build())
                .tools(
                        RedditTools.getSubredditPosts(client),
                        RedditTools.getSubredditInfo(client),
                        RedditTools.searchPosts(client),
                        RedditTools.searchSubreddits(client),
                        RedditTools.readPost(client),
                        RedditTools.getUserProfile(client),
                        RedditTools.getUserPosts(client),
                        RedditTools.getUserComments(client),
                        RedditWriteTools.submitPost(client),
                        RedditWriteTools.submitComment(client),
                        RedditWriteTools.vote(client),
                        RedditWriteTools.savePost(client))
                .build();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down Reddit MCP server");
            server.close();
        }));

        log.info("Reddit MCP server started");
    }
}
