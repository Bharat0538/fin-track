#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"

echo "==== 1. Register a User (Savings Tester) ===="
REGISTER_PAYLOAD='{
  "email": "savingstest@fintrack.example.com",
  "password": "Password123!",
  "firstName": "Savings",
  "lastName": "Tester",
  "organizationName": "Savings Test Org",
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
  "email": "savingstest@fintrack.example.com",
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
echo "==== 3. Create a Savings Goal (New Car) ===="
GOAL_PAYLOAD='{
  "name": "New Car Fund",
  "description": "Saving for a Tesla Model 3",
  "targetAmount": 45000.00,
  "targetDate": "2025-12-31",
  "currency": "USD",
  "icon": "car",
  "color": "#E74C3C",
  "monthlyTarget": 1000.00
}'

GOAL_RESP=$(curl -s -X POST "$BASE_URL/savings-goals" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$GOAL_PAYLOAD")

echo "Create Goal Response:"
echo $GOAL_RESP | jq . || echo $GOAL_RESP

GOAL_ID=$(echo "$GOAL_RESP" | jq -r '.data.id')
echo "Goal ID: $GOAL_ID"

echo ""
echo "==== 4. Add Initial Contribution ($5000) ===="
CONTRIB1_PAYLOAD='{
  "amount": 5000.00,
  "notes": "Initial deposit from bonus",
  "contributionDate": "2024-03-08"
}'

CONTRIB1_RESP=$(curl -s -X POST "$BASE_URL/savings-goals/$GOAL_ID/contributions" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$CONTRIB1_PAYLOAD")

echo "Contribution 1 Response:"
echo $CONTRIB1_RESP | jq . || echo $CONTRIB1_RESP

echo ""
echo "==== 5. Get Goal (Verify currentAmount = $5000) ===="
GET_GOAL_RESP=$(curl -s -X GET "$BASE_URL/savings-goals/$GOAL_ID" \
  -H "Authorization: Bearer $TOKEN")

echo "Get Goal Response (Checking balance is $5000):"
echo $GET_GOAL_RESP | jq . || echo $GET_GOAL_RESP

echo ""
echo "==== 6. Add Another Contribution ($40000 to Reach Goal) ===="
CONTRIB2_PAYLOAD='{
  "amount": 40000.00,
  "notes": "Inheritance",
  "contributionDate": "2024-03-09"
}'

CONTRIB2_RESP=$(curl -s -X POST "$BASE_URL/savings-goals/$GOAL_ID/contributions" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$CONTRIB2_PAYLOAD")

echo "Contribution 2 Response:"
echo $CONTRIB2_RESP | jq . || echo $CONTRIB2_RESP

echo ""
echo "==== 7. Get Goal (Verify status = REACHED) ===="
FINAL_GOAL_RESP=$(curl -s -X GET "$BASE_URL/savings-goals/$GOAL_ID" \
  -H "Authorization: Bearer $TOKEN")

echo "Final Goal Response (Checking status is REACHED):"
echo $FINAL_GOAL_RESP | jq . || echo $FINAL_GOAL_RESP

echo ""
echo "==== DONE! ===="
