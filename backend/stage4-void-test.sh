#!/usr/bin/env bash
# Stage 4 void acceptance tests. Backend must be running.
# Requires env: ADMIN_PIN, CASHIER_NAME, CASHIER_PIN.
# Creates one sale, voids it, verifies stock + analytics + audit.
# Uses an existing product; leaves product quantity net-zero after test.
set -u
B=${B:-http://localhost:8080}
H='Content-Type: application/json'
pass=0; fail=0

: "${ADMIN_PIN:?ADMIN_PIN env var is required}"
: "${CASHIER_NAME:?CASHIER_NAME env var is required}"
: "${CASHIER_PIN:?CASHIER_PIN env var is required}"

req() {
  local m=$1 u=$2 data=${3:-} tok=${4:-} out
  if [ -n "$tok" ] && [ -n "$data" ]; then
    out=$(curl -s -w '\n%{http_code}' -X "$m" "$u" -H "$H" -H "Authorization: Bearer $tok" -d "$data")
  elif [ -n "$tok" ]; then
    out=$(curl -s -w '\n%{http_code}' -X "$m" "$u" -H "Authorization: Bearer $tok")
  elif [ -n "$data" ]; then
    out=$(curl -s -w '\n%{http_code}' -X "$m" "$u" -H "$H" -d "$data")
  else
    out=$(curl -s -w '\n%{http_code}' -X "$m" "$u")
  fi
  code=${out##*$'\n'}; body=${out%$'\n'*}
}

check() {
  local name=$1 exp=$2 actual=$3 ok=0 e
  IFS='|' read -ra EXP <<< "$exp"
  for e in "${EXP[@]}"; do [ "$actual" = "$e" ] && ok=1; done
  if [ "$ok" -eq 1 ]; then echo "PASS  $name"; pass=$((pass+1))
  else echo "FAIL  $name (expected $exp, got $actual)"; fail=$((fail+1)); fi
}

tokof() { echo "$1" | grep -oE '"accessToken":"[^"]+"' | sed -E 's/"accessToken":"([^"]+)"/\1/'; }

echo "== login admin =="
req POST "$B/api/auth/admin-login" "{\"pin\":\"$ADMIN_PIN\"}"; ADMIN_TOK=$(tokof "$body")
[ "$code" = "200" ] || { echo "FATAL admin login HTTP $code"; exit 2; }
echo "== login cashier =="
req POST "$B/api/auth/cashier-login" "{\"name\":\"$CASHIER_NAME\",\"pin\":\"$CASHIER_PIN\"}"; CASHIER_TOK=$(tokof "$body")
[ "$code" = "200" ] || { echo "FATAL cashier login HTTP $code"; exit 2; }
[ -n "$ADMIN_TOK" ] && [ -n "$CASHIER_TOK" ] || { echo "FATAL token extraction"; exit 2; }

echo "== find product with quantity >= 2 =="
req GET "$B/api/products" "" "$ADMIN_TOK"
[ "$code" = "200" ] || { echo "FATAL GET /api/products HTTP $code"; exit 2; }
PROD_IDS=$(echo "$body" | grep -oE '"id":[0-9]+' | cut -d: -f2)
PROD_ID=""; PROD_QTY_BEFORE=""
for pid in $PROD_IDS; do
  req GET "$B/api/products/$pid" "" "$ADMIN_TOK"
  if [ "$code" = "200" ]; then
    qty=$(echo "$body" | grep -oE '"quantity":[0-9]+' | head -1 | cut -d: -f2)
    if [ -n "$qty" ] && [ "$qty" -ge 2 ]; then PROD_ID=$pid; PROD_QTY_BEFORE=$qty; break; fi
  fi
done
[ -n "$PROD_ID" ] || { echo "FATAL no product with quantity >= 2 found"; exit 2; }
echo "using product id=$PROD_ID qty_before=$PROD_QTY_BEFORE"

echo "== baseline analytics =="
TODAY=$(date +%Y-%m-%d)
req GET "$B/api/analytics/overview?from=$TODAY&to=$TODAY" "" "$ADMIN_TOK"
R_BEFORE=$(echo "$body" | grep -oE '"revenue":[0-9.]+' | head -1 | cut -d: -f2)
echo "revenue baseline=$R_BEFORE"

echo "== create sale =="
req POST "$B/api/sales" "{\"items\":[{\"productId\":$PROD_ID,\"quantity\":2}]}" "$ADMIN_TOK"
check "1  create sale -> 201" 201 "$code"
SALE_ID=$(echo "$body" | grep -oE '"id":[0-9]+' | head -1 | cut -d: -f2)
[ -n "$SALE_ID" ] || { echo "FATAL could not extract sale id"; exit 2; }
echo "created sale id=$SALE_ID"

echo "== verify stock dropped =="
req GET "$B/api/products/$PROD_ID" "" "$ADMIN_TOK"
QTY_AFTER_CREATE=$(echo "$body" | grep -oE '"quantity":[0-9]+' | head -1 | cut -d: -f2)
EXPECTED_QTY=$((PROD_QTY_BEFORE - 2))
check "2  product qty dropped by 2 ($PROD_QTY_BEFORE -> $EXPECTED_QTY)" "$EXPECTED_QTY" "$QTY_AFTER_CREATE"

echo "== verify sale in analytics (PAID) =="
req GET "$B/api/analytics/overview?from=$TODAY&to=$TODAY" "" "$ADMIN_TOK"
R_DURING=$(echo "$body" | grep -oE '"revenue":[0-9.]+' | head -1 | cut -d: -f2)
R_INCREASED="no"
if [ -n "$R_DURING" ] && [ -n "$R_BEFORE" ]; then
  awk -v a="$R_DURING" -v b="$R_BEFORE" 'BEGIN{exit !(a>b)}' && R_INCREASED="yes"
fi
check "3  analytics revenue increased after create ($R_BEFORE -> $R_DURING)" "yes" "$R_INCREASED"

echo "== security tests =="
req POST "$B/api/sales/$SALE_ID/void" "" "$CASHIER_TOK"
check "4  cashier void -> 403" 403 "$code"
req POST "$B/api/sales/$SALE_ID/void"
check "5  no-token void -> 401" 401 "$code"

echo "== admin void =="
req POST "$B/api/sales/$SALE_ID/void" "" "$ADMIN_TOK"
check "6  admin void -> 200" 200 "$code"
if echo "$body" | grep -q 'VOIDED'; then VOIDED="yes"; else VOIDED="no"; fi
check "7  response has VOIDED status" "yes" "$VOIDED"

echo "== verify stock restored =="
req GET "$B/api/products/$PROD_ID" "" "$ADMIN_TOK"
QTY_AFTER_VOID=$(echo "$body" | grep -oE '"quantity":[0-9]+' | head -1 | cut -d: -f2)
check "8  product qty restored to $PROD_QTY_BEFORE" "$PROD_QTY_BEFORE" "$QTY_AFTER_VOID"

echo "== idempotency =="
req POST "$B/api/sales/$SALE_ID/void" "" "$ADMIN_TOK"
check "9  double void -> 409" 409 "$code"

echo "== nonexistent =="
req POST "$B/api/sales/999999/void" "" "$ADMIN_TOK"
check "10 void nonexistent -> 404" 404 "$code"

echo "== analytics excludes voided =="
req GET "$B/api/analytics/overview?from=$TODAY&to=$TODAY" "" "$ADMIN_TOK"
R_AFTER=$(echo "$body" | grep -oE '"revenue":[0-9.]+' | head -1 | cut -d: -f2)
if [ -z "$R_BEFORE" ] || [ -z "$R_AFTER" ]; then
  check "11 analytics revenue excludes voided sale" "yes" "MISSING_BASELINE"
else
  R_RESTORED="no"
  awk -v a="$R_BEFORE" -v b="$R_AFTER" 'BEGIN{exit !(a-b<0.01 && b-a<0.01)}' && R_RESTORED="yes"
  check "11 analytics revenue excludes voided sale ($R_BEFORE -> $R_AFTER)" "yes" "$R_RESTORED"
fi

echo "== stock movement audit =="
req GET "$B/api/inventory/$PROD_ID/movements" "" "$ADMIN_TOK"
if echo "$body" | grep -q "Void of Sale #$SALE_ID"; then
  check "12 STOCK_IN void movement exists" "yes" "yes"
else
  check "12 STOCK_IN void movement exists" "yes" "no"
fi

echo "--------"
echo "passed $pass, failed $fail"
[ "$fail" -eq 0 ]
