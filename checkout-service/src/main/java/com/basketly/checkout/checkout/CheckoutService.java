package com.basketly.checkout.checkout;

import java.time.Instant;

import com.basketly.checkout.cart.CartModels.Cart;
import com.basketly.checkout.cart.CartRepository;
import com.basketly.checkout.checkout.CheckoutModels.CheckoutRequest;
import com.basketly.checkout.checkout.CheckoutModels.CheckoutResponse;
import com.basketly.checkout.checkout.CheckoutModels.Outcome;
import com.basketly.checkout.common.NotFoundException;
import com.basketly.checkout.payment.PaymentClient;
import com.basketly.checkout.payment.PaymentClient.ChargeResult;
import com.basketly.checkout.payment.ProviderIncidentLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

@Service
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

    private final CartRepository carts;
    private final PaymentClient payments;
    private final ProviderIncidentLog incidents;
    private final IdempotencyCache idempotency;
    private final JdbcTemplate jdbc;

    public CheckoutService(CartRepository carts, PaymentClient payments, ProviderIncidentLog incidents,
                           IdempotencyCache idempotency, JdbcTemplate jdbc) {
        this.carts = carts;
        this.payments = payments;
        this.incidents = incidents;
        this.idempotency = idempotency;
        this.jdbc = jdbc;
    }

    @Transactional
    public CheckoutResponse checkout(String idempotencyKey, CheckoutRequest request) {
        var previous = idempotency.find(idempotencyKey);
        if (previous.isPresent()) {
            return previous.get();
        }

        Cart cart = carts.find(request.cartId())
                .orElseThrow(() -> new NotFoundException("Cart " + request.cartId() + " not found"));
        if (cart.lines().isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }
        Instant now = Instant.now();
        long orderId = jdbc.queryForObject(
                "INSERT INTO orders (cart_id, customer_email, total, status) VALUES (?, ?, ?, 'PENDING') RETURNING id",
                Long.class, cart.id(), cart.customerEmail(), cart.total());

        CheckoutResponse response;
        try {
            ChargeResult charge = payments.charge("order-" + orderId, cart.total(), request.cardToken());
            if (charge.approved()) {
                jdbc.update("UPDATE orders SET status = 'PAID', payment_reference = ? WHERE id = ?", charge.id(), orderId);
                response = response(orderId, Outcome.PAID, cart, charge.id(), "Payment approved", now);
            } else {
                jdbc.update("UPDATE orders SET status = 'DECLINED' WHERE id = ?", orderId);
                jdbc.update("INSERT INTO payment_declines (order_id, decline_code) VALUES (?, ?)",
                        orderId, charge.declineCode());
                response = response(orderId, Outcome.DECLINED, cart, charge.id(),
                        "Card declined: " + charge.declineCode(), now);
            }
        } catch (RestClientException e) {
            log.error("Payment provider error for order {}: {}", orderId, e.getMessage());
            incidents.record(orderId, e.getMessage() == null ? e.getClass().getName() : e.getMessage());
            jdbc.update("UPDATE orders SET status = 'FAILED' WHERE id = ?", orderId);
            response = response(orderId, Outcome.FAILED, cart, null, "Payment provider unavailable, please retry",
                    now);
        }

        idempotency.put(idempotencyKey, response);
        return response;
    }

    @Transactional(readOnly = true)
    public CheckoutResponse order(long orderId) {
        return jdbc.query("SELECT * FROM orders WHERE id = ?", rs -> {
            if (!rs.next()) {
                throw new NotFoundException("Order " + orderId + " not found");
            }
            Cart cart = carts.find(rs.getObject("cart_id", java.util.UUID.class)).orElseThrow();
            String status = rs.getString("status");
            Outcome outcome = "PENDING".equals(status) ? Outcome.FAILED : Outcome.valueOf(status);
            return response(orderId, outcome, cart, rs.getString("payment_reference"), status,
                    rs.getTimestamp("created_at").toInstant());
        }, orderId);
    }

    private static CheckoutResponse response(long orderId, Outcome outcome, Cart cart, String reference,
                                             String message, Instant at) {
        String receipt = ReceiptRenderer.render(orderId, cart.customerEmail(), cart.lines(), cart.total(), at);
        return new CheckoutResponse(orderId, outcome, cart.total(), cart.lines(), reference, message, receipt, at);
    }
}
