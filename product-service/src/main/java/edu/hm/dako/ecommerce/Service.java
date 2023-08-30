package edu.hm.dako.ecommerce;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.context.Scope;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@Path("/tracetestservice")
public class Service {

    @Inject
    private OtelService otelService;

    @RestClient
    private TraceTestService2 traceTestService2;

    @GET
    public String getData(@HeaderParam("customer_id") String customer_id, @HeaderParam("tenant_id") String tenant_id) throws InterruptedException {
        return "Created Span within Transaction: " + callBusinessFunctionAndPublishTrace("GET");
    }

    @POST
    public String postData(@HeaderParam("customer_id") String customer_id, @HeaderParam("tenant_id") String tenant_id) throws InterruptedException {
        return "Created Span within Transaction: " + callBusinessFunctionAndPublishTrace("POST");
    }

    @DELETE
    public String deleteData(@HeaderParam("customer_id") String customer_id, @HeaderParam("tenant_id") String tenant_id) throws InterruptedException {
        return "Created Span within Transaction: " + callBusinessFunctionAndPublishTrace("DELETE");
    }

    private String callBusinessFunctionAndPublishTrace(String httpMethod) throws InterruptedException {

        Attributes attributes = Attributes.of(AttributeKey.stringKey("httpmethod"), httpMethod);

        Span complexBusinessFunction = otelService.getAndStartSpan("apm-trace-service-1-" + httpMethod);
        try (Scope s = complexBusinessFunction.makeCurrent()) {
            System.out.println("Current TraceId" + complexBusinessFunction.getSpanContext().getTraceId());
            // https://github.com/w3c/trace-context/blob/main/spec/20-http_request_header_format.md
            String version = "00";
            String traceId = complexBusinessFunction.getSpanContext().getTraceId();
            String spanId = complexBusinessFunction.getSpanContext().getSpanId();
            String spanFlag = "01"; //sampled
            String traceparent = version + "-" + traceId + "-" + spanId + "-" + spanFlag;
            String dataFromService2 = traceTestService2.getData(traceparent);
            veryComplexBusinessFunction();
        } finally {
            complexBusinessFunction.end();
        }
        return complexBusinessFunction.getSpanContext().getTraceId();
    }

    private void veryComplexBusinessFunction() throws InterruptedException {
        Thread.sleep((long) (Math.random() * 100));
    }
}
