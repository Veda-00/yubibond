#!/usr/bin/env bash
# End-to-end smoke test against a RUNNING server (./run.sh serve  or  docker run -p 8080:8080 yubi-bond).
set -euo pipefail
BASE="${1:-http://localhost:8080}"
DIR="$(cd "$(dirname "$0")/.." && pwd)/samples"
echo "== price (reference bond, expect cleanPricePer100 94.634362)"
curl -sS -X POST "$BASE/api/v1/bonds/price" -H 'Content-Type: application/json' -d @"$DIR/price-request.json"; echo
echo "== zero coupon"
curl -sS -X POST "$BASE/api/v1/bonds/price" -H 'Content-Type: application/json' -d @"$DIR/zero-coupon-request.json"; echo
echo "== sensitivity"
curl -sS -X POST "$BASE/api/v1/bonds/sensitivity" -H 'Content-Type: application/json' -d @"$DIR/sensitivity-request.json"; echo
echo "== invalid input (expect HTTP 400)"
curl -sS -o /dev/null -w "%{http_code}\n" -X POST "$BASE/api/v1/bonds/price" -H 'Content-Type: application/json' \
  -d '{"faceValue":100,"couponRate":0.05,"frequency":3,"maturityDate":"2030-01-01","settlementDate":"2026-01-01","dayCount":"ACT_ACT_ICMA","yield":0.05}'
