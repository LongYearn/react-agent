package io.github.loongmain.agent.tool;

import io.agentscope.core.model.transport.HttpRequest;
import io.agentscope.core.util.JsonUtils;
import io.github.loongmain.agent.config.ReactAgentProperties;
import io.github.loongmain.agent.support.FakeHttpTransport;
import org.junit.jupiter.api.Test;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("unchecked")
class AmapToolTest {

    private static final String GEOCODE_BODY = """
            {
              "status": "1",
              "info": "OK",
              "infocode": "10000",
              "count": "1",
              "geocodes": [
                {
                  "formatted_address": "北京市朝阳区某某养老院",
                  "province": "北京市",
                  "city": "北京市",
                  "district": "朝阳区",
                  "township": "某某街道",
                  "adcode": "110105",
                  "level": "兴趣点",
                  "location": "116.4074,39.9042"
                }
              ]
            }
            """;

    private static final String REGEO_BODY = """
            {
              "status": "1",
              "info": "OK",
              "infocode": "10000",
              "regeocode": {
                "formatted_address": "北京市朝阳区某某街道某某社区",
                "addressComponent": {
                  "province": "北京市",
                  "city": "北京市",
                  "district": "朝阳区",
                  "township": "某某街道",
                  "adcode": "110105"
                }
              }
            }
            """;

    private static final String NEARBY_BODY = """
            {
              "status": "1",
              "info": "OK",
              "infocode": "10000",
              "count": "1",
              "pois": [
                {
                  "name": "某某街道养老照料中心",
                  "address": "某某路 1 号",
                  "distance": "320",
                  "tel": "010-12345678",
                  "type": "生活服务;养老院;养老院",
                  "location": "116.4074,39.9042"
                }
              ]
            }
            """;

    @Test
    void geocodesAddressesAndQueriesNearbyPlaces() {
        ReactAgentProperties.Amap properties = new ReactAgentProperties.Amap();
        properties.setApiKey("amap-key");
        FakeHttpTransport transport = new FakeHttpTransport(request -> {
            String url = request.getUrl();
            if (url.contains("/v3/geocode/geo")) {
                return FakeHttpTransport.jsonResponse(200, GEOCODE_BODY);
            }
            if (url.contains("/v3/geocode/regeo")) {
                return FakeHttpTransport.jsonResponse(200, REGEO_BODY);
            }
            if (url.contains("/v3/place/around")) {
                return FakeHttpTransport.jsonResponse(200, NEARBY_BODY);
            }
            throw new AssertionError("unexpected URL: " + url);
        });
        AmapTool tool = new AmapTool(properties, transport);

        String geocode = tool.amapGeocode("北京市朝阳区某某养老院", "北京").block();
        Map<String, Object> geocodeParsed =
                JsonUtils.getJsonCodec().fromJson(geocode, Map.class);
        List<Map<String, Object>> geocodeResults =
                (List<Map<String, Object>>) geocodeParsed.get("results");
        assertEquals("北京市朝阳区某某养老院",
                geocodeResults.get(0).get("formattedAddress"));
        assertEquals(116.4074,
                ((Number) geocodeResults.get(0).get("longitude")).doubleValue());
        assertEquals(39.9042,
                ((Number) geocodeResults.get(0).get("latitude")).doubleValue());

        String regeo = tool.amapReverseGeocode(116.4074, 39.9042).block();
        Map<String, Object> regeoParsed =
                JsonUtils.getJsonCodec().fromJson(regeo, Map.class);
        assertEquals("北京市朝阳区某某街道某某社区",
                regeoParsed.get("formattedAddress"));

        String nearby = tool.amapSearchNearby("养老院", 116.4074, 39.9042, 3000).block();
        Map<String, Object> nearbyParsed =
                JsonUtils.getJsonCodec().fromJson(nearby, Map.class);
        List<Map<String, Object>> nearbyResults =
                (List<Map<String, Object>>) nearbyParsed.get("results");
        assertEquals("某某街道养老照料中心", nearbyResults.get(0).get("name"));
        assertEquals("320", nearbyResults.get(0).get("distance"));

        assertEquals(3, transport.requests().size());
        HttpRequest geocodeRequest = transport.requests().get(0);
        assertEquals("GET", geocodeRequest.getMethod());
        assertTrue(geocodeRequest.getUrl().contains("key=amap-key"));
        assertTrue(geocodeRequest.getUrl().contains("address="
                + URLEncoder.encode("北京市朝阳区某某养老院", StandardCharsets.UTF_8)));
        assertTrue(geocodeRequest.getUrl().contains("city="
                + URLEncoder.encode("北京", StandardCharsets.UTF_8)));
        assertTrue(transport.lastRequest().getUrl().contains("radius=3000"));
        assertTrue(transport.lastRequest().getUrl().contains("location=116.4074,39.9042"));
    }

    @Test
    void rejectsInvalidCoordinates() {
        ReactAgentProperties.Amap properties = new ReactAgentProperties.Amap();
        properties.setApiKey("amap-key");
        AmapTool tool = new AmapTool(
                properties, new FakeHttpTransport(request -> {
                    throw new AssertionError("should not call HTTP with invalid coordinates");
                }));

        ReactAgentToolException ex = assertThrows(
                ReactAgentToolException.class,
                () -> tool.amapReverseGeocode(181.0, 39.0).block());
        assertTrue(ex.getMessage().contains("经度"));
    }
}
