package com.abug.identity.infrastructure.web.dto;

import com.abug.identity.application.port.in.command.UpdateUserCommand;

import java.util.List;

public record UserUpdateRequest(
        String password,
        List<String>roles
) {
    public UpdateUserCommand toCommand(){
        return new UpdateUserCommand(password, roles);
    }
}
