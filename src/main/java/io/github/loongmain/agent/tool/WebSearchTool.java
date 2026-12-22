package io.github.loongmain.agent.tool;

import io.agentscope.core.model.transport.HttpRequest;
import io.agentscope.core.model.transport.HttpResponse;
import io.agentscope.core.model.transport.HttpTransport;
import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import io.github.loongmain.agent.config.ReactAgentProperties;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 网页搜索工具，支持 Bocha（博查）和 Tavily。
 */
public class WebSearchTool {

    private static final String BOCHA_DEFAULT_BASE_URL = "https://api.bocha.cn";
    private static final String TAVILY_DEFAULT_BASE_URL = "https://api.tavily.com";

    private final ReactAgentProperties.WebSearch properties;
    private final HttpTransport transport;

    public WebSearchTool(ReactAgentProperties.WebSearch properties,
                         HttpTransport transport) {
        this.properties = properties;
        this.transport = transport;
    }

    @Tool(name = "web_search",
            description = """
                    Search public web pages for current information.
                    Use for elderly-care policies, local service information, news, and facts
                    that need up-to-date sources. Returns JSON with result titles, URLs and
                    snippets.
                    """)
    public Mono<String> webSearch(
            @ToolParam(name = "query",
                    description = "Search query, for example: 上海 社区养老服务 补贴政策")
            String query) {
        return Mono.fromCallable(() -> doSearch(query))
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(timeout());
    }

    private String doSearch(String query) {
        if (!HttpToolSupport.hasText(query)) {
            throw new ReactAgentToolException("网页搜索 query 不能为空");
        }
        String apiKey = properties.getApiKey();
        if (!HttpToolSupport.hasText(apiKey)) {
            throw new ReactAgentToolException(
                    "网页搜索未配置 api-key，请设置 loongmain.agent.tools.web-search.api-key");
        }

        String provider = HttpToolSupport.hasText(properties.getProvider())
                ? properties.getProvider().trim().toLowerCase()
                : "bocha";

        SearchResponse response;
        if ("bocha".equals(provider)) {
            response = searchBocha(query.trim(), apiKey.trim());
        } else if ("tavily".equals(provider)) {
            response = searchTavily(query.trim(), apiKey.trim());
        } else {
            throw new ReactAgentToolException(
                    "不支持的网页搜索 provider: " + provider + "，当前支持 bocha、tavily");
        }

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("provider", provider);
        output.put("query", query.trim());
        output.put("searchedAt", Instant.now().toString());
        output.put("results", response.results());
        return HttpToolSupport.toJson(output);
    }

    private SearchResponse searchBocha(String query, String apiKey) {
        int count = Math.max(1, Math.min(properties.getMaxResults(), 50));
        String baseUrl = HttpToolSupport.hasText(properties.getBaseUrl())
                ? properties.getBaseUrl()
                : BOCHA_DEFAULT_BASE_URL;
        String url = HttpToolSupport.url(baseUrl, "/v1/web-search");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", query);
        body.put("count", count);
        body.put("summary", properties.isSummary());
        if (HttpToolSupport.hasText(properties.getFreshness())) {
            body.put("freshness", properties.getFreshness());
        }

        HttpRequest request = HttpRequest.builder()
                .url(url)
                .method("POST")
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .body(HttpToolSupport.toJson(body))
                .build();
        HttpResponse response = HttpToolSupport.execute(transport, request, "Bocha 网页搜索");
        Map<String, Object> root = HttpToolSupport.parseMap(response.getBody(), "Bocha 网页搜索");

        Double code = HttpToolSupport.number(root.get("code"));
        if (code != null && code != 200d) {
            throw new ReactAgentToolException(
                    "Bocha 网页搜索失败: code=" + code + ", msg=" + root.get("msg"));
        }

        Map<String, Object> data = HttpToolSupport.asMap(root.get("data"));
        if (data.isEmpty() && root.containsKey("webPages")) {
            data = root;
        }
        Map<String, Object> webPages = HttpToolSupport.asMap(data.get("webPages"));
        List<Map<String, Object>> values =
                HttpToolSupport.asMapList(webPages.get("value"));

        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> item : values) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("title", item.get("name"));
            result.put("url", item.get("url"));
            result.put("snippet", firstText(item.get("summary"), item.get("snippet")));
            result.put("siteName", item.get("siteName"));
            result.put("publishedAt", item.get("datePublished"));
            results.add(result);
        }
        return new SearchResponse(results);
    }

    private SearchResponse searchTavily(String query, String apiKey) {
        int maxResults = Math.max(1, Math.min(properties.getMaxResults(), 20));
        String baseUrl = HttpToolSupport.hasText(properties.getBaseUrl())
                ? properties.getBaseUrl()
                : TAVILY_DEFAULT_BASE_URL;
        String url = HttpToolSupport.url(baseUrl, "/search");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", query);
        body.put("max_results", maxResults);
        body.put("search_depth", "basic");
        body.put("include_answer", false);
        body.put("include_raw_content", false);

        HttpRequest request = HttpRequest.builder()
                .url(url)
                .method("POST")
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .body(HttpToolSupport.toJson(body))
                .build();
        HttpResponse response = HttpToolSupport.execute(transport, request, "Tavily 网页搜索");
        Map<String, Object> root = HttpToolSupport.parseMap(response.getBody(), "Tavily 网页搜索");
        List<Map<String, Object>> items = HttpToolSupport.asMapList(root.get("results"));

        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> item : items) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("title", item.get("title"));
            result.put("url", item.get("url"));
            result.put("snippet", item.get("content"));
            result.put("score", item.get("score"));
            result.put("publishedAt", item.get("published_date"));
            results.add(result);
        }
        return new SearchResponse(results);
    }

    private Duration timeout() {
        Duration timeout = properties.getTimeout();
        return timeout != null && !timeout.isZero() && !timeout.isNegative()
                ? timeout
                : Duration.ofSeconds(20);
    }

    private static String firstText(Object first, Object second) {
        String value = HttpToolSupport.text(first);
        if (HttpToolSupport.hasText(value)) {
            return value;
        }
        return HttpToolSupport.text(second);
    }

    private record SearchResponse(List<Map<String, Object>> results) {
    }
}
