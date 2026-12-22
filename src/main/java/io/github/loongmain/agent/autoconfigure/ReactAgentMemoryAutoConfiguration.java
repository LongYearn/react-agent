package io.github.loongmain.agent.autoconfigure;

import io.agentscope.core.state.AgentStateStore;
import io.agentscope.core.state.InMemoryAgentStateStore;
import io.agentscope.core.state.JsonFileAgentStateStore;
import io.agentscope.extensions.mongodb.state.MongoAgentStateStore;
import io.agentscope.extensions.mysql.state.MysqlAgentStateStore;
import io.agentscope.extensions.postgresql.state.PostgresAgentStateStore;
import io.agentscope.extensions.redis.state.RedisAgentStateStore;
import io.github.loongmain.agent.config.ReactAgentProperties;
import io.github.loongmain.agent.memory.ConfiguredReactAgentStateStoreFactory;
import io.github.loongmain.agent.memory.NamespacedAgentStateStore;
import io.github.loongmain.agent.memory.ReactAgentStateStoreFactory;
import io.lettuce.core.RedisClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import javax.sql.DataSource;

/**
 * 按 {@code loongmain.agent.memory.type} 创建会话状态存储。
 *
 * <p>所有 agent 共用同一个后端 store，由 {@link NamespacedAgentStateStore} 提供 agent 级别隔离。
 * 远程存储对应的 AgentScope 扩展是可选依赖，只有配置并引入对应扩展时才会生效。
 */
@Configuration(proxyBeanMethods = false)
public class ReactAgentMemoryAutoConfiguration {

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(ReactAgentStateStoreFactory.class)
    @ConditionalOnProperty(prefix = "loongmain.agent.memory", name = "type",
            havingValue = "in-memory", matchIfMissing = true)
    public ReactAgentStateStoreFactory reactAgentInMemoryStateStoreFactory() {
        return new ConfiguredReactAgentStateStoreFactory(
                new InMemoryAgentStateStore(), true);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(ReactAgentStateStoreFactory.class)
    @ConditionalOnProperty(prefix = "loongmain.agent.memory", name = "type",
            havingValue = "json-file")
    public ReactAgentStateStoreFactory reactAgentJsonFileStateStoreFactory(
            ReactAgentProperties properties) {
        ReactAgentProperties.Memory memory = properties.getMemory();
        JsonFileAgentStateStore store = hasText(memory.getPath())
                ? new JsonFileAgentStateStore(Path.of(memory.getPath().trim()))
                : new JsonFileAgentStateStore();
        return new ConfiguredReactAgentStateStoreFactory(store, true);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(ReactAgentStateStoreFactory.class)
    @ConditionalOnProperty(prefix = "loongmain.agent.memory", name = "type",
            havingValue = "bean")
    public ReactAgentStateStoreFactory reactAgentBeanStateStoreFactory(
            ReactAgentProperties properties,
            ApplicationContext applicationContext,
            ObjectProvider<AgentStateStore> agentStateStoreProvider) {
        ReactAgentProperties.Memory memory = properties.getMemory();
        AgentStateStore store;
        if (hasText(memory.getBeanName())) {
            store = applicationContext.getBean(
                    memory.getBeanName().trim(), AgentStateStore.class);
        } else {
            store = agentStateStoreProvider.getIfUnique();
            if (store == null) {
                throw new IllegalStateException(
                        "loongmain.agent.memory.type=bean 需要容器中恰好有一个 "
                                + "AgentStateStore Bean，或通过 "
                                + "loongmain.agent.memory.bean-name 指定 Bean 名称");
            }
        }
        return new ConfiguredReactAgentStateStoreFactory(store, false);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(ReactAgentStateStoreFactory.class)
    @ConditionalOnProperty(prefix = "loongmain.agent.memory", name = "type",
            havingValue = "redis")
    @ConditionalOnClass(name = {
            "io.agentscope.extensions.redis.state.RedisAgentStateStore",
            "io.lettuce.core.RedisClient"
    })
    public ReactAgentStateStoreFactory reactAgentRedisStateStoreFactory(
            ReactAgentProperties properties) {
        ReactAgentProperties.Memory memory = properties.getMemory();
        String url = requireText(memory.getUrl(), "loongmain.agent.memory.url");
        String keyPrefix = hasText(memory.getKeyPrefix())
                ? memory.getKeyPrefix().trim()
                : "agentscope:session:";
        RedisClient redisClient = RedisClient.create(url);
        try {
            RedisAgentStateStore store = RedisAgentStateStore.builder()
                    .lettuceClient(redisClient)
                    .keyPrefix(keyPrefix)
                    .build();
            return new ConfiguredReactAgentStateStoreFactory(store, true);
        } catch (RuntimeException ex) {
            redisClient.shutdown();
            throw ex;
        }
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(ReactAgentStateStoreFactory.class)
    @ConditionalOnProperty(prefix = "loongmain.agent.memory", name = "type",
            havingValue = "mysql")
    @ConditionalOnClass(name = "io.agentscope.extensions.mysql.state.MysqlAgentStateStore")
    public ReactAgentStateStoreFactory reactAgentMysqlStateStoreFactory(
            ReactAgentProperties properties,
            ApplicationContext applicationContext,
            ObjectProvider<DataSource> dataSourceProvider) {
        ReactAgentProperties.Memory memory = properties.getMemory();
        DataSource dataSource = resolveDataSource(
                memory, applicationContext, dataSourceProvider);
        MysqlAgentStateStore store = new MysqlAgentStateStore(
                dataSource,
                memory.getDatabase(),
                memory.getTable(),
                memory.isCreateIfNotExist());
        return new ConfiguredReactAgentStateStoreFactory(store, true);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(ReactAgentStateStoreFactory.class)
    @ConditionalOnProperty(prefix = "loongmain.agent.memory", name = "type",
            havingValue = "postgresql")
    @ConditionalOnClass(name = "io.agentscope.extensions.postgresql.state.PostgresAgentStateStore")
    public ReactAgentStateStoreFactory reactAgentPostgresqlStateStoreFactory(
            ReactAgentProperties properties,
            ApplicationContext applicationContext,
            ObjectProvider<DataSource> dataSourceProvider) {
        ReactAgentProperties.Memory memory = properties.getMemory();
        DataSource dataSource = resolveDataSource(
                memory, applicationContext, dataSourceProvider);
        PostgresAgentStateStore store = new PostgresAgentStateStore(
                dataSource,
                memory.getSchema(),
                memory.getTable(),
                memory.isCreateIfNotExist());
        return new ConfiguredReactAgentStateStoreFactory(store, true);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(ReactAgentStateStoreFactory.class)
    @ConditionalOnProperty(prefix = "loongmain.agent.memory", name = "type",
            havingValue = "mongodb")
    @ConditionalOnClass(name = "io.agentscope.extensions.mongodb.state.MongoAgentStateStore")
    public ReactAgentStateStoreFactory reactAgentMongodbStateStoreFactory(
            ReactAgentProperties properties) {
        ReactAgentProperties.Memory memory = properties.getMemory();
        String connectionString = requireText(
                memory.getConnectionString(),
                "loongmain.agent.memory.connection-string");
        MongoAgentStateStore store = MongoAgentStateStore.builder()
                .connectionString(connectionString)
                .databaseName(memory.getDatabase())
                .collectionName(memory.getCollection())
                .ttlDays(memory.getTtlDays())
                .build();
        return new ConfiguredReactAgentStateStoreFactory(store, true);
    }

    private static DataSource resolveDataSource(
            ReactAgentProperties.Memory memory,
            ApplicationContext applicationContext,
            ObjectProvider<DataSource> dataSourceProvider) {
        if (hasText(memory.getDataSourceBean())) {
            return applicationContext.getBean(
                    memory.getDataSourceBean().trim(), DataSource.class);
        }
        DataSource dataSource = dataSourceProvider.getIfUnique();
        if (dataSource == null) {
            throw new IllegalStateException(
                    "loongmain.agent.memory.type=" + memory.getType()
                            + " 需要一个唯一的 DataSource Bean，或通过 "
                            + "loongmain.agent.memory.data-source-bean 指定 Bean 名称");
        }
        return dataSource;
    }

    private static String requireText(String value, String property) {
        if (!hasText(value)) {
            throw new IllegalArgumentException("缺少必填配置: " + property);
        }
        return value.trim();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
