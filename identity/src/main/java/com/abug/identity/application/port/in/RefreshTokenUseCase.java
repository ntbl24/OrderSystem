package com.abug.identity.application.port.in;

import com.nimbusds.jose.JOSEException;

import java.text.ParseException;

public interface RefreshTokenUseCase {
    String refresh(String token) throws ParseException, JOSEException;
}
