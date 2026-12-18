package com.basketly.checkout.checkout;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.basketly.checkout.cart.CartModels.CartLine;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class CheckoutModels {

    private CheckoutModels() {
    }

    public record CheckoutRequest(@NotNull UUID cartId, @NotBlank String cardToken) {
    }

    public enum Outcome { PAID, DECLINED, FAILED }

    public record CheckoutResponse(long orderId, Outcome outcome, BigDecimal total, List<CartLine> lines,
                                   String paymentReference, String message, String receipt, Instant createdAt) {
    }
}
