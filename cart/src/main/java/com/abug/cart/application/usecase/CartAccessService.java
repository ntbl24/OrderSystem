package com.abug.cart.application.usecase;

import com.abug.cart.application.port.out.CartRepository;
import com.abug.cart.application.port.out.CurrentUserPort;
import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.valueobject.CartId;
import com.abug.cart.domain.valueobject.UserId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CartAccessService {
    private final CurrentUserPort currentUserPort;
    private final CartRepository cartRepository;

    public UserId currentBuyerId() {
        return UserId.of(currentUserPort.currentUserId());
    }

    public Cart owned(Cart cart) {
        UserId buyerId = currentBuyerId();
        if (cart.getUserId() == null || !buyerId.equals(cart.getUserId())) {
            throw new AppException(ErrorCode.CART_NOT_FOUND);
        }
        return cart;
    }

    public Cart byId(CartId id) {
        return owned(cartRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.CART_NOT_FOUND)));
    }
}
