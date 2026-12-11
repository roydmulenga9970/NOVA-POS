#!/usr/bin/env bash
# Stage 3 access-matrix acceptance tests. Backend must be running.
# Requires env: ADMIN_PIN, CASHIER_NAME, CASHIER_PIN.
# Tokens are held in shell vars and never printed.
set -u
B=${B:-http://localhost:8080}
H='Content-Type: application/json'
pass=0; fail=0

: "${ADMIN_PIN:?ADMIN_PIN env var is required}"
: "${CASHIER_NAME:?CASHIER_NAME env var is required}"
: "${CASHIER_PIN:?CASHIER_PIN env var is required}"

req() {  # method url [data] [token]  -> $code, $body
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

check() {  # name expected(pipe-separated) actual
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

req GET "$B/api/products";                                    check "1  no-token GET /products -> 401"                401       "$code"
req GET "$B/api/products" "" "$CASHIER_TOK";                  check "2  cashier GET /products -> 200"                200       "$code"
req GET "$B/api/products/1" "" "$CASHIER_TOK";                check "3  cashier GET /products/1 -> 200|404"          "200|404" "$code"
req POST "$B/api/sales" '{}' "$CASHIER_TOK";                  check "4  cashier POST /sales (empty) -> 400"          400       "$code"
req POST "$B/api/products" '{"name":"x","price":1,"quantity":0}' "$CASHIER_TOK"; check "5  cashier POST /products -> 403" 403 "$code"
req PUT  "$B/api/products/1" '{"name":"x","price":1,"quantity":0}' "$CASHIER_TOK"; check "6  cashier PUT /products/1 -> 403" 403 "$code"
req DELETE "$B/api/products/1" "" "$CASHIER_TOK";             check "7  cashier DELETE /products/1 -> 403"           403       "$code"
req GET  "$B/api/sales" "" "$CASHIER_TOK";                    check "8  cashier GET /sales -> 403"                   403       "$code"
req GET  "$B/api/sales/1" "" "$CASHIER_TOK";                  check "9  cashier GET /sales/1 -> 403"                 403       "$code"
req GET  "$B/api/analytics/overview?from=2026-01-01&to=2026-01-02" "" "$CASHIER_TOK"; check "10 cashier GET /analytics/overview -> 403" 403 "$code"
req GET  "$B/api/employees" "" "$CASHIER_TOK";                check "11 cashier GET /employees -> 403"               403       "$code"
req POST "$B/api/inventory/1/stock-in" '{"quantity":1,"reason":"x"}' "$CASHIER_TOK"; check "12 cashier POST /inventory/1/stock-in -> 403" 403 "$code"

req GET  "$B/api/employees" "" "$ADMIN_TOK";                  check "13 admin GET /employees -> 200"                 200       "$code"
req GET  "$B/api/analytics/overview?from=2026-01-01&to=2026-01-02" "" "$ADMIN_TOK"; check "14 admin GET /analytics/overview -> 200" 200 "$code"

req POST "$B/api/products" '{"name":"Stage3AccessTest","price":1,"quantity":0}' "$ADMIN_TOK"
check "15 admin POST /products -> 201" 201 "$code"
if [ "$code" = "201" ]; then
  pid=$(echo "$body" | grep -oE '"id":[0-9]+' | head -1 | grep -oE '[0-9]+')
  [ -n "$pid" ] && req DELETE "$B/api/products/$pid" "" "$ADMIN_TOK" >/dev/null
fi

echo "--------"
echo "passed $pass, failed $fail"
[ "$fail" -eq 0 ]
