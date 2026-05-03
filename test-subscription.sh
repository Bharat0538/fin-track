#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"

echo "==== 1. Setup: Register User (Sub Tester) ===="
REG_PAYLOAD='{"email":"sub@test.example.com","password":"Password123!","firstName":"Sub","lastName":"Tester","organizationName":"SubTestOrg","userType":"INDIVIDUAL"}'
curl -s -X POST "$AUTH_URL/register" -H "Content-Type: application/json" -d "$REG_PAYLOAD" > /dev/null

echo "==== 2. Login User ===="
LOGIN_RESP=$(curl -s -X POST "$AUTH_URL/login" -H "Content-Type: application/json" -d '{"email":"sub@test.example.com","password":"Password123!"}')
TOKEN=$(echo "$LOGIN_RESP" | jq -r '.accessToken')
echo "Token obtained."

echo ""
echo "==== 3. Create Subscription (Netflix - $15.99/mo) ===="
SUB_PAYLOAD='{
  "name": "Netflix",
  "provider": "Netflix Inc.",
  "amount": 15.99,
  "currency": "USD",
  "billingCycle": "MONTHLY",
  "nextBillingDate": "2024-04-01",
  "category": "Entertainment",
  "notes": "Premium Plan"
}'
SUB_RESP=$(curl -s -X POST "$BASE_URL/subscriptions" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$SUB_PAYLOAD")

echo "Subscription Created:"
echo "$SUB_RESP" | jq .
SUB_ID=$(echo "$SUB_RESP" | jq -r '.data.id')

echo ""
echo "==== 4. List Subscriptions ===="
curl -s -X GET "$BASE_URL/subscriptions" \
  -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== 5. Update Subscription Status (TO PAUSED) ===="
curl -s -X PATCH "$BASE_URL/subscriptions/$SUB_ID/status?status=PAUSED" \
  -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== 6. Delete Subscription ===="
curl -s -X DELETE "$BASE_URL/subscriptions/$SUB_ID" \
  -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== 7. Verify Deletion (Should be empty list) ===="
curl -s -X GET "$BASE_URL/subscriptions" \
  -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== DONE! ===="
