package io.github.loongmain.agent.subagent;

import io.agentscope.core.agent.Agent;
import io.github.loongmain.agent.manager.ReactAgentManager;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 动态子 Agent 注册表。
 *
 * <p>本类只依赖 {@code agentscope-core}，不依赖 {@code agentscope-harness}：</p>
 * <ul>
 *   <li>注册表只负责登记、查找、解析：{@code register / replace / remove / resolve}。</li>
 *   <li>挂载到 HarnessAgent 通过 {@link #bindTo(SubagentBinder)} 回调完成，
 *       使用方在自己的配置或构建代码里用一行方法引用接入：
 *       {@code registry.bindTo(harnessBuilder::subagentFactory)}。</li>
 * </ul>
 *
 * <p>Spring Boot 自动配置会为 {@code loongmain.agent.agents} 中的每个 agent 自动注册一条记录，
 * 名称是配置 key（也就是 harness 的 {@code agent_id}），目标是
 * {@code ReactAgentManager} 管理的那个 ReActAgent 实例。依赖方只需在 build
 * {@code HarnessAgent} 之前调用 {@link #bindTo(SubagentBinder)} 即可。</p>
 *
 * <h2>名称与描述</h2>
 * <p>harness 的 {@code subagentFactory(name, description, factory)} 每次 spawn 时只把
 * {@code agent_id}（本注册表中的名称）交给工厂，<strong>不会</strong>传 RuntimeContext。
 * 因此本注册表的提供者不参与按 userId / 租户做条件路由，只按名称解析。需要不同上下文使用不同
 * 子 Agent 时，请在业务侧为不同 agent key 分别配置，并结合 harness 自身的能力。</p>
 *
 * <h2>运行时替换</h2>
 * <p>{@link #replace(String, Agent)} / {@link #register(String, String, Agent)} 对同名条目的
 * 更新会在下一次 spawn 时生效：绑定时交给 harness 的工厂每次都会回到本注册表重新解析，
 * 无需重建主 agent。已 build 的 HarnessAgent 在创建时固定了子 Agent 名称集合，因此
 * <strong>新增</strong>（此前不存在的）名称需要在 build 前注册；若 build 后才新增，需要再次调用
 * {@link #bindTo(SubagentBinder)} 并重建主 agent。删除已有名称后，该名称仍会出现在已 build 的
 * 主 agent 列表中，但 spawn 时会抛出 {@link IllegalStateException}。</p>
 *
 * <p>本类线程安全，可在运行时被业务线程并发 register / replace，同时供多个会话的 agent 调用。</p>
 */
public final class DynamicSubagentRegistry {

    /**
     * 内部条目：名称 -> (描述, 提供者)。
     */
    private record Entry(String description, SubagentProvider provider) {
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    // ---------------------------------------------------------------------
    // 注册：静态 Agent 对象
    // ---------------------------------------------------------------------

    /**
     * 注册一个静态子 Agent（描述默认取注册名称）。
     */
    public DynamicSubagentRegistry register(String name, Agent agent) {
        return register(name, name, agent);
    }

    /**
     * 注册一个静态子 Agent，并给出展示/选择用的描述。
     *
     * <p>同名条目已存在时覆盖旧条目。已经通过 {@link #bindTo(SubagentBinder)} 绑定过的名称，
     * 下一次 spawn 会直接使用新条目。</p>
     */
    public DynamicSubagentRegistry register(String name, String description, Agent agent) {
        requireNonBlank(name);
        requireNonNull(agent, "agent");
        return register(name, description, (agentName) -> agent);
    }

    // ---------------------------------------------------------------------
    // 注册：按名称解析的选择器
    // ---------------------------------------------------------------------

    /**
     * 注册一个每次 spawn 时解析目标 Agent 的选择器（描述默认取注册名称）。
     */
    public DynamicSubagentRegistry register(String name, SubagentProvider provider) {
        return register(name, name, provider);
    }

    /**
     * 注册一个每次 spawn 时解析目标 Agent 的选择器，并给出描述。
     *
     * <p>同名条目已存在时覆盖旧条目。已经通过 {@link #bindTo(SubagentBinder)} 绑定过的名称，
     * 下一次 spawn 会直接使用新条目。</p>
     */
    public DynamicSubagentRegistry register(
            String name, String description, SubagentProvider provider) {
        requireNonBlank(name);
        requireNonNull(provider, "provider");
        synchronized (entries) {
            entries.put(name, new Entry(normalizeDescription(description, name), provider));
        }
        return this;
    }

    // ---------------------------------------------------------------------
    // 运行时变更
    // ---------------------------------------------------------------------

    /**
     * 热替换：把某个名称的绑定替换为固定的 Agent 实例。
     * 下一次 spawn 即生效，无需重建主 agent。
     *
     * @throws IllegalArgumentException 名称不存在时
     */
    public DynamicSubagentRegistry replace(String name, Agent agent) {
        requireNonBlank(name);
        requireNonNull(agent, "agent");
        return replace(name, (agentName) -> agent);
    }

    /**
     * 热替换：把某个名称的绑定替换为新的选择器。
     *
     * @throws IllegalArgumentException 名称不存在时
     */
    public DynamicSubagentRegistry replace(String name, SubagentProvider provider) {
        requireNonBlank(name);
        requireNonNull(provider, "provider");
        synchronized (entries) {
            Entry old = entries.get(name);
            if (old == null) {
                throw new IllegalArgumentException("No subagent registered with name: " + name);
            }
            entries.put(name, new Entry(old.description(), provider));
        }
        return this;
    }

    /**
     * 移除某个子 Agent 绑定。
     *
     * @throws IllegalArgumentException 名称不存在时
     */
    public DynamicSubagentRegistry remove(String name) {
        synchronized (entries) {
            Entry removed = entries.remove(name);
            if (removed == null) {
                throw new IllegalArgumentException("No subagent registered with name: " + name);
            }
        }
        return this;
    }

    /**
     * 是否包含某个名称的绑定。
     */
    public boolean contains(String name) {
        synchronized (entries) {
            return entries.containsKey(name);
        }
    }

    /**
     * 当前注册数量。
     */
    public int size() {
        synchronized (entries) {
            return entries.size();
        }
    }

    // ---------------------------------------------------------------------
    // 绑定到主 Agent
    // ---------------------------------------------------------------------

    /**
     * 把注册表中当前所有条目通过回调交给使用方，由其接入主 Agent 的构建器。
     *
     * <p>本方法不依赖 HarnessAgent 类型，核心库只依赖 agentscope-core。使用方在自己的项目里通常一行即可：</p>
     *
     * <pre>{@code
     * HarnessAgent.Builder builder = HarnessAgent.builder()...;
     * registry.bindTo(builder::subagentFactory);
     * HarnessAgent orchestrator = builder.build();
     * }</pre>
     *
     * <p>回调收到的是 {@code (name, description, Function<String, Agent> factory)}：工厂每次被调用都会
     * 重新调 {@link #resolve(String)}，因此 {@link #replace(String, Agent)} 之后的下一次 spawn
     * 自动生效；名称集合则以调用本方法时的快照为准。</p>
     *
     * <p>可在 build 之前调用多次；后一次绑定会用最新快照覆盖同名条目的工厂。</p>
     */
    public DynamicSubagentRegistry bindTo(SubagentBinder binder) {
        requireNonNull(binder, "binder");
        // 快照一份，避免绑定过程中并发修改导致 ConcurrentModificationException
        Map<String, Entry> snapshot;
        synchronized (entries) {
            snapshot = new LinkedHashMap<>(entries);
        }
        for (Map.Entry<String, Entry> e : snapshot.entrySet()) {
            String name = e.getKey();
            binder.bind(name, e.getValue().description(), ignoredAgentName -> resolve(name));
        }
        return this;
    }

    /**
     * 按名称解析出目标 Agent。
     *
     * <p>每次 spawn 都会重新解析，因此同名条目的 register / replace 对已有绑定立即生效。</p>
     *
     * @throws IllegalStateException 名称不存在（从未注册，或已被 remove）时
     */
    public Agent resolve(String name) {
        Entry entry;
        synchronized (entries) {
            entry = entries.get(name);
        }
        if (entry == null) {
            throw new IllegalStateException(
                    "Subagent '" + name + "' was removed or never registered");
        }
        return entry.provider().resolve(name);
    }

    // ---------------------------------------------------------------------
    // 工具方法
    // ---------------------------------------------------------------------

    private static String normalizeDescription(String description, String name) {
        return description == null || description.trim().isEmpty() ? name : description.trim();
    }

    private static void requireNonNull(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }

    private static void requireNonBlank(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("name must not be blank");
        }
    }
}
