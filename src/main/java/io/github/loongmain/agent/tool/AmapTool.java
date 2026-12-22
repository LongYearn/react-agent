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
 * 高德地图 Web 服务工具：地址解析、逆地理编码和附近地点查询。
 */
public class AmapTool {

    private static final String DEFAULT_BASE_URL = "https://restapi.amap.com";

    private final ReactAgentProperties.Amap properties;
    private final HttpTransport transport;

    public AmapTool(ReactAgentProperties.Amap properties,
                    HttpTransport transport) {
        this.properties = properties;
        this.transport = transport;
    }

    @Tool(name = "amap_geocode",
            description = """
                    Resolve an address into coordinates using Amap (高德地图).
                    Use before weather or nearby searches when only an address or place
                    name is known. Returns formatted addresses and longitude/latitude.
                    """)
    public Mono<String> amapGeocode(
            @ToolParam(name = "address",
                    description = "Address or place name, for example 北京市朝阳区某某养老院")
            String address,
            @ToolParam(name = "city",
                    description = "Optional city name, for example 北京",
                    required = false)
            String city) {
        return Mono.fromCallable(() -> doGeocode(address, city))
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(timeout());
    }

    @Tool(name = "amap_reverse_geocode",
            description = """
                    Resolve longitude/latitude into a human-readable address using Amap
                    (高德地图). Use when the user provides coordinates or after a map
                    lookup returns a location.
                    """)
    public Mono<String> amapReverseGeocode(
            @ToolParam(name = "longitude",
                    description = "Longitude in decimal degrees (Amap GCJ-02 coordinates)")
            Double longitude,
            @ToolParam(name = "latitude",
                    description = "Latitude in decimal degrees (Amap GCJ-02 coordinates)")
            Double latitude) {
        return Mono.fromCallable(() -> doReverseGeocode(longitude, latitude))
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(timeout());
    }

    @Tool(name = "amap_search_nearby",
            description = """
                    Search nearby places around a coordinate using Amap (高德地图).
                    Useful for finding nearby hospitals, community service centers, elderly
                    care institutions, pharmacies and similar places.
                    """)
    public Mono<String> amapSearchNearby(
            @ToolParam(name = "keywords",
                    description = "Place keywords, for example 养老院、医院、社区卫生服务中心")
            String keywords,
            @ToolParam(name = "longitude",
                    description = "Center longitude")
            Double longitude,
            @ToolParam(name = "latitude",
                    description = "Center latitude")
            Double latitude,
            @ToolParam(name = "radius",
                    description = "Search radius in meters, between 1 and 50000; defaults to 3000",
                    required = false)
            Integer radius) {
        return Mono.fromCallable(
                        () -> doSearchNearby(keywords, longitude, latitude, radius))
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(timeout());
    }

    private String doGeocode(String address, String city) {
        if (!HttpToolSupport.hasText(address)) {
            throw new ReactAgentToolException("高德地址解析 address 不能为空");
        }
        String key = apiKey();
        StringBuilder url = new StringBuilder(
                HttpToolSupport.url(baseUrl(), "/v3/geocode/geo"))
                .append("?key=").append(HttpToolSupport.encode(key))
                .append("&address=").append(HttpToolSupport.encode(address.trim()))
                .append("&output=JSON");
        if (HttpToolSupport.hasText(city)) {
            url.append("&city=").append(HttpToolSupport.encode(city.trim()));
        }

        Map<String, Object> root = get(url.toString(), "高德地理编码");
        List<Map<String, Object>> geocodes =
                HttpToolSupport.asMapList(root.get("geocodes"));
        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> geocode : geocodes) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("formattedAddress", geocode.get("formatted_address"));
            result.put("province", geocode.get("province"));
            result.put("city", geocode.get("city"));
            result.put("district", geocode.get("district"));
            result.put("township", geocode.get("township"));
            result.put("adcode", geocode.get("adcode"));
            result.put("level", geocode.get("level"));
            putLocation(result, geocode.get("location"));
            results.add(result);
        }

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("source", "Amap");
        output.put("address", address.trim());
        output.put("results", results);
        return HttpToolSupport.toJson(output);
    }

    private String doReverseGeocode(Double longitude, Double latitude) {
        validateCoordinate(longitude, latitude, "逆地理编码");
        String key = apiKey();
        String url = HttpToolSupport.url(baseUrl(), "/v3/geocode/regeo")
                + "?key=" + HttpToolSupport.encode(key)
                + "&location=" + longitude + "," + latitude
                + "&extensions=base&output=JSON";

        Map<String, Object> root = get(url, "高德逆地理编码");
        Map<String, Object> regeocode = HttpToolSupport.asMap(root.get("regeocode"));
        Map<String, Object> addressComponent =
                HttpToolSupport.asMap(regeocode.get("addressComponent"));

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("source", "Amap");
        output.put("longitude", longitude);
        output.put("latitude", latitude);
        output.put("formattedAddress", regeocode.get("formatted_address"));
        output.put("province", addressComponent.get("province"));
        output.put("city", addressComponent.get("city"));
        output.put("district", addressComponent.get("district"));
        output.put("township", addressComponent.get("township"));
        output.put("adcode", addressComponent.get("adcode"));
        return HttpToolSupport.toJson(output);
    }

    private String doSearchNearby(String keywords,
                                  Double longitude,
                                  Double latitude,
                                  Integer radius) {
        if (!HttpToolSupport.hasText(keywords)) {
            throw new ReactAgentToolException("高德附近搜索 keywords 不能为空");
        }
        validateCoordinate(longitude, latitude, "附近地点搜索");
        int radiusMeters = radius != null ? radius : 3000;
        radiusMeters = Math.max(1, Math.min(radiusMeters, 50000));

        String key = apiKey();
        String url = HttpToolSupport.url(baseUrl(), "/v3/place/around")
                + "?key=" + HttpToolSupport.encode(key)
                + "&location=" + longitude + "," + latitude
                + "&keywords=" + HttpToolSupport.encode(keywords.trim())
                + "&radius=" + radiusMeters
                + "&offset=5&extensions=base&output=JSON";

        Map<String, Object> root = get(url, "高德附近地点搜索");
        List<Map<String, Object>> pois = HttpToolSupport.asMapList(root.get("pois"));
        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> poi : pois) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("name", poi.get("name"));
            result.put("address", poi.get("address"));
            result.put("distance", poi.get("distance"));
            result.put("tel", poi.get("tel"));
            result.put("type", poi.get("type"));
            putLocation(result, poi.get("location"));
            results.add(result);
        }

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("source", "Amap");
        output.put("keywords", keywords.trim());
        output.put("longitude", longitude);
        output.put("latitude", latitude);
        output.put("radius", radiusMeters);
        output.put("results", results);
        return HttpToolSupport.toJson(output);
    }

    private Map<String, Object> get(String url, String operation) {
        HttpRequest request = HttpRequest.builder()
                .url(url)
                .method("GET")
                .header("Accept", "application/json")
                .build();
        HttpResponse response = HttpToolSupport.execute(transport, request, operation);
        Map<String, Object> root = HttpToolSupport.parseMap(response.getBody(), operation);
        String status = HttpToolSupport.text(root.get("status"));
        if (!"1".equals(status)) {
            throw new ReactAgentToolException(
                    operation + " 失败: info=" + root.get("info")
                            + ", infocode=" + root.get("infocode"));
        }
        return root;
    }

    private String apiKey() {
        if (!HttpToolSupport.hasText(properties.getApiKey())) {
            throw new ReactAgentToolException(
                    "高德地图工具未配置 api-key，请设置 loongmain.agent.tools.amap.api-key");
        }
        return properties.getApiKey().trim();
    }

    private String baseUrl() {
        return HttpToolSupport.hasText(properties.getBaseUrl())
                ? properties.getBaseUrl()
                : DEFAULT_BASE_URL;
    }

    private Duration timeout() {
        Duration timeout = properties.getTimeout();
        return timeout != null && !timeout.isZero() && !timeout.isNegative()
                ? timeout
                : Duration.ofSeconds(15);
    }

    private static void validateCoordinate(Double longitude,
                                           Double latitude,
                                           String operation) {
        if (longitude == null || latitude == null) {
            throw new ReactAgentToolException(operation + " 的经纬度不能为空");
        }
        if (longitude < -180 || longitude > 180) {
            throw new ReactAgentToolException(
                    operation + " 经度必须在 -180 到 180 之间，实际值: " + longitude);
        }
        if (latitude < -90 || latitude > 90) {
            throw new ReactAgentToolException(
                    operation + " 纬度必须在 -90 到 90 之间，实际值: " + latitude);
        }
    }

    private static void putLocation(Map<String, Object> result, Object location) {
        String value = HttpToolSupport.text(location);
        if (!HttpToolSupport.hasText(value)) {
            return;
        }
        String[] parts = value.split(",");
        if (parts.length == 2) {
            try {
                result.put("longitude", Double.parseDouble(parts[0]));
                result.put("latitude", Double.parseDouble(parts[1]));
                return;
            } catch (NumberFormatException ignored) {
                // fall back to the original location string below
            }
        }
        result.put("location", value);
    }
}
