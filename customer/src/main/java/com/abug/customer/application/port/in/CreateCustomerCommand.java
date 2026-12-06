package com.abug.customer.application.port.in;

import java.util.UUID;

public record CreateCustomerCommand(UUID userId, String username, String email) {
}
