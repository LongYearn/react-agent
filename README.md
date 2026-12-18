# react-agent

基于 **AgentScope Java 2.0.5 ReActAgent** 的多 Agent Starter。

它是一个可发布到 Maven Central 的普通 Starter jar，不包含独立 Web Server。其他 Spring Boot
web 服务依赖坐标并添加 `loongmain.agent.*` 配置后，即可通过配置创建多个独立的 ReActAgent。

坐标：

```text
io.github.loongmain:react-agent:0.1.0-SNAPSHOT
```

配置根节点：

```text
loongmain.agent
```

主要类：

```text
ReactAgentProperties
ReactAgentAutoConfiguration
ReactAgentManager
ReactAgentService
```

## 能力

- 配置文件中通过 `loongmain.agent.agents` 定义任意数量的 ReActAgent；
- 每个 agent 可以独立配置名称、描述、模型、系统提示词、最大迭代次数；
- 每个 agent 默认拥有独立的 `InMemoryAgentStateStore`，会话上下文互不串扰；
- 工具在 `loongmain.agent.tools` 统一定义，agent 通过工具类型选择需要的工具；
- MCP 服务在 `loongmain.agent.mcp.servers` 统一定义，agent 通过服务 key 选择需要的 MCP；
- `ReactAgentManager` 按 key 获取原始 `ReActAgent`；
- `ReactAgentService` 提供统一的 userId/sessionId 对话便捷方法；
- 提供 `ReactAgentStateStoreFactory` 扩展点，后续可替换为 Redis/数据库型状态存储；
- 提供 `ReactAgentToolkitCustomizer` 扩展点，追加自定义工具。

## Maven 依赖

`react-agent` 已由 `agent-starter-parent` BOM 管理版本。web 项目如果已经使用该 BOM：

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>io.github.loongmain</groupId>
            <artifactId>agent-starter-parent</artifactId>
            <version>0.1.0-SNAPSHOT</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependency>
    <groupId>io.github.loongmain</groupId>
    <artifactId>react-agent</artifactId>
</dependency>
```

如果 web 项目不想导入 BOM，也可以显式写：

```xml
<dependency>
    <groupId>io.github.loongmain</groupId>
    <artifactId>react-agent</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

## 最小配置：多个 Agent

所有配置统一从 `loongmain` 开始。`model-router` 和 `agent` 是 `loongmain` 下的两个节点：

```yaml
loongmain:
  model-router:
    chat:
      default-provider: deepseek
      providers:
        deepseek:
          protocol: deepseek
          api-key: ${DEEPSEEK_API_KEY:}
          base-url: https://api.deepseek.com
          endpoint-path: /chat/completions
          default-model: chat
          models:
            chat:
              model-name: deepseek-chat

  agent:
    default-agent: elderly-care
    request-timeout: 2m

    tools:
      web-search:
        provider: bocha
        api-key: ${BOCHA_API_KEY:}
      weather:
        default-days: 3
      amap:
        api-key: ${AMAP_API_KEY:}

    agents:
      elderly-care:
        name: elderly_care_assistant
        provider: deepseek
        model: chat
        max-iters: 10
        tools:
          - web-search
          - weather
          - amap
        sys-prompt: |
          你是一个养老生活助手，帮助老人和家属解决养老政策、社区养老、健康科普、
          生活照护、天气和位置查询等问题。健康问题只提供一般性建议，紧急情况提醒拨打 120。

      weather-guide:
        name: weather_guide
        provider: deepseek
        model: chat
        max-iters: 5
        tools:
          - weather
        sys-prompt: |
          你是一个天气与出行提示助手，回答简洁，并提醒老人注意防寒、防暑、防滑。
```

这样会创建两个 ReActAgent：`elderly-care` 和 `weather-guide`。

## 配置字段

### Agent 字段

`loongmain.agent.agents.<agentKey>`：

| 字段 | 默认值 | 说明 |
| --- | --- | --- |
| `name` | agentKey | Agent 名称 |
| `description` | 空 | Agent 描述 |
| `provider` | 当前激活厂商 | `chat-model-router` 厂商 key |
| `model` | 厂商默认模型 | `chat-model-router` 模型别名 |
| `sys-prompt` | 内置通用提示词 | 系统提示词 |
| `max-iters` | `10` | 最大 ReAct 迭代轮数 |
| `tools` | 全部启用工具 | 可选 `web-search`、`weather`、`amap`；`[]` 表示不使用内置工具 |
| `mcp-servers` | 全部启用 MCP | MCP 服务 key 列表；`[]` 表示不使用 MCP |

### 顶层字段

| 字段 | 默认值 | 说明 |
| --- | --- | --- |
| `loongmain.agent.enabled` | `true` | 是否启用自动配置 |
| `loongmain.agent.default-agent` | 第一个 agent | 默认 agent key |
| `loongmain.agent.default-user-id` | `anonymous` | 请求未提供 userId 时使用 |
| `loongmain.agent.default-session-id` | `default` | ReActAgent 的默认 session id |
| `loongmain.agent.request-timeout` | `2m` | 单次对话超时 |

## 使用 `ReactAgentManager`

web 项目注入 `ReactAgentManager` 后可以按 key 获取任意 agent：

```java
@Service
public class MyAgentFacade {

    private final ReactAgentManager agentManager;

    public MyAgentFacade(ReactAgentManager agentManager) {
        this.agentManager = agentManager;
    }

    public ReActAgent elderlyCareAgent() {
        return agentManager.getAgent("elderly-care");
    }
}
```

调用 AgentScope 原生 API：

```java
ReActAgent agent = agentManager.getAgent("elderly-care");
Msg reply = agent.call(
        "附近有养老院吗？",
        RuntimeContext.builder()
                .userId("user-1")
                .sessionId("session-1")
                .build())
        .block();
```

`ReactAgentManager` 还提供：

```java
manager.getAgent();                  // 默认 agent
manager.getAgent("elderly-care");   // 指定 agent
manager.agentKeys();                // 所有 agent key
manager.defaultAgentKey();          // 默认 agent key
manager.clearContext("elderly-care", "user-1", "session-1");
```

## 使用 `ReactAgentService`

如果只关心多轮对话，可以直接使用 `ReactAgentService`：

```java
@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final ReactAgentService agentService;

    public AgentController(ReactAgentService agentService) {
        this.agentService = agentService;
    }

    @PostMapping("/chat")
    public ReactAgentChatResponse chat(@RequestBody ReactAgentChatRequest request) {
        return agentService.chat(request);
    }

    @DeleteMapping("/{agentKey}/sessions/{sessionId}")
    public void clear(@PathVariable String agentKey,
                      @RequestParam String userId,
                      @PathVariable String sessionId) {
        agentService.clearContext(agentKey, userId, sessionId);
    }
}
```

请求示例：

```json
{
  "agentKey": "elderly-care",
  "userId": "user-1",
  "sessionId": "session-1",
  "message": "附近有养老院吗？"
}
```

响应示例：

```json
{
  "agentKey": "elderly-care",
  "userId": "user-1",
  "sessionId": "session-1",
  "reply": "..."
}
```

`agentKey` 为空时使用默认 agent；`sessionId` 为空时会生成并返回新的 sessionId；后续带同一个
`agentKey + userId + sessionId` 即可延续上下文。

## 会话内存

AgentScope 2.0.5 使用 `AgentStateStore` 按 `(userId, sessionId)` 保存对话上下文。`react-agent`
为每个配置的 agent 单独创建一个 store，因此：

- 同一个 agent 的不同用户/会话互相隔离；
- 不同 agent 即使使用相同 userId/sessionId，也不会串上下文；
- 默认使用 `InMemoryAgentStateStore`，JVM 重启后丢失；
- 多实例部署时，需要替换为共享型存储。

如果需要替换本地内存，可以提供 `ReactAgentStateStoreFactory` Bean，并用 `agentKey` 做命名空间：

```java
@Bean
ReactAgentStateStoreFactory stateStoreFactory() {
    return agentKey -> new RedisAgentStateStore(agentKey);
}
```

## 工具

工具统一配置在 `loongmain.agent.tools`，agent 通过 `tools` 选择：

```yaml
loongmain:
  agent:
    tools:
      web-search:
        provider: bocha             # bocha | tavily
        api-key: ${BOCHA_API_KEY:}
        max-results: 5
        timeout: 20s
      weather:
        default-days: 3
      amap:
        api-key: ${AMAP_API_KEY:}
```

可用工具类型：

| key | 工具名 | 说明 |
| --- | --- | --- |
| `web-search` | `web_search` | 网页搜索，支持 Bocha 和 Tavily |
| `weather` | `weather_forecast` | Open-Meteo 当前天气和预报 |
| `amap` | `amap_geocode`、`amap_reverse_geocode`、`amap_search_nearby` | 高德地址解析、逆地理编码和附近搜索 |

如果 agent 的 `tools` 为 `null`（配置文件中省略），使用全部已启用工具；如果写 `tools: []`，
则停用所有内置工具。

高德接口使用 Web 服务 API Key（不是 Web 端 JS Key），坐标体系为 GCJ-02。

## MCP

MCP 服务统一配置在 `loongmain.agent.mcp.servers`，agent 通过 `mcp-servers` 选择：

```yaml
loongmain:
  agent:
    mcp:
      enabled: true
      fail-fast: true
      servers:
        local-http:
          transport: streamable-http
          url: http://127.0.0.1:9000/mcp
          headers:
            Authorization: Bearer ${LOCAL_MCP_TOKEN:}
          timeout: 60s
          initialization-timeout: 30s
          protocol-versions:
            - "2024-11-05"
        filesystem:
          transport: stdio
          command: npx
          args:
            - "-y"
            - "@modelcontextprotocol/server-filesystem"
            - "/data"

    agents:
      elderly-care:
        mcp-servers:
          - local-http
      weather-guide:
        mcp-servers: []
```

支持 `stdio`、`sse`、`streamable-http`。每个 agent 独立创建并使用各自的 MCP 客户端；
应用关闭时由 `ReactAgentManager` 释放对应的 Toolkit 和 MCP 客户端。`mcp-servers` 省略时使用全部启用的 MCP 服务，空集合表示不使用 MCP。

## 自定义工具

提供 `ReactAgentToolkitCustomizer` Bean，可以按 agentKey 追加自定义工具：

```java
@Bean
ReactAgentToolkitCustomizer customTools() {
    return (agentKey, toolkit) -> {
        if ("elderly-care".equals(agentKey)) {
            toolkit.registerTool(new ElderlyCarePolicyTool());
        }
    };
}
```

该扩展会在内置工具注册完成后、ReActAgent 构建前调用。

## 发布到 Maven Central

本项目以 `agent-starter-parent` 为 parent，并继承其 GPG 签名和
`central-publishing-maven-plugin` 配置，带有完整的 `url`、`licenses`、`developers`、`scm`
元数据以及 sources/javadoc 构件。

发布顺序：

```bash
mvn -f ../agent-starter-parent/pom.xml clean deploy
mvn -f pom.xml clean deploy
```

父 POM 已新增：

```xml
<dependency>
    <groupId>io.github.loongmain</groupId>
    <artifactId>react-agent</artifactId>
    <version>${react-agent.version}</version>
</dependency>
```

发布前确认 `central` server、GPG 私钥和 `io.github.loongmain` namespace 已配置。发布父 POM
后，其他 web 服务只需依赖坐标并添加配置文件即可使用。

## 本地构建

```bash
mvn -f ../agent-starter-parent/pom.xml clean install -Dgpg.skip=true
mvn -f pom.xml clean verify -Dgpg.skip=true
```

当前测试覆盖：

- 多 agent 创建；
- 每个 agent 独立会话上下文；
- 每个 agent 独立工具选择；
- 默认 agent；
- 清空指定 agent 会话；
- MCP 配置绑定；
- 未配置工具校验；
- 网页搜索、天气、高德工具请求与响应解析。

## License

本项目使用 [Apache License, Version 2.0](LICENSE)。
