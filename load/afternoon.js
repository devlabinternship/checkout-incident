// A compressed Basketly afternoon (~20 minutes): quiet morning, lunchtime ramp, the 14:00-19:00 peak, evening.
// The provider's behaviour follows the real acquirer's afternoon profile (slower, a few more errors and stalls).
//
//   k6 run load/afternoon.js
//   BASE_URL / PROVIDER_URL override http://localhost:8080 and http://localhost:9090.
import http from 'k6/http';
import { check } from 'k6';
import { uuidv4 } from 'https://jslib.k6.io/k6-utils/1.4.0/index.js';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const PROVIDER = __ENV.PROVIDER_URL || 'http://localhost:9090';
const json = { headers: { 'Content-Type': 'application/json' } };

const PROVIDER_PROFILE = {
  morning:   { latencyMs: 120, jitterMs: 40,  declineRate: 0.04, errorRate: 0.0005, stallRate: 0.0,   stallMs: 20000 },
  afternoon: { latencyMs: 320, jitterMs: 180, declineRate: 0.07, errorRate: 0.0025, stallRate: 0.003, stallMs: 20000 },
  evening:   { latencyMs: 150, jitterMs: 60,  declineRate: 0.05, errorRate: 0.001,  stallRate: 0.0,   stallMs: 20000 },
};

const weather = (name, startTime) => ({
  executor: 'shared-iterations', vus: 1, iterations: 1, startTime, exec: 'setProvider', env: { PROFILE: name },
});

export const options = {
  scenarios: {
    shoppers: {
      executor: 'ramping-arrival-rate',
      exec: 'shop',
      startRate: 4,
      timeUnit: '1s',
      preAllocatedVUs: 50,
      maxVUs: 400,
      stages: [
        { duration: '3m', target: 6 },
        { duration: '2m', target: 14 },
        { duration: '10m', target: 16 },
        { duration: '5m', target: 6 },
      ],
    },
    morning: weather('morning', '0s'),
    afternoon: weather('afternoon', '5m'),
    evening: weather('evening', '15m'),
  },
  thresholds: {
    'http_req_duration{name:checkout}': ['p(99)<300'],
    'http_req_failed{name:checkout}': ['rate<0.02'],
  },
};

export function setProvider() {
  http.put(`${PROVIDER}/admin/config`, JSON.stringify(PROVIDER_PROFILE[__ENV.PROFILE]), json);
}

export function shop() {
  const cart = http.post(`${BASE}/carts`, JSON.stringify({ customerEmail: `shopper${__VU}@example.com` }), json);
  if (!check(cart, { 'cart created': (r) => r.status === 201 })) return;
  const cartId = cart.json('id');

  const items = 5 + Math.floor(Math.random() * 10);
  for (let i = 0; i < items; i++) {
    const sku = 'GR-' + String(1 + Math.floor(Math.random() * 400)).padStart(4, '0');
    http.post(`${BASE}/carts/${cartId}/items`, JSON.stringify({ sku, quantity: 1 + Math.floor(Math.random() * 3) }),
      json);
  }

  const res = http.post(`${BASE}/checkout`, JSON.stringify({ cartId, cardToken: 'tok_visa' }), {
    headers: { 'Content-Type': 'application/json', 'Idempotency-Key': uuidv4() },
    tags: { name: 'checkout' },
    timeout: '60s',
  });
  check(res, { 'checkout answered': (r) => [200, 402].includes(r.status) });
}
