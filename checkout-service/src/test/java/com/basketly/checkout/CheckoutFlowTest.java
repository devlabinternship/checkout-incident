package com.basketly.checkout;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import com.basketly.checkout.cart.CartModels.Cart;
import com.basketly.checkout.checkout.CheckoutModels.CheckoutResponse;
import com.basketly.checkout.checkout.CheckoutModels.Outcome;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CheckoutFlowTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static WireMockServer provider = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        provider.start();
    }

    @DynamicPropertySource
    static void providerUrl(DynamicPropertyRegistry registry) {
        registry.add("payments.base-url", provider::baseUrl);
    }

    @AfterAll
    static void stopProvider() {
        provider.stop();
    }

    @Autowired
    TestRestTemplate http;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void resetProvider() {
        provider.resetAll();
        provider.stubFor(post(urlEqualTo("/v1/charges"))
                .willReturn(aResponse().withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":\"ch_ok\",\"status\":\"APPROVED\"}")));
        provider.stubFor(post(urlEqualTo("/v1/charges"))
                .withRequestBody(matchingJsonPath("$.cardToken", com.github.tomakehurst.wiremock.client.WireMock.equalTo("tok_declined")))
                .willReturn(aResponse().withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":\"ch_no\",\"status\":\"DECLINED\",\"declineCode\":\"insufficient_funds\"}")));
    }

    private UUID cartWithTwoItems() {
        Cart cart = http.postForObject("/carts", Map.of("customerEmail", "ayla@example.com"), Cart.class);
        http.postForObject("/carts/" + cart.id() + "/items", Map.of("sku", "GR-0001", "quantity", 2), Cart.class);
        http.postForObject("/carts/" + cart.id() + "/items", Map.of("sku", "GR-0002", "quantity", 1), Cart.class);
        return cart.id();
    }

    private ResponseEntity<CheckoutResponse> checkout(String key, UUID cartId, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Idempotency-Key", key);
        return http.postForEntity("/checkout",
                new HttpEntity<>(Map.of("cartId", cartId, "cardToken", token), headers), CheckoutResponse.class);
    }

    private String statusOf(long orderId) {
        return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
    }

    @Test
    void approvedPaymentMarksTheOrderPaid() {
        ResponseEntity<CheckoutResponse> r = checkout(UUID.randomUUID().toString(), cartWithTwoItems(), "tok_visa");
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(r.getBody().outcome()).isEqualTo(Outcome.PAID);
        assertThat(r.getBody().receipt()).contains("TOTAL");
        assertThat(statusOf(r.getBody().orderId())).isEqualTo("PAID");
    }

    @Test
    void declinedPaymentIsReportedAndRecorded() {
        ResponseEntity<CheckoutResponse> r = checkout(UUID.randomUUID().toString(), cartWithTwoItems(), "tok_declined");
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.PAYMENT_REQUIRED);
        assertThat(statusOf(r.getBody().orderId())).isEqualTo("DECLINED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM payment_declines WHERE order_id = ?", Integer.class,
                r.getBody().orderId())).isEqualTo(1);
    }

    @Test
    void retryWithTheSameKeyDoesNotChargeTwice() {
        String key = UUID.randomUUID().toString();
        UUID cart = cartWithTwoItems();
        CheckoutResponse first = checkout(key, cart, "tok_visa").getBody();
        CheckoutResponse second = checkout(key, cart, "tok_visa").getBody();
        assertThat(second.orderId()).isEqualTo(first.orderId());
        provider.verify(1, postRequestedFor(urlEqualTo("/v1/charges")));
    }

    @Test
    void providerOutageFailsTheOrderAndRecordsAnIncident() {
        provider.resetAll();
        provider.stubFor(post(urlEqualTo("/v1/charges")).willReturn(aResponse().withStatus(503)));
        ResponseEntity<CheckoutResponse> r = checkout(UUID.randomUUID().toString(), cartWithTwoItems(), "tok_visa");
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(statusOf(r.getBody().orderId())).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM provider_incidents WHERE order_id = ?", Integer.class,
                r.getBody().orderId())).isEqualTo(1);
    }
}
