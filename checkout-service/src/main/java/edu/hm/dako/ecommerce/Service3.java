package edu.hm.dako.ecommerce;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;

@Path("/tracetestservice3")
public class Service3 {

    @Inject
    private DBService dbService;

    @GET
    public String getData(@HeaderParam("customer_id") String customer_id, @HeaderParam("tenant_id") String tenant_id) throws InterruptedException {
        dbService.createEntity("GET");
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

    @WithSpan
    String callBusinessFunctionAndPublishTrace(String httpMethod) throws InterruptedException {
        Span.current().setAttribute("httpMethod", httpMethod);
        veryComplexBusinessFunction();
        return Span.current().getSpanContext().getTraceId();
    }

    private void veryComplexBusinessFunction() throws InterruptedException {
        Thread.sleep((long) (Math.random() * 100));
    }
}
