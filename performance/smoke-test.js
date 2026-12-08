import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Rate } from 'k6/metrics';

const baseUrl = __ENV.FINCORE_BASE_URL || 'http://localhost:8080';
const currency = __ENV.FINCORE_CURRENCY || 'USD';
const businessErrors = new Rate('fincore_business_errors');
const transfers = new Counter('fincore_transfers_created');

export const options = {
  vus: Number(__ENV.FINCORE_PERF_VUS || 20),
  duration: __ENV.FINCORE_PERF_DURATION || '2m',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<500'],
    fincore_business_errors: ['rate<0.01'],
  },
};

function json(method, path, body, token, extraHeaders = {}) {
  return http.request(method, `${baseUrl}${path}`, body ? JSON.stringify(body) : null, {
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...extraHeaders,
    },
  });
}

function provisionUser(label) {
  const email = `perf-${label}-${Date.now()}-${Math.random().toString(16).slice(2)}@example.com`;
  const password = 'Performance123';
  check(json('POST', '/api/v1/auth/register', { email, password }), {
    'registration created': (response) => response.status === 201,
  });
  const login = json('POST', '/api/v1/auth/login', { email, password });
  check(login, { 'login succeeded': (response) => response.status === 200 });
  const token = login.json('accessToken');
  const wallet = json('POST', '/api/v1/wallets', { currency }, token);
  check(wallet, { 'wallet created': (response) => response.status === 201 });
  return { token, walletId: wallet.json('id') };
}

export function setup() {
  const source = provisionUser('source');
  const destination = provisionUser('destination');
  const deposit = json(
    'POST',
    `/api/v1/wallets/${source.walletId}/test-deposits`,
    { amount: 10000000, currency },
    source.token,
    { 'Idempotency-Key': `perf-seed-${Date.now()}` },
  );
  check(deposit, { 'source wallet funded': (response) => response.status === 201 });
  return { source, destination };
}

export default function (data) {
  const balance = json(
    'GET',
    `/api/v1/wallets/${data.source.walletId}/balance`,
    null,
    data.source.token,
  );
  const readOk = check(balance, { 'balance read succeeded': (response) => response.status === 200 });
  businessErrors.add(!readOk);

  const transfer = json(
    'POST',
    '/api/v1/transfers',
    {
      sourceWalletId: data.source.walletId,
      destinationWalletId: data.destination.walletId,
      amount: 1,
      currency,
    },
    data.source.token,
    { 'Idempotency-Key': `perf-${__VU}-${__ITER}-${Date.now()}` },
  );
  const transferOk = check(transfer, {
    'transfer created': (response) => response.status === 201,
  });
  businessErrors.add(!transferOk);
  if (transferOk) transfers.add(1);
  sleep(1);
}
