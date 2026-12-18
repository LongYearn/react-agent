package io.github.loongmain.agent.tool;

import io.agentscope.core.model.transport.HttpRequest;
import io.agentscope.core.model.transport.HttpResponse;
import io.agentscope.core.model.transport.HttpTransport;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工具内部复用的 HTTP / JSON 小工具，避免各工具重复处理空值和错误。
 */
final class HttpToolSupport {

    private HttpToolSupport() {
    }

    static HttpResponse execute(HttpTransport transport, HttpRequest request, String operation) {
        try {
            HttpResponse response = transport.execute(request);
            if (response == null) {
                throw new ReactAgentToolException(operation + " 返回了空响应");
            }
            if (!response.isSuccessful()) {
                throw new ReactAgentToolException(
                        operation + " 请求失败，HTTP " + response.getStatusCode()
                                + "，响应: " + abbreviate(response.getBody()));
            }
            return response;
        } catch (ReactAgentToolException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new ReactAgentToolException(
                    operation + " 请求异常: " + ex.getMessage(), ex);
        }
    }

    static Map<String, Object> parseMap(String body, String operation) {
        if (body == null || body.isBlank()) {
            throw new ReactAgentToolException(operation + " 返回了空响应体");
        }
        try {
            Object parsed = io.agentscope.core.util.JsonUtils.getJsonCodec()
                    .fromJson(body, Map.class);
            Map<String, Object> map = asMap(parsed);
            return map;
        } catch (RuntimeException ex) {
            throw new ReactAgentToolException(
                    operation + " 返回了无法解析的 JSON: " + abbreviate(body), ex);
        }
    }

    static String toJson(Object value) {
        return io.agentscope.core.util.JsonUtils.getJsonCodec().toPrettyJson(value);
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return Collections.emptyMap();
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> asMapList(Object value) {
        if (!(value instanceof List<?> list)) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                result.add((Map<String, Object>) map);
            }
        }
        return result;
    }

    static List<?> asList(Object value) {
        if (value instanceof List<?> list) {
            return list;
        }
        return Collections.emptyList();
    }

    static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    static Double number(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    static String trimTrailingSlash(String value) {
        String result = value.trim();
        while (result.endsWith("/") && result.length() > 1) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    static String url(String baseUrl, String path) {
        String base = trimTrailingSlash(baseUrl);
        if (base.endsWith(path)) {
            return base;
        }
        int nextSlash = path.indexOf('/', 1);
        String firstSegment = nextSlash > 0 ? path.substring(0, nextSlash) : path;
        if (!firstSegment.isEmpty() && base.endsWith(firstSegment)) {
            return base + path.substring(firstSegment.length());
        }
        return base + path;
    }

    static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    static String abbreviate(String body) {
        if (body == null) {
            return "";
        }
        String normalized = body.replaceAll("\\s+", " ").trim();
        return normalized.length() <= 300 ? normalized : normalized.substring(0, 300) + "...";
    }

    static Map<String, Object> newResult() {
        return new LinkedHashMap<>();
    }
}
