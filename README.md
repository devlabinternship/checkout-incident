# Basketly checkout platform

This repository holds Basketly's checkout service and a local stand-in for the card payment provider.

| Module | Port | What it is |
|---|---|---|
| `checkout-service` | 8080 | Carts, checkout and orders. Spring Boot 3, JDBC, PostgreSQL, Flyway. |
| `payment-provider-sim` | 9090 | Simulates the acquirer's `/v1/charges` API. Latency, declines, errors and stalls are set through `PUT /admin/config`. |

## Run it

```bash
docker compose up --build -d
```

This starts PostgreSQL, the provider simulator and the checkout service, plus:

- Prometheus on http://localhost:9091
- Grafana on http://localhost:3000. The "Checkout service" dashboard shows latency, status codes, connection pool, heap, GC and threads.

## Load profile

```bash
k6 run load/afternoon.js
```

This is a compressed afternoon of about 20 minutes. Traffic ramps from 4 to 16 checkouts per second. At the 5-minute mark, the provider switches to its afternoon behaviour: slower, with slightly more errors and occasional stalls.

## API

| Method | Path | |
|---|---|---|
| POST | `/carts` | `{customerEmail}` → cart |
| POST | `/carts/{id}/items` | `{sku, quantity}` |
| GET | `/carts/{id}` | |
| POST | `/checkout` | header `Idempotency-Key`, body `{cartId, cardToken}`. 200 paid, 402 declined, 502 provider failure |
| GET | `/orders/{id}` | |
| GET | `/actuator/health/liveness`, `/actuator/health/readiness` | probes used by the orchestrator |
| GET | `/actuator/prometheus` | metrics |

`cardToken: "tok_declined"` is always declined by the simulator.

## Test

```bash
mvn test     # needs Docker (Testcontainers); the provider is WireMock in tests
```

## Diagnostics

The service runs on a standard JDK image, so `jcmd`, thread dumps and JFR are available inside the container:

```bash
docker compose exec checkout jcmd 1 Thread.print
docker compose exec checkout jcmd 1 GC.heap_dump /tmp/heap.hprof && docker compose cp checkout:/tmp/heap.hprof .
docker compose exec checkout jcmd 1 JFR.start duration=120s filename=/tmp/rec.jfr
```
