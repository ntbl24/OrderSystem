package com.abug.order.infrastructure.persistence.adapter;

import com.abug.order.domain.model.Order;
import com.abug.order.domain.model.OrderAddress;
import com.abug.order.domain.model.OrderItem;
import com.abug.order.domain.model.OrderTransaction;
import com.abug.order.domain.valueobject.*;
import com.abug.order.infrastructure.persistence.entity.OrderAddressEntity;
import com.abug.order.infrastructure.persistence.entity.OrderEntity;
import com.abug.order.infrastructure.persistence.entity.OrderItemEntity;
import com.abug.order.infrastructure.persistence.entity.OrderTransactionEntity;

public final class OrderPersistenceMapper {
    private OrderPersistenceMapper() {}

    public static Order toDomain(OrderEntity entity) {
        return Order.reconstitute(
                OrderId.of(entity.getId()),
                OrderNumber.of(entity.getOrderNumber()),
                entity.getUserId() == null ? null : UserId.of(entity.getUserId()),
                CartId.of(entity.getCartId()),
                entity.getIdempotencyKey(),
                entity.getStatus(),
                entity.getPaymentStatus(),
                entity.getReservationStatus(),
                entity.getCurrencyCode(),
                entity.getDiscountTotal(),
                entity.getShippingTotal(),
                entity.getTaxTotal(),
                toDomainAddress(entity.getShippingAddress()),
                entity.getPaymentMethod(),
                entity.getNotes(),
                entity.getExpiresAt(),
                entity.getPlacedAt(),
                entity.getCanceledAt(),
                entity.getCancelReason(),
                entity.getPaymentId() == null ? null : PaymentId.of(entity.getPaymentId()),
                entity.getReviewPaymentId() == null ? null : PaymentId.of(entity.getReviewPaymentId()),
                entity.getRowVersion(),
                entity.getItems().stream().map(OrderPersistenceMapper::toDomainItem).toList(),
                entity.getTransactions().stream().map(OrderPersistenceMapper::toDomainTransaction).toList()
        );
    }

    public static OrderEntity toNewEntity(Order order) {
        OrderEntity entity = new OrderEntity(
                order.getId().value(),
                order.getOrderNumber().value(),
                order.getUserId() == null ? null : order.getUserId().value(),
                order.getCartId().value(),
                order.getIdempotencyKey(),
                order.getStatus(),
                order.getPaymentStatus(),
                order.getReservationStatus(),
                order.getCurrencyCode(),
                order.getSubtotal(),
                order.getDiscountTotal(),
                order.getShippingTotal(),
                order.getTaxTotal(),
                order.getTotal(),
                order.getPaymentMethod(),
                order.getNotes(),
                order.getExpiresAt(),
                order.getPlacedAt(),
                order.getCanceledAt(),
                order.getCancelReason(),
                order.getPaymentId() == null ? null : order.getPaymentId().value(),
                order.getReviewPaymentId() == null ? null : order.getReviewPaymentId().value()
        );
        entity.setInitialItems(order.getItems().stream().map(OrderPersistenceMapper::toItemEntity).toList());
        entity.setInitialShippingAddress(toAddressEntity(order.getShippingAddress()));
        entity.appendNewTransactions(order.getTransactions().stream().map(OrderPersistenceMapper::toTransactionEntity).toList());
        return entity;
    }

    public static void copyMutableState(Order order, OrderEntity entity) {
        entity.updateMutableState(
                order.getStatus(),
                order.getPaymentStatus(),
                order.getReservationStatus(),
                order.getCanceledAt(),
                order.getCancelReason(),
                order.getPaymentId() == null ? null : order.getPaymentId().value(),
                order.getReviewPaymentId() == null ? null : order.getReviewPaymentId().value()
        );
        entity.appendNewTransactions(order.getTransactions().stream().map(OrderPersistenceMapper::toTransactionEntity).toList());
    }

    private static OrderItem toDomainItem(OrderItemEntity e) {
        return new OrderItem(
                e.getId(),
                ProductId.of(e.getProductId()),
                VariantId.of(e.getVariantId()),
                e.getProductName(),
                e.getSku(),
                e.getThumbnail(),
                e.getVariantOptions(),
                e.getUnitPrice(),
                e.getQuantity(),
                e.getCreatedAt()
        );
    }

    private static OrderItemEntity toItemEntity(OrderItem i) {
        return new OrderItemEntity(
                i.getId(),
                i.getProductId().value(),
                i.getVariantId().value(),
                i.getProductName(),
                i.getSku(),
                i.getThumbnail(),
                i.getVariantOptions(),
                i.getUnitPrice(),
                i.getQuantity(),
                i.getSubtotal(),
                i.getCreatedAt()
        );
    }

    private static OrderAddress toDomainAddress(OrderAddressEntity e) {
        return new OrderAddress(
                e.getId(),
                e.getRecipientName(),
                e.getPhone(),
                e.getAddressLine(),
                e.getWard(),
                e.getDistrict(),
                e.getProvince(),
                e.getCountryCode(),
                e.getCreatedAt()
        );
    }

    private static OrderAddressEntity toAddressEntity(OrderAddress a) {
        return new OrderAddressEntity(
                a.id(),
                a.recipientName(),
                a.phone(),
                a.addressLine(),
                a.ward(),
                a.district(),
                a.province(),
                a.countryCode(),
                a.createdAt()
        );
    }

    private static OrderTransaction toDomainTransaction(OrderTransactionEntity e) {
        return new OrderTransaction(
                e.getId(),
                e.getPaymentId(),
                e.getTransactionType(),
                e.getAmount(),
                e.getCurrencyCode(),
                e.getReferenceId(),
                e.getCreatedAt()
        );
    }

    private static OrderTransactionEntity toTransactionEntity(OrderTransaction t) {
        return new OrderTransactionEntity(
                t.id(),
                t.paymentId(),
                t.transactionType(),
                t.amount(),
                t.currencyCode(),
                t.referenceId(),
                t.createdAt()
        );
    }
}
