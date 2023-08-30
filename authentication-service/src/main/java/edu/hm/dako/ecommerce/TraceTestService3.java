package edu.hm.dako.ecommerce;

import jakarta.ws.rs.*;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;;

@Path("/tracetestservice3")
@RegisterRestClient(configKey = "apm-trace-service-3")
public interface TraceTestService3 {
    @GET
    String getData(@HeaderParam("traceparent") String traceparent);

    @POST
    String postData(@HeaderParam("traceparent") String traceparent);

    @DELETE
    String deleteData(@HeaderParam("traceparent") String traceparent);
}
