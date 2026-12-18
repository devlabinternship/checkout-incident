package com.basketly.checkout.payment;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Client for the card payment provider's charges API. */
@Component
public class PaymentClient {

    public record ChargeResult(String id, String status, String declineCode) {

        public boolean approved() {
            return "APPROVED".equals(status);
        }
    }

    private final RestClient http;

    public PaymentClient(RestClient.Builder builder, @Value("${payments.base-url}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2_000);
        this.http = builder.baseUrl(baseUrl).requestFactory(factory).build();
    }

    /** @throws org.springframework.web.client.RestClientException when the provider cannot be reached or fails */
    public ChargeResult charge(String merchantReference, BigDecimal amount, String cardToken) {
        return http.post()
                .uri("/v1/charges")
                .body(Map.of("merchantReference", merchantReference, "amount", amount, "currency", "AZN",
                        "cardToken", cardToken))
                .retrieve()
                .body(ChargeResult.class);
    }
}
