package io.github.loongmain.agent.mcp;

import io.agentscope.core.tool.Toolkit;
import io.agentscope.core.tool.mcp.McpClientBuilder;
import io.agentscope.core.tool.mcp.McpClientWrapper;
import io.github.loongmain.agent.config.ReactAgentProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 为单个 agent 创建并注册其选择的 MCP 客户端。
 */
public class McpServerRegistrar {

    private static final Logger log = LoggerFactory.getLogger(McpServerRegistrar.class);

    private final ReactAgentProperties.Mcp properties;

    public McpServerRegistrar(ReactAgentProperties.Mcp properties) {
        this.properties = properties;
    }

    /**
     * @param toolkit 当前 agent 的 Toolkit
     * @param agentKey 当前 agent key
     * @param selectedServers null 表示全部启用的 MCP 服务，空集合表示不启用 MCP
     */
    public void register(Toolkit toolkit, String agentKey, Set<String> selectedServers) {
        if (properties == null || !properties.isEnabled() || properties.getServers().isEmpty()) {
            return;
        }
        if (selectedServers != null && selectedServers.isEmpty()) {
            return;
        }

        Map<String, ReactAgentProperties.McpServer> servers = properties.getServers();
        if (selectedServers == null) {
            servers.forEach((serverKey, server) -> {
                if (server != null && server.isEnabled()) {
                    registerServer(toolkit, agentKey, serverKey, server);
                }
            });
            return;
        }

        for (String serverKey : selectedServers) {
            ReactAgentProperties.McpServer server = servers.get(serverKey);
            if (server == null) {
                throw new IllegalArgumentException(
                        "agent " + agentKey + " 引用了不存在的 MCP 服务: " + serverKey
                                + "，可选服务: " + servers.keySet());
            }
            if (!server.isEnabled()) {
                throw new IllegalArgumentException(
                        "agent " + agentKey + " 引用了已禁用的 MCP 服务: " + serverKey);
            }
            registerServer(toolkit, agentKey, serverKey, server);
        }
    }

    private void registerServer(Toolkit toolkit,
                                String agentKey,
                                String serverKey,
                                ReactAgentProperties.McpServer server) {
        String clientName = agentKey + ":" + serverKey;
        McpClientWrapper client = null;
        try {
            Duration timeout = positiveOrDefault(
                    server.getTimeout(), Duration.ofSeconds(60));
            Duration initializationTimeout = positiveOrDefault(
                    server.getInitializationTimeout(), Duration.ofSeconds(30));

            McpClientBuilder builder = McpClientBuilder.create(clientName)
                    .timeout(timeout)
                    .initializationTimeout(initializationTimeout)
                    .propagateMeta(server.isPropagateMeta());

            String transport = resolveTransport(server, serverKey);
            switch (transport) {
                case "stdio" -> builder.stdioTransport(
                        requireText(server.getCommand(),
                                "loongmain.agent.mcp.servers." + serverKey + ".command"),
                        server.getArgs(),
                        server.getEnv());
                case "sse" -> {
                    requireText(server.getUrl(),
                            "loongmain.agent.mcp.servers." + serverKey + ".url");
                    builder.sseTransport(server.getUrl());
                    applyHttpOptions(builder, server);
                }
                case "streamable-http" -> {
                    requireText(server.getUrl(),
                            "loongmain.agent.mcp.servers." + serverKey + ".url");
                    builder.streamableHttpTransport(server.getUrl());
                    applyHttpOptions(builder, server);
                }
                default -> throw new IllegalArgumentException(
                        "不支持的 MCP transport: " + server.getTransport()
                                + "，支持 stdio、sse、streamable-http");
            }

            if (!server.getProtocolVersions().isEmpty()) {
                builder.protocolVersions(
                        server.getProtocolVersions().toArray(String[]::new));
            }

            client = builder.buildAsync().block();
            if (client == null) {
                throw new IllegalStateException("MCP 客户端创建失败: " + clientName);
            }
            toolkit.registerMcpClient(client).block();
            log.info("Registered MCP server '{}' for agent '{}' via {}",
                    serverKey, agentKey, transport);
        } catch (RuntimeException ex) {
            if (client != null) {
                closeQuietly(client);
            }
            if (properties.isFailFast()) {
                throw new IllegalStateException(
                        "MCP 服务注册失败: " + clientName + ": " + ex.getMessage(), ex);
            }
            log.warn("MCP 服务注册失败，已跳过: {}: {}", clientName, ex.getMessage());
        }
    }

    private static void applyHttpOptions(McpClientBuilder builder,
                                         ReactAgentProperties.McpServer server) {
        if (!server.getHeaders().isEmpty()) {
            builder.headers(server.getHeaders());
        }
        if (!server.getQueryParams().isEmpty()) {
            builder.queryParams(server.getQueryParams());
        }
    }

    private static String resolveTransport(ReactAgentProperties.McpServer server,
                                           String serverKey) {
        String transport = server.getTransport();
        if (transport == null || transport.isBlank()) {
            if (server.getCommand() != null && !server.getCommand().isBlank()) {
                return "stdio";
            }
            if (server.getUrl() != null && !server.getUrl().isBlank()) {
                return "streamable-http";
            }
            throw new IllegalArgumentException(
                    "MCP server 必须配置 transport、url 或 command: " + serverKey);
        }
        String normalized = transport.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "stdio" -> "stdio";
            case "sse" -> "sse";
            case "streamable-http", "streamable_http", "streamablehttp", "http" ->
                    "streamable-http";
            default -> normalized;
        };
    }

    private static String requireText(String value, String property) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("缺少必填配置: " + property);
        }
        return value.trim();
    }

    private static Duration positiveOrDefault(Duration value, Duration fallback) {
        if (value == null) {
            return fallback;
        }
        if (value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException("MCP timeout 必须大于 0，实际值: " + value);
        }
        return value;
    }

    private static void closeQuietly(McpClientWrapper client) {
        try {
            client.close();
        } catch (RuntimeException ignored) {
            // Best-effort cleanup; the original registration error is more useful.
        }
    }
}
