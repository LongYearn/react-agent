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
io.github.loongmain.agent.autoconfigure.ReactAgentAutoConfiguration
io.github.loongmain.agent.autoconfigure.ReactAgentMemoryAutoConfiguration
io.github.loongmain.agent.autoconfigure.HarnessAgentAutoConfiguration
io.github.loongmain.agent.config.ReactAgentProperties
io.github.loongmain.agent.config.HarnessAgentCustomizer
io.github.loongmain.agent.config.ReactAgentToolkitCustomizer
io.github.loongmain.agent.manager.ReactAgentManager
io.github.loongmain.agent.manager.HarnessAgentManager
io.github.loongmain.agent.service.ReactAgentService
io.github.loongmain.agent.service.ReactAgentChatRequest
io.github.loongmain.agent.service.ReactAgentChatResponse
io.github.loongmain.agent.subagent.DynamicSubagentRegistry
io.github.loongmain.agent.subagent.SubagentBinder
io.github.loongmain.agent.subagent.SubagentProvider
io.github.loongmain.agent.memory.ReactAgentStateStoreFactory
io.github.loongmain.agent.memory.NamespacedAgentStateStore
```

### 包结构

按 Spring Boot Starter 的惯例把自动配置、配置属性、工厂、管理器、服务、存储等按职责分包。
依赖方只需要 import 自己直接使用的类型：

| 包 | 职责 | 主要类 |
| --- | --- | --- |
| `io.github.loongmain.agent.autoconfigure` | Spring Boot 自动配置与条件装配 | `ReactAgentAutoConfiguration`、`ReactAgentMemoryAutoConfiguration`、`HarnessAgentAutoConfiguration` |
| `io.github.loongmain.agent.config` | `loongmain.agent.*` 配置属性与扩展点接口 | `ReactAgentProperties`、`ReactAgentToolkitCustomizer`、`HarnessAgentCustomizer` |
| `io.github.loongmain.agent.factory` | 根据配置构建底层 Agent | `ReactAgentFactory`、`HarnessAgentFactory`、`ReactAgentInstance` |
| `io.github.loongmain.agent.manager` | Agent 创建后的持有与生命周期管理 | `ReactAgentManager`、`DefaultReactAgentManager`、`HarnessAgentManager`、`DefaultHarnessAgentManager`|
| `io.github.loongmain.agent.service` | 对话门面与请求/响应 DTO | `ReactAgentService`、`ReactAgentChatRequest`、`ReactAgentChatResponse` |
| `io.github.loongmain.agent.memory` | 会话状态存储 | `ReactAgentStateStoreFactory`、`NamespacedAgentStateStore` |
| `io.github.loongmain.agent.prompt` | 内置系统提示词 | `ReactAgentPrompts` |
| `io.github.loongmain.agent.subagent` | 子 Agent 动态注册与 Harness 绑定 | `DynamicSubagentRegistry`、`SubagentBinder`、`SubagentProvider` |
| `io.github.loongmain.agent.tool` | 内置工具及自定义 HTTP 工具支持 | `WeatherTool`、`AmapTool`、`WebSearchTool`、`HttpToolSupport` |
| `io.github.loongmain.agent.mcp` | MCP 服务注册 | `McpServerRegistrar` |

Spring Boot 自动配置入口仍通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
注册（`io.github.loongmain.agent.autoconfigure.ReactAgentAutoConfiguration` 与
`io.github.loongmain.agent.autoconfigure.HarnessAgentAutoConfiguration`），依赖方的
`@ComponentScan` 不需要扫描本库的包。

## 能力

- 配置文件中通过 `loongmain.agent.agents` 定义任意数量的 ReActAgent；
- 每个 agent 可以独立配置名称、描述、模型、系统提示词、最大迭代次数；
- 默认使用 `InMemoryAgentStateStore`，通过 agent 命名空间隔离会话上下文；
- 可通过 `loongmain.agent.memory` 切换本地文件、Redis、MySQL、PostgreSQL、MongoDB 或自定义 Bean 存储；
- 工具在 `loongmain.agent.tools` 统一定义，agent 通过工具类型选择需要的工具；
- MCP 服务在 `loongmain.agent.mcp.servers` 统一定义，agent 通过服务 key 选择需要的 MCP；
- `ReactAgentManager` 按 key 获取原始 `ReActAgent`；
- 自动把 yml 中配置的每个 agent 注册进 `DynamicSubagentRegistry`，依赖方 build `HarnessAgent` 时可一行挂载为子 Agent；
- 依赖方引入 `agentscope-harness` 后，可通过 `loongmain.agent.harness` 自动创建 `HarnessAgent` 并把注册表中的 ReActAgent 注册为其子 Agent；
- `ReactAgentService` 提供统一的 userId/sessionId 对话便捷方法；
- 提供 `ReactAgentStateStoreFactory` 扩展点，可完全自定义会话存储工厂；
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
| `loongmain.agent.memory` | `type: in-memory` | 会话状态存储，支持本地/远程 AgentStateStore，详见“会话内存” |

## 使用 `ReactAgentManager`

web 项目注入 `ReactAgentManager` 后可以按 key 获取任意 agent：

```java
import io.github.loongmain.agent.manager.ReactAgentManager;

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

## 动态注册为 HarnessAgent 的子 Agent

自动配置会额外提供一个 `DynamicSubagentRegistry` Bean，并在创建时把
`loongmain.agent.agents` 中的每个 agent 注册进去：

- 注册名称（harness 的 `agent_id`）就是 `loongmain.agent.agents` 下的配置 key；
- 描述按 `description` → `name` → 配置 key 的顺序回退，建议在 yml 中显式写 `description`，
  便于主 Agent 选择合适的子 Agent；
- 每次 spawn 解析到的都是 `ReactAgentManager` 管理的同一个 `ReActAgent` 实例，
  模型、系统提示词、工具、MCP 和会话存储全部沿用 yml 配置，无需手工重新构造。

```yaml
loongmain:
  agent:
    agents:
      weather-guide:
        name: weather_guide
        description: 天气与出行提示专家
        provider: siliconflow
        model: Qwen2-5-7B-Instruct
        max-iters: 5
        tools:
          - weather
        sys-prompt: |
          你是一个天气与出行提示助手
```

依赖方在自己的项目里 build `HarnessAgent` 时注入 `DynamicSubagentRegistry`，
用一行方法引用把 yml 中配置的 ReActAgent 全部注册为主 Agent 可调用的子 Agent：

```java
import io.github.loongmain.agent.subagent.DynamicSubagentRegistry;

@Resource
private ChatModelRouter chatModelRouter;
@Resource
private DynamicSubagentRegistry dynamicSubagentRegistry;

HarnessAgent.Builder builder = HarnessAgent.builder()
        .name("p-harness")
        .model(chatModelRouter.getModel("siliconflow"))
        .workspace(Path.of("./workspace"));

// 动态注册：无需逐个手写 subagentFactory 名称、描述与实例
dynamicSubagentRegistry.bindTo(builder::subagentFactory);

HarnessAgent harnessAgent = builder.build();
```

`agentscope-harness` 是 `react-agent` 的可选依赖，依赖方需要在自己的项目中显式引入
`agentscope-harness`；核心库通过 `SubagentBinder` 方法引用接入，不强制依赖 harness。

### HarnessAgent 自动配置（推荐）

引入 `agentscope-harness` 后，自动配置会额外提供 `HarnessAgentManager` 和 `HarnessAgent` Bean，
读取 `loongmain.agent.harness` 配置并在创建时自动调用 `DynamicSubagentRegistry.bindTo(...)`
把 yml 中的 ReActAgent 全部注册为子 Agent，依赖方无需自己写 build 代码：

```yaml
loongmain:
  agent:
    harness:
      enabled: true
      name: p-harness
      description: 主 Agent，负责调度子 Agent
      provider: deepseek
      model: chat
      workspace: ./workspace
      max-iters: 10
      default-session-id: default
      auto-bind-subagents: true   # true 时自动注册 DynamicSubagentRegistry 中的全部子 Agent
```

直接注入即可使用：

```java
@Service
public class MyHarnessService {
    private final HarnessAgent harnessAgent;

    public MyHarnessService(HarnessAgent harnessAgent) {
        this.harnessAgent = harnessAgent;
    }
}
```

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `loongmain.agent.harness.enabled` | `true` | 是否启用自动配置 |
| `loongmain.agent.harness.name` | `agent-id` 或 `harness-agent` | 名称 |
| `loongmain.agent.harness.agent-id` | `name` | 主 Agent 身份标识，状态存储命名空间按 `harness:<agent-id>` 隔离 |
| `loongmain.agent.harness.description` | `name` | 描述 |
| `loongmain.agent.harness.provider` | 当前激活厂商 | 模型厂商 |
| `loongmain.agent.harness.model` | 厂商默认模型 | 模型 key |
| `loongmain.agent.harness.sys-prompt` | 无 | 系统提示词 |
| `loongmain.agent.harness.max-iters` | `10` | 最大迭代次数 |
| `loongmain.agent.harness.workspace` | harness 默认工作目录 | 工作目录 |
| `loongmain.agent.harness.default-session-id` | 顶层 `default-session-id`，否则 `default` | 默认 session id |
| `loongmain.agent.harness.auto-bind-subagents` | `true` | 创建时是否自动把 `DynamicSubagentRegistry` 中的全部子 Agent 注册到该 HarnessAgent |

自动配置在以下情况会退避（不创建上面的 Bean，依赖方可继续手工 build）：
classpath 上没有 `agentscope-harness`、`loongmain.agent.enabled=false` 或
`loongmain.agent.harness.enabled=false`、或者容器里已经定义了 `HarnessAgent` / `HarnessAgentManager` Bean。

需要在自动绑定之外追加自定义子 Agent 或调整 Builder 时，可注册 `HarnessAgentCustomizer` Bean，
它在自动绑定之后按 Spring `@Order` 顺序执行：

```java
import io.github.loongmain.agent.config.HarnessAgentCustomizer;

@Bean
HarnessAgentCustomizer extraSubagents(Agent myAuditorAgent) {
    return (agentId, builder) ->
            builder.subagentFactory("auditor", "代码审计专家", name -> myAuditorAgent);
}
```

如不想使用自动配置，也可以手工 build（此时用 `DynamicSubagentRegistry.bindTo` 方法引用接入）：

```java
import io.github.loongmain.agent.subagent.DynamicSubagentRegistry;

HarnessAgent.Builder builder = HarnessAgent.builder()
        .name("p-harness")
        .model(chatModelRouter.getModel("siliconflow"))
        .workspace(Path.of("./workspace"));
dynamicSubagentRegistry.bindTo(builder::subagentFactory);
HarnessAgent harnessAgent = builder.build();
```

### 运行时动态变更

```java
registry.register("custom-agent", "自定义专家", myAgent); // 新增（此前不存在的名称）
registry.replace("weather-guide", anotherAgent);          // 热替换已有名称
registry.remove("weather-guide");                         // 移除绑定
registry.contains("weather-guide");
registry.size();
```

- 同名 `replace` / `register` 会在下一次 spawn 时生效，已 build 的主 Agent 无需重建；
- 已 build 的 `HarnessAgent` 在创建时固定了子 Agent 名称集合，因此**新增名称**需要在 build
  前注册；如果 build 之后才新增，请再次调用 `bindTo` 并重建主 Agent；
- `remove` 以后，旧名称仍留在已经 build 的主 Agent 列表中，但真正 spawn 时会抛出
  `IllegalStateException`，请同时重建主 Agent 以刷新列表；
- `SubagentProvider` 每次 spawn 回调时只收到 `agent_id` 名称，不包含父会话的
  `RuntimeContext`，因此不提供按 userId / 租户的条件路由；需要区分时请准备不同配置 key。

## 使用 `ReactAgentService`

如果只关心多轮对话，可以直接使用 `ReactAgentService`：

```java
import io.github.loongmain.agent.service.ReactAgentChatRequest;
import io.github.loongmain.agent.service.ReactAgentChatResponse;
import io.github.loongmain.agent.service.ReactAgentService;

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
默认使用本地内存，并支持通过 `loongmain.agent.memory` 切换到本地文件或远程服务：

```yaml
loongmain:
  agent:
    memory:
      type: in-memory
```

多个 agent 共享同一个后端 store，但每个 agent 的访问会通过
`NamespacedAgentStateStore` 加上 agent 命名空间，因此：

- 同一个 agent 的不同用户/会话互相隔离；
- 不同 agent 即使使用相同 userId/sessionId，也不会串上下文；
- 默认 `in-memory` 在 JVM 重启后丢失；
- 多实例部署时应使用 Redis/MySQL/PostgreSQL/MongoDB 等共享存储。

### 支持的 memory 类型

| type | 本地/远程 | 说明 |
| --- | --- | --- |
| `in-memory` | 本地 | 默认，使用 `InMemoryAgentStateStore` |
| `json-file` | 本地 | 使用 `JsonFileAgentStateStore`，通过 `path` 指定根目录 |
| `redis` | 远程 | 使用 `RedisAgentStateStore`，需要 Redis 连接地址 |
| `mysql` | 远程 | 使用 `MysqlAgentStateStore`，使用 Spring DataSource |
| `postgresql` | 远程 | 使用 `PostgresAgentStateStore`，使用 Spring DataSource |
| `mongodb` | 远程 | 使用 `MongoAgentStateStore` |
| `bean` | 自定义 | 使用容器中的任意 `AgentStateStore` Bean |

`loongmain.agent.memory` 字段：

| 字段 | 适用类型 | 说明 |
| --- | --- | --- |
| `type` | 全部 | `in-memory`、`json-file`、`redis`、`mysql`、`postgresql`、`mongodb`、`bean` |
| `path` | `json-file` | 本地根目录，默认 `~/.agentscope/state` |
| `url` | `redis` | Redis 连接地址 |
| `key-prefix` | `redis` | Redis key 前缀，默认 `agentscope:session:` |
| `data-source-bean` | `mysql`、`postgresql` | DataSource Bean 名称；省略时要求容器中只有一个 DataSource |
| `database` | `mysql`、`mongodb` | MySQL 数据库名 / MongoDB 数据库名 |
| `schema` | `postgresql` | PostgreSQL schema，默认 `agentscope` |
| `table` | `mysql`、`postgresql` | 表名，默认 `agentscope_sessions` |
| `create-if-not-exist` | `mysql`、`postgresql` | 是否自动建库/schema 和表，默认 `false` |
| `connection-string` | `mongodb` | MongoDB 连接串 |
| `collection` | `mongodb` | 集合名，默认 `agentscope_sessions` |
| `ttl-days` | `mongodb` | 会话 TTL 天数 |
| `bean-name` | `bean` | 自定义 `AgentStateStore` Bean 名称；省略时要求容器中只有一个 |

示例：

```yaml
loongmain:
  agent:
    memory:
      # 本地文件
      type: json-file
      path: /var/lib/react-agent/sessions
```

```yaml
loongmain:
  agent:
    memory:
      # Redis
      type: redis
      url: redis://:password@localhost:6379/0
      key-prefix: "paragon:agent:session:"
```

```yaml
loongmain:
  agent:
    memory:
      # MySQL，使用 Spring 容器中的 DataSource
      type: mysql
      data-source-bean: dataSource     # 可省略，只有一个 DataSource 时自动选择
      database: paragon
      table: react_agent_sessions
      create-if-not-exist: false       # true 会尝试自动建库和建表
```

```yaml
loongmain:
  agent:
    memory:
      # PostgreSQL
      type: postgresql
      data-source-bean: dataSource
      schema: public
      table: react_agent_sessions
      create-if-not-exist: false
```

```yaml
loongmain:
  agent:
    memory:
      # MongoDB
      type: mongodb
      connection-string: mongodb://localhost:27017
      database: agentscope
      collection: agentscope_sessions
      ttl-days: 30
```

```yaml
loongmain:
  agent:
    memory:
      # 使用自定义 AgentStateStore Bean
      type: bean
      bean-name: myAgentStateStore
```

远程类型需要在依赖方额外引入对应的 AgentScope 扩展；版本由 `agent-starter-parent` 管理：

```xml
<!-- Redis -->
<dependency>
    <groupId>io.agentscope</groupId>
    <artifactId>agentscope-extensions-redis</artifactId>
</dependency>

<!-- MySQL -->
<dependency>
    <groupId>io.agentscope</groupId>
    <artifactId>agentscope-extensions-mysql</artifactId>
</dependency>

<!-- PostgreSQL -->
<dependency>
    <groupId>io.agentscope</groupId>
    <artifactId>agentscope-extensions-postgresql</artifactId>
</dependency>

<!-- MongoDB -->
<dependency>
    <groupId>io.agentscope</groupId>
    <artifactId>agentscope-extensions-mongodb</artifactId>
</dependency>
```

MySQL/PostgreSQL 类型使用应用中已有的 `DataSource` Bean；Redis 类型通过 `url` 创建 Lettuce
连接；MongoDB 类型通过 `connection-string` 创建客户端。没有选择对应类型时，不会创建这些
客户端。

`create-if-not-exist` 对 MySQL 会尝试创建数据库和表，对 PostgreSQL 会尝试创建 schema 和表。
生产环境如果没有建库权限，建议提前创建表并把该选项保持为 `false`。

如果需要完全控制存储创建逻辑，可以声明自己的 `ReactAgentStateStoreFactory` Bean；此时
`loongmain.agent.memory` 的默认工厂不会生效。

### 关于 Mem0

AgentScope 2.0.5 的 Mem0 扩展提供的是 `Mem0LongTermMemory`，实现的是
`LongTermMemory`（跨会话语义长期记忆），不是 `AgentStateStore`。它不能直接替换
`InMemoryAgentStateStore` 来保存完整会话记录；并且 AgentScope 2.0.0 起
`LongTermMemory` 已标记为 deprecated。

因此会话记录使用上述 `memory`（`AgentStateStore`）配置。如果后续确实需要 Mem0 作为
长期语义记忆，应作为单独的 `long-term-memory` 能力设计，而不是和会话状态存储混在一起。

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
import io.github.loongmain.agent.config.ReactAgentToolkitCustomizer;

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
- agent 命名空间隔离；
- JSON 文件会话持久化及跨上下文恢复；
- 自定义 `AgentStateStore` Bean；
- 默认 agent；
- 清空指定 agent 会话；
- MCP 配置绑定；
- 未配置工具校验；
- 网页搜索、天气、高德工具请求与响应解析。

## License

本项目使用 [Apache License, Version 2.0](LICENSE)。
