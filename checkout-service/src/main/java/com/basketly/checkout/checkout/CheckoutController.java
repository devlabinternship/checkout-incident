package com.basketly.checkout.checkout;

import com.basketly.checkout.checkout.CheckoutModels.CheckoutRequest;
import com.basketly.checkout.checkout.CheckoutModels.CheckoutResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CheckoutController {

    private final CheckoutService service;

    public CheckoutController(CheckoutService service) {
        this.service = service;
    }

    @PostMapping("/checkout")
    public ResponseEntity<CheckoutResponse> checkout(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                                     @Valid @RequestBody CheckoutRequest body) {
        CheckoutResponse response = service.checkout(idempotencyKey, body);
        HttpStatus status = switch (response.outcome()) {
            case PAID -> HttpStatus.OK;
            case DECLINED -> HttpStatus.PAYMENT_REQUIRED;
            case FAILED -> HttpStatus.BAD_GATEWAY;
        };
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping("/orders/{id}")
    public CheckoutResponse order(@PathVariable long id) {
        return service.order(id);
    }
}
