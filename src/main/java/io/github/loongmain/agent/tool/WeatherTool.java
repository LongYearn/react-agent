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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 天气预报工具，使用免密钥的 Open-Meteo 服务。
 */
public class WeatherTool {

    private static final String DEFAULT_GEOCODING_BASE_URL =
            "https://geocoding-api.open-meteo.com";
    private static final String DEFAULT_FORECAST_BASE_URL = "https://api.open-meteo.com";

    private static final Map<Integer, String> WEATHER_CODES = Map.ofEntries(
            Map.entry(0, "晴"),
            Map.entry(1, "大部晴朗"),
            Map.entry(2, "多云"),
            Map.entry(3, "阴"),
            Map.entry(45, "雾"),
            Map.entry(48, "雾凇"),
            Map.entry(51, "小毛毛雨"),
            Map.entry(53, "毛毛雨"),
            Map.entry(55, "大毛毛雨"),
            Map.entry(56, "冻毛毛雨"),
            Map.entry(57, "强冻毛毛雨"),
            Map.entry(61, "小雨"),
            Map.entry(63, "中雨"),
            Map.entry(65, "大雨"),
            Map.entry(66, "冻雨"),
            Map.entry(67, "强冻雨"),
            Map.entry(71, "小雪"),
            Map.entry(73, "中雪"),
            Map.entry(75, "大雪"),
            Map.entry(77, "雪粒"),
            Map.entry(80, "阵雨"),
            Map.entry(81, "强阵雨"),
            Map.entry(82, "暴雨"),
            Map.entry(85, "阵雪"),
            Map.entry(86, "强阵雪"),
            Map.entry(95, "雷暴"),
            Map.entry(96, "雷暴伴小冰雹"),
            Map.entry(99, "雷暴伴大冰雹"));

    private final ReactAgentProperties.Weather properties;
    private final HttpTransport transport;

    public WeatherTool(ReactAgentProperties.Weather properties,
                       HttpTransport transport) {
        this.properties = properties;
        this.transport = transport;
    }

    @Tool(name = "weather_forecast",
            description = """
                    Query current weather and a daily forecast for a city.
                    Use for elderly-care safety and travel suggestions. The city can be a
                    Chinese or English city name; days must be between 1 and 7.
                    """)
    public Mono<String> weatherForecast(
            @ToolParam(name = "city",
                    description = "City name, for example 北京、上海、杭州市、Tokyo")
            String city,
            @ToolParam(name = "days",
                    description = "Forecast days, between 1 and 7; defaults to 3",
                    required = false)
            Integer days) {
        return Mono.fromCallable(() -> doForecast(city, days))
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(timeout());
    }

    private String doForecast(String city, Integer days) {
        if (!HttpToolSupport.hasText(city)) {
            throw new ReactAgentToolException("天气查询 city 不能为空");
        }
        int forecastDays = days != null ? days : properties.getDefaultDays();
        forecastDays = Math.max(1, Math.min(forecastDays, 7));

        Location location = geocode(city.trim());
        Map<String, Object> forecast = forecast(location, forecastDays);

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("city", location.name());
        output.put("admin1", location.admin1());
        output.put("country", location.country());
        output.put("latitude", location.latitude());
        output.put("longitude", location.longitude());
        output.put("timezone", location.timezone());
        output.put("current", forecast.get("current"));
        output.put("daily", forecast.get("daily"));
        output.put("source", "Open-Meteo");
        return HttpToolSupport.toJson(output);
    }

    private Location geocode(String city) {
        Location location = geocodeOnce(city);
        if (location != null) {
            return location;
        }
        String normalized = removeAdministrativeSuffix(city);
        if (!normalized.equals(city)) {
            location = geocodeOnce(normalized);
            if (location != null) {
                return location;
            }
        }
        throw new ReactAgentToolException("未找到城市: " + city);
    }

    private Location geocodeOnce(String city) {
        String baseUrl = HttpToolSupport.hasText(properties.getGeocodingBaseUrl())
                ? properties.getGeocodingBaseUrl()
                : DEFAULT_GEOCODING_BASE_URL;
        String url = HttpToolSupport.url(baseUrl, "/v1/search")
                + "?name=" + HttpToolSupport.encode(city)
                + "&count=1&language=zh&format=json";
        HttpRequest request = HttpRequest.builder()
                .url(url)
                .method("GET")
                .header("Accept", "application/json")
                .build();
        HttpResponse response = HttpToolSupport.execute(transport, request, "Open-Meteo 地理编码");
        Map<String, Object> root =
                HttpToolSupport.parseMap(response.getBody(), "Open-Meteo 地理编码");
        List<Map<String, Object>> results =
                HttpToolSupport.asMapList(root.get("results"));
        if (results.isEmpty()) {
            return null;
        }

        Map<String, Object> item = results.get(0);
        Double latitude = HttpToolSupport.number(item.get("latitude"));
        Double longitude = HttpToolSupport.number(item.get("longitude"));
        if (latitude == null || longitude == null) {
            throw new ReactAgentToolException("城市坐标解析失败: " + city);
        }
        return new Location(
                HttpToolSupport.text(item.get("name")),
                HttpToolSupport.text(item.get("admin1")),
                HttpToolSupport.text(item.get("country")),
                HttpToolSupport.text(item.get("timezone")),
                latitude,
                longitude);
    }

    private static String removeAdministrativeSuffix(String city) {
        String[] suffixes = {
                "特别行政区", "自治区", "自治州", "自治县", "市", "县"
        };
        for (String suffix : suffixes) {
            if (city.length() > suffix.length() && city.endsWith(suffix)) {
                return city.substring(0, city.length() - suffix.length()).trim();
            }
        }
        return city;
    }

    private Map<String, Object> forecast(Location location, int days) {
        String baseUrl = HttpToolSupport.hasText(properties.getForecastBaseUrl())
                ? properties.getForecastBaseUrl()
                : DEFAULT_FORECAST_BASE_URL;
        String url = HttpToolSupport.url(baseUrl, "/v1/forecast")
                + "?latitude=" + location.latitude()
                + "&longitude=" + location.longitude()
                + "&current=" + HttpToolSupport.encode(
                        "temperature_2m,relative_humidity_2m,apparent_temperature,"
                                + "weather_code,wind_speed_10m")
                + "&daily=" + HttpToolSupport.encode(
                        "weather_code,temperature_2m_max,temperature_2m_min,"
                                + "precipitation_probability_max")
                + "&timezone=auto&forecast_days=" + days;
        HttpRequest request = HttpRequest.builder()
                .url(url)
                .method("GET")
                .header("Accept", "application/json")
                .build();
        HttpResponse response = HttpToolSupport.execute(transport, request, "Open-Meteo 天气预报");
        Map<String, Object> root =
                HttpToolSupport.parseMap(response.getBody(), "Open-Meteo 天气预报");

        Map<String, Object> current = HttpToolSupport.asMap(root.get("current"));
        Map<String, Object> dailyRaw = HttpToolSupport.asMap(root.get("daily"));

        Map<String, Object> currentResult = new LinkedHashMap<>();
        currentResult.put("time", current.get("time"));
        currentResult.put("temperature", current.get("temperature_2m"));
        currentResult.put("apparentTemperature", current.get("apparent_temperature"));
        currentResult.put("humidity", current.get("relative_humidity_2m"));
        currentResult.put("windSpeed", current.get("wind_speed_10m"));
        currentResult.put("weather", weatherText(current.get("weather_code")));

        List<?> times = HttpToolSupport.asList(dailyRaw.get("time"));
        List<?> weatherCodes = HttpToolSupport.asList(dailyRaw.get("weather_code"));
        List<?> maxTemperatures = HttpToolSupport.asList(dailyRaw.get("temperature_2m_max"));
        List<?> minTemperatures = HttpToolSupport.asList(dailyRaw.get("temperature_2m_min"));
        List<?> precipitation = HttpToolSupport.asList(
                dailyRaw.get("precipitation_probability_max"));

        List<Map<String, Object>> daily = new ArrayList<>();
        for (int i = 0; i < times.size(); i++) {
            Map<String, Object> day = new LinkedHashMap<>();
            day.put("date", times.get(i));
            day.put("weather", weatherText(valueAt(weatherCodes, i)));
            day.put("maxTemperature", valueAt(maxTemperatures, i));
            day.put("minTemperature", valueAt(minTemperatures, i));
            day.put("precipitationProbability", valueAt(precipitation, i));
            daily.add(day);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("current", currentResult);
        result.put("daily", daily);
        return result;
    }

    private Duration timeout() {
        Duration timeout = properties.getTimeout();
        return timeout != null && !timeout.isZero() && !timeout.isNegative()
                ? timeout
                : Duration.ofSeconds(15);
    }

    private static Object valueAt(List<?> values, int index) {
        return index < values.size() ? values.get(index) : null;
    }

    private static String weatherText(Object codeValue) {
        Double code = HttpToolSupport.number(codeValue);
        if (code == null) {
            return null;
        }
        return WEATHER_CODES.getOrDefault(code.intValue(), "未知天气(" + code.intValue() + ")");
    }

    private record Location(
            String name,
            String admin1,
            String country,
            String timezone,
            double latitude,
            double longitude) {
    }
}
