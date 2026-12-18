package com.basketly.paymentsim;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PaymentController {

    public record ChargeRequest(String merchantReference, BigDecimal amount, String currency, String cardToken) {
    }

    private final AtomicReference<SimConfig> config = new AtomicReference<>(SimConfig.calm());

    @PostMapping("/v1/charges")
    public ResponseEntity<Map<String, Object>> charge(@RequestBody ChargeRequest request) throws InterruptedException {
        SimConfig c = config.get();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        long delay = Math.max(0, c.latencyMs() + rnd.nextInt(-c.jitterMs(), c.jitterMs() + 1));
        if (rnd.nextDouble() < c.stallRate()) {
            delay += c.stallMs();
        }
        Thread.sleep(delay);

        if (rnd.nextDouble() < c.errorRate()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "upstream_unavailable", "message", "Acquirer temporarily unavailable"));
        }
        if ("tok_declined".equals(request.cardToken()) || rnd.nextDouble() < c.declineRate()) {
            return ResponseEntity.ok(Map.of("id", "ch_" + UUID.randomUUID(), "status", "DECLINED",
                    "declineCode", "insufficient_funds"));
        }
        return ResponseEntity.ok(Map.of("id", "ch_" + UUID.randomUUID(), "status", "APPROVED"));
    }

    @GetMapping("/admin/config")
    public SimConfig current() {
        return config.get();
    }

    @PutMapping("/admin/config")
    public SimConfig update(@RequestBody SimConfig next) {
        config.set(next);
        return next;
    }
}
