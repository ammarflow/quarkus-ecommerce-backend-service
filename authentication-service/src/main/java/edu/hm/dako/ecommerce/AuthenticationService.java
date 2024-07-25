package edu.hm.dako.ecommerce;

import edu.hm.dako.AuthenticationServiceApi;
import edu.hm.dako.model.LoginPostData;
import edu.hm.dako.model.LoginResultData;
import edu.hm.dako.model.UserData;
import io.quarkus.security.UnauthorizedException;
import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.util.logging.Logger;

/**
 * This class implements the REST endpoints described in the
 * src/main/resources/authentication-openapi.yaml Open API specification.
 */
@ApplicationScoped
@Transactional
public class AuthenticationService implements AuthenticationServiceApi {

    private static final Logger LOGGER = Logger
            .getLogger(AuthenticationService.class.getName());

    @Override
    public LoginResultData login(final LoginPostData loginPostData,
                                 final String authorizationHeaderValue /* not used */) {

        if (checkIfLoginDataIsValid(loginPostData)) {
            LoginResultData loginResultData = new LoginResultData();
            String token =
                    Jwt.issuer("http://localhost:8081/")
                            .upn(loginPostData.getEmail())
                            .sign();

            loginResultData.setAccessToken(token);
            UserData userData = new UserData();
            userData.setEmail(loginPostData.getEmail());
            userData.setId("1");
            if (loginPostData.getEmail().startsWith("admin")) {
                userData.setAccessLevel(0);
            } else {
                userData.setAccessLevel(1);
            }
            loginResultData.setUser(userData);
            return loginResultData;
        } else {
            throw new UnauthorizedException("Unauthenticated");
        }
    }

    private boolean checkIfLoginDataIsValid(final LoginPostData loginPostData) {
        LOGGER.info("Need to check if login data is valid " + loginPostData);
        return true; //TODO implement validation
    }

}
