package com.abug.identity.application.port.in;

import com.abug.identity.application.dto.IntrospectResult;
import com.abug.identity.application.port.in.command.IntrospectCommand;

import java.text.ParseException;

public interface IntrospectUseCase {
    IntrospectResult introspect(IntrospectCommand command) throws ParseException;
}
