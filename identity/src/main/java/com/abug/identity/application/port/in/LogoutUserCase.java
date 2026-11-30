package com.abug.identity.application.port.in;

import com.nimbusds.jose.JOSEException;

import java.text.ParseException;

public interface LogoutUserCase {
    void logout(String token) throws ParseException, JOSEException;
}
