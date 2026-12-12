#!/usr/bin/env bash
set -euo pipefail

base_url="${1:-${FINCORE_BASE_URL:-}}"
if [[ -z "$base_url" ]]; then
  echo "Usage: $0 https://staging.example.com" >&2
  exit 2
fi
base_url="${base_url%/}"
work_dir="$(mktemp -d)"
trap 'rm -rf "$work_dir"' EXIT

request() {
  local name="$1" method="$2" path="$3" expected="$4" data="${5:-}" token="${6:-}"
  local -a args=(--silent --show-error --request "$method" --dump-header "$work_dir/$name.headers" --output "$work_dir/$name.body" --write-out "%{http_code}" --header "X-Correlation-ID: smoke-${GITHUB_RUN_ID:-local}-${name}")
  [[ -n "$data" ]] && args+=(--header "Content-Type: application/json" --data "$data")
  [[ -n "$token" ]] && args+=(--header "Authorization: Bearer $token")
  local status
  status="$(curl "${args[@]}" "$base_url$path")"
  if [[ "$status" != "$expected" ]]; then
    echo "$name failed: expected HTTP $expected, received $status" >&2
    sed -n '1,20p' "$work_dir/$name.body" >&2
    exit 1
  fi
  grep -qi '^x-correlation-id:' "$work_dir/$name.headers" || {
    echo "$name response is missing X-Correlation-ID" >&2
    exit 1
  }
}

curl --fail --silent --show-error --retry 6 --retry-delay 10 --retry-all-errors "$base_url/actuator/health" > "$work_dir/health.body"
jq -e '.status == "UP"' "$work_dir/health.body" >/dev/null
request info GET /actuator/info 200
request system GET /api/v1/system/info 200

suffix="${GITHUB_RUN_ID:-$(date +%s)}-$(printf '%04d' "$((RANDOM % 10000))")"
email="smoke+$suffix@fincore.invalid"
password="Smoke${suffix}Aa1"
credentials="$(jq -cn --arg email "$email" --arg password "$password" '{email:$email,password:$password}')"

request register POST /api/v1/auth/register 201 "$credentials"
request login POST /api/v1/auth/login 200 "$credentials"
token="$(jq -er '.accessToken' "$work_dir/login.body")"
request me GET /api/v1/users/me 200 "" "$token"
request wallet POST /api/v1/wallets 201 '{"currency":"VND"}' "$token"
request wallets GET /api/v1/wallets 200 "" "$token"
jq -e 'length == 1 and .[0].currency == "VND"' "$work_dir/wallets.body" >/dev/null

echo "FINCORE staging smoke test passed for $base_url"
