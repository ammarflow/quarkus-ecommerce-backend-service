package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * This class is used to send data about the user back to the frontend.
 * Please do not modify this class.
 */
public class UserData {

    @JsonProperty("id")
    private String id;

    @JsonProperty("email")
    private String email;

    @JsonProperty("access_token")
    private String accessToken;

    @JsonProperty("access_level")
    private Integer accessLevel;

    public String getId() {
        return id;
    }

    public void setId(final String id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(final String email) {
        this.email = email;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public void setAccessToken(final String accessToken) {
        this.accessToken = accessToken;
    }

    public Integer getAccessLevel() {
        return accessLevel;
    }

    public void setAccessLevel(final Integer accessLevel) {
        this.accessLevel = accessLevel;
    }
}
