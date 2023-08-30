package edu.hm.dako.ecommerce;

import jakarta.ws.rs.*;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@Path("/tracetestservice2")
@RegisterRestClient(configKey = "apm-trace-service-2")
public interface TraceTestService2 {
    @GET
    String getData(@HeaderParam("traceparent") String traceparent);

    @POST
    String postData(@HeaderParam("traceparent") String traceparent);

    @DELETE
    String deleteData(@HeaderParam("traceparent") String traceparent);
}
