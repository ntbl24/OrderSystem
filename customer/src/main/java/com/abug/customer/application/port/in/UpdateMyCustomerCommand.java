package com.abug.customer.application.port.in;

import java.time.LocalDate;

public record UpdateMyCustomerCommand(String firstName, String lastName, LocalDate dob, String city) {
}
