package edu.hm.dako.ecommerce;

import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

@Path("/authentication-service")
public class Service {

    @GET
    public String getData() throws InterruptedException {
        return "getData";
    }

    @POST
    public String postData() throws InterruptedException {
        return "postData";
    }

    @DELETE
    public String deleteData() throws InterruptedException {
        return "deleteData";
    }

}
