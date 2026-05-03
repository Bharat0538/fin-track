#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"
ANALYTICS_URL="$BASE_URL/dashboard"
EXPENSE_URL="$BASE_URL/analytics/expenses"

echo "==== 1. Register a User (Analytics Tester) ===="
REGISTER_PAYLOAD='{
  "email": "analyticstest@fintrack.example.com",
  "password": "Password123!",
  "firstName": "Analytics",
  "lastName": "Tester",
  "organizationName": "Analytics Test Org",
  "userType": "INDIVIDUAL"
}'

curl -s -X POST "$AUTH_URL/register" \
  -H "Content-Type: application/json" \
  -d "$REGISTER_PAYLOAD" > /dev/null

echo "==== 2. Login to get Token ===="
LOGIN_PAYLOAD='{
  "email": "analyticstest@fintrack.example.com",
  "password": "Password123!"
}'

LOGIN_RESP=$(curl -s -X POST "$AUTH_URL/login" \
  -H "Content-Type: application/json" \
  -d "$LOGIN_PAYLOAD")

TOKEN=$(echo "$LOGIN_RESP" | jq -r '.accessToken')
TOKEN="${TOKEN%\"}"
TOKEN="${TOKEN#\"}"

if [ "$TOKEN" == "null" ] || [ -z "$TOKEN" ]; then
    echo "Failed to get token"
    exit 1
fi
echo "Got Token!"

echo ""
echo "==== 3. Test Individual Dashboard GET ===="
INDIV_RESP=$(curl -s -X GET "$ANALYTICS_URL/individual" \
  -H "Authorization: Bearer $TOKEN")
echo $INDIV_RESP | jq . || echo $INDIV_RESP

echo ""
echo "==== 4. Test Organization Dashboard GET ===="
ORG_RESP=$(curl -s -X GET "$ANALYTICS_URL/organization" \
  -H "Authorization: Bearer $TOKEN")
echo $ORG_RESP | jq . || echo $ORG_RESP

echo ""
echo "==== 5. Test Expense Categories GET ===="
CAT_RESP=$(curl -s -X GET "$EXPENSE_URL/categories" \
  -H "Authorization: Bearer $TOKEN")
echo $CAT_RESP | jq . || echo $CAT_RESP

echo ""
echo "==== 6. Test Expense Trends GET ===="
TREND_RESP=$(curl -s -X GET "$EXPENSE_URL/trends" \
  -H "Authorization: Bearer $TOKEN")
echo $TREND_RESP | jq . || echo $TREND_RESP

echo ""
echo "==== DONE! ===="
