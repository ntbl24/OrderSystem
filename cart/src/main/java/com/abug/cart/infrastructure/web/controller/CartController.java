package com.abug.cart.infrastructure.web.controller;

import com.abug.cart.application.port.in.CartUseCase;
import com.abug.cart.common.response.ApiResponse;
import com.abug.cart.domain.valueobject.CartId;
import com.abug.cart.domain.valueobject.CartItemId;
import com.abug.cart.infrastructure.web.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/carts")
@RequiredArgsConstructor
public class CartController {
    private final CartUseCase cartUseCase;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CartResponse> createCart(@Valid @RequestBody(required = false) CreateCartRequest request) {
        var command = request == null ? new CartUseCase.CreateCartCommand(null, java.util.List.of()) : request.toCommand();
        return ApiResponse.success(CartResponse.from(cartUseCase.createCart(command)));
    }

    @GetMapping("/active")
    public ApiResponse<CartResponse> getActiveCart() {
        return ApiResponse.success(CartResponse.from(cartUseCase.getActiveCart()));
    }

    @GetMapping("/{id}")
    public ApiResponse<CartResponse> getCart(@PathVariable UUID id) {
        return ApiResponse.success(CartResponse.from(cartUseCase.getCart(new CartId(id))));
    }

    @PostMapping("/{id}/items")
    public ApiResponse<CartResponse> addItem(
            @PathVariable UUID id,
            @Valid @RequestBody AddCartItemRequest request
    ) {
        return ApiResponse.success(CartResponse.from(cartUseCase.addItem(new CartId(id), request.toCommand())));
    }

    @PatchMapping("/{id}/items/{itemId}")
    public ApiResponse<CartResponse> updateItemQuantity(
            @PathVariable UUID id,
            @PathVariable UUID itemId,
            @Valid @RequestBody UpdateCartItemQuantityRequest request
    ) {
        return ApiResponse.success(CartResponse.from(
                cartUseCase.updateItemQuantity(new CartId(id), CartItemId.of(itemId), request.quantity())));
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public ApiResponse<CartResponse> removeItem(@PathVariable UUID id, @PathVariable UUID itemId) {
        return ApiResponse.success(CartResponse.from(cartUseCase.removeItem(new CartId(id), CartItemId.of(itemId))));
    }

    @DeleteMapping("/{id}/items")
    public ApiResponse<CartResponse> clearCart(@PathVariable UUID id) {
        return ApiResponse.success(CartResponse.from(cartUseCase.clearCart(new CartId(id))));
    }

    @PutMapping("/{id}/address")
    public ApiResponse<CartResponse> setAddress(
            @PathVariable UUID id,
            @Valid @RequestBody SetCartAddressRequest request
    ) {
        return ApiResponse.success(CartResponse.from(cartUseCase.setAddress(new CartId(id), request.toCommand())));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteCart(@PathVariable UUID id) {
        cartUseCase.deleteCart(new CartId(id));
        return ApiResponse.success(null);
    }
}
