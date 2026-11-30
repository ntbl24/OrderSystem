package com.abug.identity.application.port.in;

import com.abug.identity.application.dto.IntrospectResult;
import com.abug.identity.application.port.in.command.IntrospectCommand;
import com.nimbusds.jose.JOSEException;

import java.text.ParseException;

public interface AuthenticationUseCase {
    String authenticate(String username, String password);
}
