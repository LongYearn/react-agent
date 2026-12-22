package io.github.loongmain.agent.tool;

import io.agentscope.core.model.transport.HttpRequest;
import io.agentscope.core.util.JsonUtils;
import io.github.loongmain.agent.config.ReactAgentProperties;
import io.github.loongmain.agent.support.FakeHttpTransport;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("unchecked")
class WeatherToolTest {

    private static final String GEOCODING_BODY = """
            {
              "results": [
                {
                  "name": "北京市",
                  "latitude": 39.9042,
                  "longitude": 116.4074,
                  "timezone": "Asia/Shanghai",
                  "country": "中国",
                  "admin1": "北京市"
                }
              ]
            }
            """;

    private static final String FORECAST_BODY = """
            {
              "latitude": 39.9042,
              "longitude": 116.4074,
              "timezone": "Asia/Shanghai",
              "current": {
                "time": "2026-12-18T10:00",
                "temperature_2m": 20.0,
                "relative_humidity_2m": 50,
                "apparent_temperature": 19.5,
                "weather_code": 2,
                "wind_speed_10m": 8.0
              },
              "daily": {
                "time": ["2026-12-18", "2026-12-19"],
                "weather_code": [2, 61],
                "temperature_2m_max": [21.0, 18.0],
                "temperature_2m_min": [10.0, 8.0],
                "precipitation_probability_max": [10, 70]
              }
            }
            """;

    @Test
    void queriesGeocodingAndForecast() {
        ReactAgentProperties.Weather properties =
                new ReactAgentProperties.Weather();
        FakeHttpTransport transport = new FakeHttpTransport(request -> {
            if (request.getUrl().startsWith(
                    "https://geocoding-api.open-meteo.com/v1/search")) {
                return FakeHttpTransport.jsonResponse(200, GEOCODING_BODY);
            }
            if (request.getUrl().startsWith(
                    "https://api.open-meteo.com/v1/forecast")) {
                return FakeHttpTransport.jsonResponse(200, FORECAST_BODY);
            }
            throw new AssertionError("unexpected URL: " + request.getUrl());
        });
        WeatherTool tool = new WeatherTool(properties, transport);

        String output = tool.weatherForecast("北京市", 2).block();

        assertEquals(2, transport.requests().size());
        HttpRequest geocodingRequest = transport.requests().get(0);
        assertTrue(geocodingRequest.getUrl().contains("name=%E5%8C%97%E4%BA%AC%E5%B8%82"));
        assertEquals("GET", geocodingRequest.getMethod());

        HttpRequest forecastRequest = transport.lastRequest();
        assertTrue(forecastRequest.getUrl().contains("latitude=39.9042"));
        assertTrue(forecastRequest.getUrl().contains("longitude=116.4074"));
        assertTrue(forecastRequest.getUrl().contains("forecast_days=2"));

        Map<String, Object> parsed =
                JsonUtils.getJsonCodec().fromJson(output, Map.class);
        assertEquals("北京市", parsed.get("city"));
        assertEquals("Open-Meteo", parsed.get("source"));

        Map<String, Object> current =
                (Map<String, Object>) parsed.get("current");
        assertEquals("多云", current.get("weather"));
        assertEquals(20.0, ((Number) current.get("temperature")).doubleValue());

        List<Map<String, Object>> daily =
                (List<Map<String, Object>>) parsed.get("daily");
        assertEquals(2, daily.size());
        assertEquals("小雨", daily.get(1).get("weather"));
        assertEquals(70, ((Number) daily.get(1).get("precipitationProbability")).intValue());
    }

    @Test
    void retriesCityNameWithoutAdministrativeSuffixWhenGeocodingHasNoResults() {
        ReactAgentProperties.Weather properties =
                new ReactAgentProperties.Weather();
        FakeHttpTransport transport = new FakeHttpTransport(request -> {
            String url = request.getUrl();
            if (url.startsWith("https://geocoding-api.open-meteo.com/v1/search")) {
                if (url.contains("name=%E5%8C%97%E4%BA%AC%E5%B8%82")) {
                    return FakeHttpTransport.jsonResponse(200, "{\"generationtime_ms\":0.1}");
                }
                if (url.contains("name=%E5%8C%97%E4%BA%AC")) {
                    return FakeHttpTransport.jsonResponse(200, GEOCODING_BODY);
                }
            }
            if (url.startsWith("https://api.open-meteo.com/v1/forecast")) {
                return FakeHttpTransport.jsonResponse(200, FORECAST_BODY);
            }
            throw new AssertionError("unexpected URL: " + url);
        });
        WeatherTool tool = new WeatherTool(properties, transport);

        String output = tool.weatherForecast("北京市", null).block();

        assertEquals(3, transport.requests().size());
        Map<String, Object> parsed =
                JsonUtils.getJsonCodec().fromJson(output, Map.class);
        assertEquals("北京市", parsed.get("city"));
        assertEquals("多云", ((Map<String, Object>) parsed.get("current")).get("weather"));
    }
}
