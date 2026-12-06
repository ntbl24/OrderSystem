package com.abug.order.infrastructure.web.dto;

import com.abug.order.application.port.in.InternalOrderUseCase.RecordTransactionCommand;
import com.abug.order.domain.TransactionType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RecordTransactionRequest(
        @NotNull(message = "Payment ID is required")
        UUID paymentId,
        @NotNull(message = "Transaction type is required")
        TransactionType transactionType,
        @Min(value = 1, message = "Amount must be positive")
        long amount,
        @NotBlank(message = "Currency code is required")
        @Size(min = 3, max = 3, message = "Currency code must be 3 characters")
        String currencyCode,
        @NotBlank(message = "Reference ID is required")
        String referenceId
) {
    public RecordTransactionCommand toCommand() {
        return new RecordTransactionCommand(paymentId, transactionType, amount, currencyCode, referenceId);
    }
}

