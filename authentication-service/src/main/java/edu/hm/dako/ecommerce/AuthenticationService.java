package edu.hm.dako.ecommerce;

import edu.hm.dako.AuthenticationServiceApi;
import edu.hm.dako.model.LoginPostData;
import edu.hm.dako.model.LoginResultData;
import edu.hm.dako.model.UserData;
import io.smallrye.jwt.build.Jwt;
import jakarta.ws.rs.core.SecurityContext;
import org.eclipse.microprofile.jwt.Claims;

import java.util.Arrays;
import java.util.HashSet;

public class AuthenticationService implements AuthenticationServiceApi {


    @Override
    public LoginResultData login(LoginPostData loginPostData, SecurityContext securityContext) {

        if (checkIfLoginDataIsValid(loginPostData)) {

            LoginResultData loginResultData = new LoginResultData();
            String token =
                    Jwt.issuer("http://localhost:8081/")
                            .upn("jdoe@quarkus.io")
                            .groups(new HashSet<>(Arrays.asList("User", loginPostData.getEmail())))
                            .claim(Claims.birthdate.name(), "2001-07-13")
                            .sign();

            loginResultData.setAccessToken(token);
            UserData userData = new UserData();
            userData.setEmail(loginPostData.getEmail());
            userData.setId("1");
            loginResultData.setUser(userData);
            return loginResultData;
        } else {
            throw new RuntimeException("Unauthenticated");
        }


    }

    private boolean checkIfLoginDataIsValid(LoginPostData loginPostData) {
        return true; //TODO implement validation
    }

}
