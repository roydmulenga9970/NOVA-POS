#!/usr/bin/env bash
# Stage 2 checks for the product API. Backend must be running.
B=${B:-http://localhost:8080/api/products}
J='Content-Type: application/json'
pass=0; fail=0

req() { # method url [json]  ->  sets $code and $body
  local out
  if [ -n "$3" ]; then out=$(curl -s -w '\n%{http_code}' -X "$1" "$2" -H "$J" -d "$3")
  else out=$(curl -s -w '\n%{http_code}' -X "$1" "$2"); fi
  code=${out##*$'\n'}; body=${out%$'\n'*}
}
check() { # name expected actual
  if [ "$3" = "$2" ]; then echo "PASS  $1"; pass=$((pass+1))
  else echo "FAIL  $1 (expected $2, got $3)"; fail=$((fail+1)); fi
}
idof() { echo "$1" | grep -o '"id": *[0-9]*' | grep -o '[0-9]*$'; }

req GET "$B/999999";                                         check "1 GET missing product -> 404" 404 "$code"
req PUT "$B/999999" '{"name":"X","price":1,"quantity":1}';   check "2 PUT missing product -> 404" 404 "$code"
req DELETE "$B/999999";                                      check "3 DELETE missing product -> 404" 404 "$code"
req POST "$B" '{"name":"","price":1,"quantity":1}';          check "4 empty name -> 400" 400 "$code"
req POST "$B" '{"name":"X","price":-1,"quantity":1}';        check "5 negative price -> 400" 400 "$code"
req POST "$B" '{"name":"X","price":1,"quantity":-1}';        check "6 negative quantity -> 400" 400 "$code"
req POST "$B" '{"price":1,"quantity":1}';                    check "7 name field missing -> 400" 400 "$code"
req POST "$B" '{"name":"StageTwoTest","price":1.50,"quantity":5}'
check "8 valid product -> 201" 201 "$code"
id=$(idof "$body")
req POST "$B" "{\"id\":$id,\"name\":\"Hijack\",\"price\":1,\"quantity\":1}"
id2=$(idof "$body")
req GET "$B/$id"
case "$body" in *StageTwoTest*) r=kept;; *) r=overwritten;; esac
check "9 client-supplied id cannot overwrite a product" kept "$r"
for i in $id $id2; do [ -n "$i" ] && curl -s -o /dev/null -X DELETE "$B/$i"; done

echo "passed $pass, failed $fail"
[ "$fail" -eq 0 ]
