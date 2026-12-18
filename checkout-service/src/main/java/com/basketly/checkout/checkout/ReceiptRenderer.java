package com.basketly.checkout.checkout;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import com.basketly.checkout.cart.CartModels.CartLine;

/** Plain-text receipt shown in the app and attached to the confirmation email. */
final class ReceiptRenderer {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.of("Asia/Baku"));

    private ReceiptRenderer() {
    }

    static String render(long orderId, String customerEmail, List<CartLine> lines, BigDecimal total, Instant at) {
        StringBuilder sb = new StringBuilder(2048);
        sb.append("BASKETLY — Order #").append(orderId).append('\n')
          .append(TIME.format(at)).append("   ").append(customerEmail).append('\n')
          .append("-".repeat(56)).append('\n');
        for (CartLine line : lines) {
            sb.append(String.format("%-34s %3d x %7.2f %8.2f%n", line.name(), line.quantity(), line.unitPrice(),
                    line.lineTotal()));
        }
        sb.append("-".repeat(56)).append('\n')
          .append(String.format("%-46s %8.2f AZN%n", "TOTAL", total))
          .append("Thank you for shopping with Basketly. Delivery slots and returns: basketly.example/help\n");
        return sb.toString();
    }
}
