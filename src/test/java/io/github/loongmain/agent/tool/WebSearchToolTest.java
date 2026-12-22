package io.github.loongmain.agent.tool;

import io.agentscope.core.model.transport.HttpRequest;
import io.agentscope.core.util.JsonUtils;
import io.github.loongmain.agent.config.ReactAgentProperties;
import io.github.loongmain.agent.support.FakeHttpTransport;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("unchecked")
class WebSearchToolTest {

    private static final String BOCHA_BODY = """
            {
              "code": 200,
              "log_id": "test-log-id",
              "msg": null,
              "data": {
                "_type": "SearchResponse",
                "webPages": {
                  "value": [
                    {
                      "name": "上海社区养老服务指南",
                      "url": "https://example.com/shanghai-elderly-care",
                      "snippet": "社区养老服务包含助餐、助浴和日间照料。",
                      "summary": "上海社区养老服务包含助餐、助浴、日间照料和上门护理。",
                      "siteName": "示例网站",
                      "datePublished": "2026-01-01T08:00:00+08:00"
                    }
                  ]
                }
              }
            }
            """;

    private static final String TAVILY_BODY = """
            {
              "query": "elderly care policy",
              "results": [
                {
                  "title": "Elderly care policy update",
                  "url": "https://example.com/policy",
                  "content": "A short summary of the policy update.",
                  "score": 0.93,
                  "published_date": "2026-01-02"
                }
              ],
              "response_time": 0.12
            }
            """;

    @Test
    void searchesWithBochaAndFormatsResults() {
        ReactAgentProperties.WebSearch properties =
                new ReactAgentProperties.WebSearch();
        properties.setProvider("bocha");
        properties.setApiKey("bocha-key");
        properties.setMaxResults(5);
        properties.setSummary(true);

        FakeHttpTransport transport = new FakeHttpTransport(
                request -> FakeHttpTransport.jsonResponse(200, BOCHA_BODY));
        WebSearchTool tool = new WebSearchTool(properties, transport);

        String output = tool.webSearch("上海 养老院").block();

        HttpRequest request = transport.lastRequest();
        assertEquals("https://api.bocha.cn/v1/web-search", request.getUrl());
        assertEquals("POST", request.getMethod());
        assertEquals("Bearer bocha-key", request.getHeaders().get("Authorization"));
        Map<String, Object> body =
                JsonUtils.getJsonCodec().fromJson(request.getBody(), Map.class);
        assertEquals("上海 养老院", body.get("query"));
        assertEquals(5, ((Number) body.get("count")).intValue());
        assertEquals(Boolean.TRUE, body.get("summary"));

        Map<String, Object> parsed =
                JsonUtils.getJsonCodec().fromJson(output, Map.class);
        assertEquals("bocha", parsed.get("provider"));
        List<Map<String, Object>> results =
                (List<Map<String, Object>>) parsed.get("results");
        assertEquals(1, results.size());
        assertEquals("上海社区养老服务指南", results.get(0).get("title"));
        assertEquals("https://example.com/shanghai-elderly-care", results.get(0).get("url"));
        assertTrue(String.valueOf(results.get(0).get("snippet")).contains("助餐"));
    }

    @Test
    void searchesWithTavilyAndFormatsResults() {
        ReactAgentProperties.WebSearch properties =
                new ReactAgentProperties.WebSearch();
        properties.setProvider("tavily");
        properties.setApiKey("tavily-key");

        FakeHttpTransport transport = new FakeHttpTransport(
                request -> FakeHttpTransport.jsonResponse(200, TAVILY_BODY));
        WebSearchTool tool = new WebSearchTool(properties, transport);

        String output = tool.webSearch("elderly care policy").block();

        HttpRequest request = transport.lastRequest();
        assertEquals("https://api.tavily.com/search", request.getUrl());
        assertEquals("Bearer tavily-key", request.getHeaders().get("Authorization"));

        Map<String, Object> parsed =
                JsonUtils.getJsonCodec().fromJson(output, Map.class);
        List<Map<String, Object>> results =
                (List<Map<String, Object>>) parsed.get("results");
        assertEquals("Elderly care policy update", results.get(0).get("title"));
        assertEquals(0.93, ((Number) results.get(0).get("score")).doubleValue());
    }

    @Test
    void rejectsMissingSearchApiKey() {
        ReactAgentProperties.WebSearch properties =
                new ReactAgentProperties.WebSearch();
        WebSearchTool tool = new WebSearchTool(
                properties, new FakeHttpTransport(request -> {
                    throw new AssertionError("should not call HTTP without an API key");
                }));

        ReactAgentToolException ex = assertThrows(
                ReactAgentToolException.class, () -> tool.webSearch("养老").block());
        assertTrue(ex.getMessage().contains("api-key"));
    }
}
