package com.abug.identity.application.port.in.command;



public record CreateUserCommand(
        String username,
        String password,
        String email
        ) {
}
