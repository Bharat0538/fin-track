#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"

echo "==== 1. Create a User ===="
REGISTER_PAYLOAD='{
  "email": "testuser@fintrack.example.com",
  "password": "Password123!",
  "firstName": "Test",
  "lastName": "User",
  "organizationName": "Test Org",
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
  "email": "testuser@fintrack.example.com",
  "password": "Password123!"
}'

LOGIN_RESP=$(curl -s -X POST "$AUTH_URL/login" \
  -H "Content-Type: application/json" \
  -d "$LOGIN_PAYLOAD")

echo "Login Response:"
TOKEN=$(echo "$LOGIN_RESP" | jq -r '.accessToken')
# Remove quotes if they exist
TOKEN="${TOKEN%\"}"
TOKEN="${TOKEN#\"}"

if [ "$TOKEN" == "null" ] || [ -z "$TOKEN" ]; then
    echo "Failed to get token"
    exit 1
fi
echo "Got Token!"

echo ""
echo "==== 3. Submit an Expense ===="
EXPENSE_PAYLOAD='{
  "amount": 150.50,
  "currency": "USD",
  "category": "TRAVEL",
  "expenseDate": "2024-03-01",
  "merchant": "Delta Airlines",
  "description": "Flight for conference",
  "receiptUrl": "https://receipts.example.com/flight-123.pdf",
  "tags": ["travel", "conference"]
}'

EXPENSE_RESP=$(curl -s -X POST "$BASE_URL/expenses" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$EXPENSE_PAYLOAD")

echo "Expense Submit Response:"
echo $EXPENSE_RESP | jq . || echo $EXPENSE_RESP

EXPENSE_ID=$(echo "$EXPENSE_RESP" | jq -r '.data.id // .id')

if [ "$EXPENSE_ID" == "null" ] || [ -z "$EXPENSE_ID" ]; then
    echo "Failed to create expense"
    exit 1
fi

echo ""
echo "==== 4. Get the Expense ===="
GET_EXPENSE_RESP=$(curl -s -X GET "$BASE_URL/expenses/$EXPENSE_ID" \
  -H "Authorization: Bearer $TOKEN")

echo "Get Expense Response:"
echo $GET_EXPENSE_RESP | jq . || echo $GET_EXPENSE_RESP

echo ""
echo "==== 5. Approve the Expense ===="
# Using a dummy approver flow for tests (approval might fail if the user is not the approver, but we default auth principal ID to 000..00 if needed)
APPROVE_PAYLOAD='{
  "action": "APPROVE",
  "comments": "Looks good"
}'

APPROVE_RESP=$(curl -s -X PATCH "$BASE_URL/expenses/$EXPENSE_ID/approve" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$APPROVE_PAYLOAD")

echo "Approve Response:"
echo $APPROVE_RESP | jq . || echo $APPROVE_RESP
