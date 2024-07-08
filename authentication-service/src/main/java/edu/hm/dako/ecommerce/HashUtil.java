package edu.hm.dako.ecommerce;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * This class can be used to calculate hash values for passwords.
 */
public class HashUtil {

    /**
     * This method returns a SHA-512 hash for the provided password.
     *
     * @param password - the actual password
     * @return - the SHA-512 hash for the password
     */
    public static final String getPasswordHash(final String password) {
        MessageDigest md;
        try {
            md = MessageDigest.getInstance("SHA-512");
        } catch (NoSuchAlgorithmException e) {
            throw new WebApplicationException(e.getMessage(), e, Response.status(400).build());
        }
        byte[] hashedPassword = md.digest(password.getBytes(StandardCharsets.UTF_8));
        return new String(hashedPassword, StandardCharsets.UTF_8);
    }
}
