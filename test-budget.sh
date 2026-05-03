#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"

echo "==== 1. Register a User (Budget Tester) ===="
REGISTER_PAYLOAD='{
  "email": "budgettest@fintrack.example.com",
  "password": "Password123!",
  "firstName": "Budget",
  "lastName": "Tester",
  "organizationName": "Budget Test Org",
  "userType": "INDIVIDUAL"
}'

REGISTER_RESP=$(curl -s -X POST "$AUTH_URL/register" \
  -H "Content-Type: application/json" \
  -d "$REGISTER_PAYLOAD")

echo "Register Response:"
echo $REGISTER_RESP | jq . || echo $REGISTER_RESP

echo ""
echo "==== 2. Login to get Token ===="
LOGIN_PAYLOAD='{
  "email": "budgettest@fintrack.example.com",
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
echo "==== 3. Create a Budget ===="
BUDGET_PAYLOAD=$(cat <<EOF
{
  "name": "Q1 2024 Tech Budget",
  "periodType": "QUARTERLY",
  "startDate": "2024-01-01",
  "endDate": "2024-03-31",
  "totalAmount": 10000.00,
  "currency": "USD",
  "lineItems": [
    {
      "category": "Software Subscriptions",
      "plannedAmount": 3000.00,
      "alertThresholdPct": 90.0
    },
    {
      "category": "Cloud Hosting",
      "plannedAmount": 5000.00,
      "alertThresholdPct": 80.0
    },
    {
      "category": "Hardware",
      "plannedAmount": 2000.00,
      "alertThresholdPct": 100.0
    }
  ]
}
EOF
)

BUDGET_RESP=$(curl -s -X POST "$BASE_URL/budgets" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$BUDGET_PAYLOAD")

echo "Budget Create Response:"
echo $BUDGET_RESP | jq . || echo $BUDGET_RESP

BUDGET_ID=$(echo "$BUDGET_RESP" | jq -r '.data.id')
if [ "$BUDGET_ID" == "null" ] || [ -z "$BUDGET_ID" ]; then
    echo "Failed to create budget"
    exit 1
fi
echo "Budget ID: $BUDGET_ID"

echo ""
echo "==== 4. Update Actual Spending (Cloud Hosting) ===="
UPDATE_AWS_PAYLOAD='{"actualAmount": 4500.00}'
UPDATE_RESP=$(curl -s -X PATCH "$BASE_URL/budgets/$BUDGET_ID/line-items/Cloud%20Hosting/actual" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$UPDATE_AWS_PAYLOAD")

echo "Update Actual Amount Response:"
echo $UPDATE_RESP | jq . || echo $UPDATE_RESP

echo ""
echo "==== 5. Update Actual Spending (Software) ===="
UPDATE_SW_PAYLOAD='{"actualAmount": 1500.00}'
curl -s -X PATCH "$BASE_URL/budgets/$BUDGET_ID/line-items/Software%20Subscriptions/actual" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$UPDATE_SW_PAYLOAD" > /dev/null
echo "Updated Software Subscriptions Actual to $1500.00"

echo ""
echo "==== 6. Get Budget (Verify DB Generated Variances) ===="
GET_BUDGET_RESP=$(curl -s -X GET "$BASE_URL/budgets/$BUDGET_ID" \
  -H "Authorization: Bearer $TOKEN")

echo "Get Budget Response:"
echo $GET_BUDGET_RESP | jq . || echo $GET_BUDGET_RESP

echo ""
echo "==== 7. Take Budget Snapshot ===="
SNAP_RESP=$(curl -s -X POST "$BASE_URL/budgets/$BUDGET_ID/snapshots" \
  -H "Authorization: Bearer $TOKEN")

echo "Snapshot Create Response:"
echo $SNAP_RESP | jq . || echo $SNAP_RESP

echo ""
echo "==== DONE! ===="
