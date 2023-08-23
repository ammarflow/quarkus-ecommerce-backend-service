package edu.hm.dako.ecommerce;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@Path("/tracetestservice2")
public class Service2 {

    @RestClient
    private TraceTestService3 traceTestService3;

    @Inject
    private OtelService otelService;

    @GET
    public String getData(@HeaderParam("traceparent") String traceparent) throws InterruptedException {
        return "Created Span within Transaction: " + callBusinessFunctionAndPublishTrace("GET", traceparent);
    }

    @POST
    public String postData(@HeaderParam("traceparent") String traceparent) throws InterruptedException {
        return "Created Span within Transaction: " + callBusinessFunctionAndPublishTrace("POST", traceparent);
    }

    @DELETE
    public String deleteData(@HeaderParam("traceparent") String traceparent) throws InterruptedException {
        return "Created Span within Transaction: " + callBusinessFunctionAndPublishTrace("DELETE", traceparent);
    }

    private String callBusinessFunctionAndPublishTrace(String httpMethod, String traceparent) throws InterruptedException {

        Attributes attributes = Attributes.of(AttributeKey.stringKey("httpmethod"), httpMethod);

        Context extractedContext = otelService.getParentContext(null, traceparent);

        Tracer tracer =
                GlobalOpenTelemetry.get().getTracer("spe-example", "1.0.0");

        try (Scope scope = extractedContext.makeCurrent()) {

            // TODO Leiten Sie die TraceID weiter an Service 3 um den Trace zu komplettieren
            Span span = tracer.spanBuilder(httpMethod).startSpan();
            String version = "00";
            String traceId = span.getSpanContext().getTraceId();
            String spanId = span.getSpanContext().getSpanId();
            String spanFlag = "01"; //sampled
            String newtraceparent = version + "-" + traceId + "-" + spanId + "-" + spanFlag;
            //String newtraceparent = null;
            
            switch (httpMethod) {
                case "GET" -> traceTestService3.getData(newtraceparent);
                case "POST" -> traceTestService3.getData(newtraceparent);
                case "DELETE" -> traceTestService3.getData(newtraceparent);
                default -> throw new IllegalStateException("Unexpected value: " + httpMethod);
            }
            span.end();
        }

        return traceparent;
    }
}
