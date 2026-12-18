package com.basketly.checkout.cart;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public final class CartModels {

    private CartModels() {
    }

    public record NewCart(@Email @NotBlank String customerEmail) {
    }

    public record NewItem(@NotBlank String sku, @Min(1) int quantity) {
    }

    public record CartLine(String sku, String name, int quantity, BigDecimal unitPrice) {

        public BigDecimal lineTotal() {
            return unitPrice.multiply(BigDecimal.valueOf(quantity));
        }
    }

    public record Cart(UUID id, String customerEmail, List<CartLine> lines) {

        public BigDecimal total() {
            return lines.stream().map(CartLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }
}
