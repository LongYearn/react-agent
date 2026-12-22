package io.github.loongmain.agent.support;

import io.agentscope.core.model.transport.HttpRequest;
import io.agentscope.core.model.transport.HttpResponse;
import io.agentscope.core.model.transport.HttpTransport;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 测试用 AgentScope HttpTransport。
 */
public final class FakeHttpTransport implements HttpTransport {

    private final Function<HttpRequest, HttpResponse> responder;
    private final List<HttpRequest> requests = new ArrayList<>();

    public FakeHttpTransport(Function<HttpRequest, HttpResponse> responder) {
        this.responder = responder;
    }

    public List<HttpRequest> requests() {
        return requests;
    }

    public HttpRequest lastRequest() {
        return requests.isEmpty() ? null : requests.get(requests.size() - 1);
    }

    public static HttpResponse jsonResponse(int statusCode, String body) {
        return HttpResponse.builder().statusCode(statusCode).body(body).build();
    }

    @Override
    public HttpResponse execute(HttpRequest request) {
        requests.add(request);
        return responder.apply(request);
    }

    @Override
    public Flux<String> stream(HttpRequest request) {
        requests.add(request);
        return Flux.empty();
    }

    @Override
    public void close() {
    }
}
