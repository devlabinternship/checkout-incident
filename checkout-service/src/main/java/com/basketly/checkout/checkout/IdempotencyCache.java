package com.basketly.checkout.checkout;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.basketly.checkout.checkout.CheckoutModels.CheckoutResponse;
import org.springframework.stereotype.Component;

/**
 * The mobile app retries a checkout with the same Idempotency-Key when the network drops.
 * Keeping the response lets us answer the retry without charging the card again.
 */
@Component
public class IdempotencyCache {

    private final Map<String, CheckoutResponse> responses = new ConcurrentHashMap<>();

    public Optional<CheckoutResponse> find(String key) {
        return Optional.ofNullable(responses.get(key));
    }

    public void put(String key, CheckoutResponse response) {
        responses.put(key, response);
    }
}
