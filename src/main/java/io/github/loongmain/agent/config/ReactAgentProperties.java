package io.github.loongmain.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * React Agent 配置。
 *
 * <p>一个配置文件可以定义多个 ReActAgent。工具和 MCP 服务在顶层统一定义，每个 agent 通过名称
 * 选择自己需要的工具和 MCP 服务。
 */
@ConfigurationProperties(prefix = "loongmain.agent", ignoreUnknownFields = false)
public class ReactAgentProperties {

    /**
     * 是否启用自动配置，默认 true。
     */
    private boolean enabled = true;

    /**
     * 默认 Agent key；为空时使用 agents 中的第一个。
     */
    private String defaultAgent;

    /**
     * 对话请求未提供 userId 时使用。
     */
    private String defaultUserId = "anonymous";

    /**
     * ReActAgent 的默认 session id。
     */
    private String defaultSessionId = "default";

    /**
     * 单次对话调用的等待超时。
     */
    private Duration requestTimeout = Duration.ofMinutes(2);

    /**
     * 全局基础工具配置。
     */
    private Tools tools = new Tools();

    /**
     * 全局 MCP 服务配置。
     */
    private Mcp mcp = new Mcp();

    /**
     * 会话状态存储配置，默认使用本地内存。
     */
    private Memory memory = new Memory();

    /**
     * 按 agent key 定义的 ReActAgent 列表。
     */
    private Map<String, AgentConfig> agents = new LinkedHashMap<>();

    /**
     * HarnessAgent 自动配置。
     */
    private Harness harness = new Harness();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getDefaultAgent() {
        return defaultAgent;
    }

    public void setDefaultAgent(String defaultAgent) {
        this.defaultAgent = defaultAgent;
    }

    public String getDefaultUserId() {
        return defaultUserId;
    }

    public void setDefaultUserId(String defaultUserId) {
        this.defaultUserId = defaultUserId;
    }

    public String getDefaultSessionId() {
        return defaultSessionId;
    }

    public void setDefaultSessionId(String defaultSessionId) {
        this.defaultSessionId = defaultSessionId;
    }

    public Duration getRequestTimeout() {
        return requestTimeout;
    }

    public void setRequestTimeout(Duration requestTimeout) {
        this.requestTimeout = requestTimeout;
    }

    public Tools getTools() {
        return tools;
    }

    public void setTools(Tools tools) {
        this.tools = tools == null ? new Tools() : tools;
    }

    public Mcp getMcp() {
        return mcp;
    }

    public void setMcp(Mcp mcp) {
        this.mcp = mcp == null ? new Mcp() : mcp;
    }

    public Memory getMemory() {
        return memory;
    }

    public void setMemory(Memory memory) {
        this.memory = memory == null ? new Memory() : memory;
    }

    public Map<String, AgentConfig> getAgents() {
        return agents;
    }

    public void setAgents(Map<String, AgentConfig> agents) {
        this.agents = agents == null ? new LinkedHashMap<>() : agents;
    }

    public Harness getHarness() {
        return harness;
    }

    public void setHarness(Harness harness) {
        this.harness = harness == null ? new Harness() : harness;
    }

    /**
     * 单个 ReActAgent 的配置。
     */
    public static class AgentConfig {

        /**
         * Agent 名称；为空时使用 agents 的 key。
         */
        private String name;

        /**
         * Agent 描述。
         */
        private String description;

        /**
         * chat-model-router 中的厂商 key；为空时使用当前激活厂商。
         */
        private String provider;

        /**
         * chat-model-router 中的模型别名；为空时使用厂商默认模型。
         */
        private String model;

        /**
         * 系统提示词；为空时使用内置通用提示词。
         */
        private String sysPrompt;

        /**
         * 最大 ReAct 迭代次数。
         */
        private int maxIters = 10;

        /**
         * 该 agent 使用的内置工具类型：web-search、weather、amap。
         *
         * <p>null 表示使用全部启用的内置工具；空集合表示不使用内置工具。
         */
        private Set<String> tools;

        /**
         * 该 agent 使用的 MCP 服务 key。
         *
         * <p>null 表示使用全部启用的 MCP 服务；空集合表示不使用 MCP。
         */
        private Set<String> mcpServers;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public String getSysPrompt() {
            return sysPrompt;
        }

        public void setSysPrompt(String sysPrompt) {
            this.sysPrompt = sysPrompt;
        }

        public int getMaxIters() {
            return maxIters;
        }

        public void setMaxIters(int maxIters) {
            this.maxIters = maxIters;
        }

        public Set<String> getTools() {
            return tools;
        }

        public void setTools(Set<String> tools) {
            this.tools = tools;
        }

        public Set<String> getMcpServers() {
            return mcpServers;
        }

        public void setMcpServers(Set<String> mcpServers) {
            this.mcpServers = mcpServers;
        }
    }

    /**
     * 全局基础工具配置。
     */
    public static class Tools {

        private WebSearch webSearch = new WebSearch();
        private Weather weather = new Weather();
        private Amap amap = new Amap();

        public WebSearch getWebSearch() {
            return webSearch;
        }

        public void setWebSearch(WebSearch webSearch) {
            this.webSearch = webSearch == null ? new WebSearch() : webSearch;
        }

        public Weather getWeather() {
            return weather;
        }

        public void setWeather(Weather weather) {
            this.weather = weather == null ? new Weather() : weather;
        }

        public Amap getAmap() {
            return amap;
        }

        public void setAmap(Amap amap) {
            this.amap = amap == null ? new Amap() : amap;
        }
    }

    /**
     * 网页搜索工具配置，支持 bocha 与 tavily。
     */
    public static class WebSearch {

        private boolean enabled = true;
        private String provider = "bocha";
        private String apiKey;
        private String baseUrl;
        private int maxResults = 5;
        private String freshness = "noLimit";
        private boolean summary = true;
        private Duration timeout = Duration.ofSeconds(20);

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public int getMaxResults() {
            return maxResults;
        }

        public void setMaxResults(int maxResults) {
            this.maxResults = maxResults;
        }

        public String getFreshness() {
            return freshness;
        }

        public void setFreshness(String freshness) {
            this.freshness = freshness;
        }

        public boolean isSummary() {
            return summary;
        }

        public void setSummary(boolean summary) {
            this.summary = summary;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }
    }

    /**
     * 天气工具配置，默认使用免密钥的 Open-Meteo。
     */
    public static class Weather {

        private boolean enabled = true;
        private String geocodingBaseUrl = "https://geocoding-api.open-meteo.com";
        private String forecastBaseUrl = "https://api.open-meteo.com";
        private int defaultDays = 3;
        private Duration timeout = Duration.ofSeconds(15);

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getGeocodingBaseUrl() {
            return geocodingBaseUrl;
        }

        public void setGeocodingBaseUrl(String geocodingBaseUrl) {
            this.geocodingBaseUrl = geocodingBaseUrl;
        }

        public String getForecastBaseUrl() {
            return forecastBaseUrl;
        }

        public void setForecastBaseUrl(String forecastBaseUrl) {
            this.forecastBaseUrl = forecastBaseUrl;
        }

        public int getDefaultDays() {
            return defaultDays;
        }

        public void setDefaultDays(int defaultDays) {
            this.defaultDays = defaultDays;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }
    }

    /**
     * 高德地图 Web 服务工具配置。
     */
    public static class Amap {

        private boolean enabled = true;
        private String apiKey;
        private String baseUrl = "https://restapi.amap.com";
        private Duration timeout = Duration.ofSeconds(15);

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }
    }

    /**
     * MCP 全局配置。
     */
    public static class Mcp {

        private boolean enabled = true;
        private boolean failFast = true;
        private Map<String, McpServer> servers = new LinkedHashMap<>();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public boolean isFailFast() {
            return failFast;
        }

        public void setFailFast(boolean failFast) {
            this.failFast = failFast;
        }

        public Map<String, McpServer> getServers() {
            return servers;
        }

        public void setServers(Map<String, McpServer> servers) {
            this.servers = servers == null ? new LinkedHashMap<>() : servers;
        }
    }

    /**
     * 一个 MCP 服务端配置，map 的 key 作为服务标识。
     */
    public static class McpServer {

        private boolean enabled = true;
        private String transport;
        private String url;
        private String command;
        private List<String> args = new ArrayList<>();
        private Map<String, String> env = new LinkedHashMap<>();
        private Map<String, String> headers = new LinkedHashMap<>();
        private Map<String, String> queryParams = new LinkedHashMap<>();
        private Duration timeout = Duration.ofSeconds(60);
        private Duration initializationTimeout = Duration.ofSeconds(30);
        private List<String> protocolVersions = new ArrayList<>();
        private boolean propagateMeta = true;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getTransport() {
            return transport;
        }

        public void setTransport(String transport) {
            this.transport = transport;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getCommand() {
            return command;
        }

        public void setCommand(String command) {
            this.command = command;
        }

        public List<String> getArgs() {
            return args;
        }

        public void setArgs(List<String> args) {
            this.args = args == null ? new ArrayList<>() : args;
        }

        public Map<String, String> getEnv() {
            return env;
        }

        public void setEnv(Map<String, String> env) {
            this.env = env == null ? new LinkedHashMap<>() : env;
        }

        public Map<String, String> getHeaders() {
            return headers;
        }

        public void setHeaders(Map<String, String> headers) {
            this.headers = headers == null ? new LinkedHashMap<>() : headers;
        }

        public Map<String, String> getQueryParams() {
            return queryParams;
        }

        public void setQueryParams(Map<String, String> queryParams) {
            this.queryParams = queryParams == null ? new LinkedHashMap<>() : queryParams;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }

        public Duration getInitializationTimeout() {
            return initializationTimeout;
        }

        public void setInitializationTimeout(Duration initializationTimeout) {
            this.initializationTimeout = initializationTimeout;
        }

        public List<String> getProtocolVersions() {
            return protocolVersions;
        }

        public void setProtocolVersions(List<String> protocolVersions) {
            this.protocolVersions =
                    protocolVersions == null ? new ArrayList<>() : protocolVersions;
        }

        public boolean isPropagateMeta() {
            return propagateMeta;
        }

        public void setPropagateMeta(boolean propagateMeta) {
            this.propagateMeta = propagateMeta;
        }
    }

    /**
     * 会话状态存储配置。
     *
     * <p>type 支持：
     * <ul>
     *   <li>{@code in-memory}：默认，本地内存，进程重启后丢失；</li>
     *   <li>{@code json-file}：本地 JSON 文件；</li>
     *   <li>{@code redis}：Redis；</li>
     *   <li>{@code mysql}：MySQL；</li>
     *   <li>{@code postgresql}：PostgreSQL；</li>
     *   <li>{@code mongodb}：MongoDB；</li>
     *   <li>{@code bean}：使用 Spring 容器中的 AgentStateStore Bean。</li>
     * </ul>
     *
     * <p>会话状态最终由 AgentScope 的 {@code AgentStateStore} 保存，不是 Mem0 这类
     * 语义长期记忆。远程类型需要依赖方额外引入对应的 AgentScope 存储扩展。
     */
    public static class Memory {

        /**
         * 存储类型，默认 in-memory。
         */
        private String type = "in-memory";

        /**
         * json-file 的本地根目录；为空时使用 AgentScope 默认目录 ~/.agentscope/state。
         */
        private String path;

        /**
         * redis 连接地址，例如 redis://password@host:6379/0。
         */
        private String url;

        /**
         * redis key 前缀，默认 agentscope:session:。
         */
        private String keyPrefix = "agentscope:session:";

        /**
         * mysql/postgresql 使用的 Spring DataSource Bean 名称；为空时使用唯一的 DataSource Bean。
         */
        private String dataSourceBean;

        /**
         * mysql 数据库名，或 mongodb 数据库名；为空时使用对应存储的默认值。
         */
        private String database;

        /**
         * postgresql schema 名；为空时使用 agentscope。
         */
        private String schema;

        /**
         * mysql/postgresql 表名；为空时使用 agentscope_sessions。
         */
        private String table;

        /**
         * mysql/postgresql 是否自动创建数据库/schema 和表。
         */
        private boolean createIfNotExist;

        /**
         * mongodb 连接串。
         */
        private String connectionString;

        /**
         * mongodb 集合名；为空时使用 agentscope_sessions。
         */
        private String collection;

        /**
         * mongodb 会话 TTL 天数；为空表示不过期。
         */
        private Integer ttlDays;

        /**
         * bean 类型的 AgentStateStore Bean 名称；为空时要求容器中恰好有一个 AgentStateStore Bean。
         */
        private String beanName;

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public String getPath() {
            return path;
        }

        public void setPath(String path) {
            this.path = path;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getKeyPrefix() {
            return keyPrefix;
        }

        public void setKeyPrefix(String keyPrefix) {
            this.keyPrefix = keyPrefix;
        }

        public String getDataSourceBean() {
            return dataSourceBean;
        }

        public void setDataSourceBean(String dataSourceBean) {
            this.dataSourceBean = dataSourceBean;
        }

        public String getDatabase() {
            return database;
        }

        public void setDatabase(String database) {
            this.database = database;
        }

        public String getSchema() {
            return schema;
        }

        public void setSchema(String schema) {
            this.schema = schema;
        }

        public String getTable() {
            return table;
        }

        public void setTable(String table) {
            this.table = table;
        }

        public boolean isCreateIfNotExist() {
            return createIfNotExist;
        }

        public void setCreateIfNotExist(boolean createIfNotExist) {
            this.createIfNotExist = createIfNotExist;
        }

        public String getConnectionString() {
            return connectionString;
        }

        public void setConnectionString(String connectionString) {
            this.connectionString = connectionString;
        }

        public String getCollection() {
            return collection;
        }

        public void setCollection(String collection) {
            this.collection = collection;
        }

        public Integer getTtlDays() {
            return ttlDays;
        }

        public void setTtlDays(Integer ttlDays) {
            this.ttlDays = ttlDays;
        }

        public String getBeanName() {
            return beanName;
        }

        public void setBeanName(String beanName) {
            this.beanName = beanName;
        }
    }

    /**
     * HarnessAgent 自动配置。
     *
     * <p>仅在 classpath 上存在 {@code agentscope-harness} 且已启用自动配置时生效。创建的
     * HarnessAgent 默认会把 {@code loongmain.agent.agents} 中的每个 ReActAgent 通过
     * {@code DynamicSubagentRegistry} 注册为自己的子 Agent（见 {@link #autoBindSubagents}）。
     */
    public static class Harness {

        /**
         * 是否启用 HarnessAgent 自动配置，默认 true。
         */
        private boolean enabled = true;

        /**
         * HarnessAgent 名称；为空时回退到 agentId，再回退到 {@code harness-agent}。
         */
        private String name;

        /**
         * HarnessAgent 的 agent id；为空时使用 name。
         */
        private String agentId;

        /**
         * 描述；为空时使用 name。
         */
        private String description;

        /**
         * chat-model-router 中的厂商 key；为空时使用当前激活厂商。
         */
        private String provider;

        /**
         * chat-model-router 中的模型别名；为空时使用厂商默认模型。
         */
        private String model;

        /**
         * 系统提示词；为空时使用 HarnessAgent 内置默认提示词。
         */
        private String sysPrompt;

        /**
         * 最大迭代次数，默认 10。
         */
        private int maxIters = 10;

        /**
         * HarnessAgent 工作区目录；为空时使用 HarnessAgent 默认工作区。
         */
        private String workspace;

        /**
         * HarnessAgent 的默认 session id；为空时使用 {@code loongmain.agent.default-session-id}。
         */
        private String defaultSessionId;

        /**
         * 是否自动把 {@code DynamicSubagentRegistry} 中的全部子 Agent 绑定到构建的
         * HarnessAgent，默认 true。
         */
        private boolean autoBindSubagents = true;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getAgentId() {
            return agentId;
        }

        public void setAgentId(String agentId) {
            this.agentId = agentId;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public String getSysPrompt() {
            return sysPrompt;
        }

        public void setSysPrompt(String sysPrompt) {
            this.sysPrompt = sysPrompt;
        }

        public int getMaxIters() {
            return maxIters;
        }

        public void setMaxIters(int maxIters) {
            this.maxIters = maxIters;
        }

        public String getWorkspace() {
            return workspace;
        }

        public void setWorkspace(String workspace) {
            this.workspace = workspace;
        }

        public String getDefaultSessionId() {
            return defaultSessionId;
        }

        public void setDefaultSessionId(String defaultSessionId) {
            this.defaultSessionId = defaultSessionId;
        }

        public boolean isAutoBindSubagents() {
            return autoBindSubagents;
        }

        public void setAutoBindSubagents(boolean autoBindSubagents) {
            this.autoBindSubagents = autoBindSubagents;
        }
    }
}
