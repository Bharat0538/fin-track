#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"

echo "==== 1. Register a User (Personal Tester) ===="
REGISTER_PAYLOAD='{
  "email": "personaltest@fintrack.example.com",
  "password": "Password123!",
  "firstName": "Personal",
  "lastName": "Tester",
  "organizationName": "Personal Test Org",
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
  "email": "personaltest@fintrack.example.com",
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
echo "==== 3. Create a Bank Account ===="
ACCOUNT_PAYLOAD='{
  "accountName": "Chase Checking",
  "institution": "JPMorgan Chase",
  "accountType": "CHECKING",
  "accountNumberMasked": "1234",
  "currency": "USD",
  "currentBalance": 0.00,
  "color": "#0055A5"
}'

ACCOUNT_RESP=$(curl -s -X POST "$BASE_URL/bank-accounts" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$ACCOUNT_PAYLOAD")

echo "Create Account Response:"
echo $ACCOUNT_RESP | jq . || echo $ACCOUNT_RESP

ACCOUNT_ID=$(echo "$ACCOUNT_RESP" | jq -r '.data.id')
echo "Account ID: $ACCOUNT_ID"

echo ""
echo "==== 4. Create Income Category (Salary) ===="
CAT1_PAYLOAD='{
  "name": "Salary",
  "type": "INCOME",
  "icon": "briefcase",
  "color": "#2ECC71"
}'

CAT1_RESP=$(curl -s -X POST "$BASE_URL/categories" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$CAT1_PAYLOAD")

echo "Create Income Category Response:"
echo $CAT1_RESP | jq . || echo $CAT1_RESP
CAT_SALARY_ID=$(echo "$CAT1_RESP" | jq -r '.data.id')

echo ""
echo "==== 5. Create Expense Category (Groceries) ===="
CAT2_PAYLOAD='{
  "name": "Groceries",
  "type": "EXPENSE",
  "icon": "shopping-cart",
  "color": "#E74C3C"
}'

CAT2_RESP=$(curl -s -X POST "$BASE_URL/categories" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$CAT2_PAYLOAD")

echo "Create Expense Category Response:"
echo $CAT2_RESP | jq . || echo $CAT2_RESP
CAT_GROCERIES_ID=$(echo "$CAT2_RESP" | jq -r '.data.id')

echo ""
echo "==== 6. Add Income Transaction ($5000 Salary) ===="
TXN1_PAYLOAD=$(cat <<EOF
{
  "accountId": "$ACCOUNT_ID",
  "categoryId": "$CAT_SALARY_ID",
  "amount": 5000.00,
  "currency": "USD",
  "type": "INCOME",
  "merchant": "Acme Corp",
  "description": "April Salary",
  "transactionDate": "2024-04-01",
  "isRecurring": true,
  "tags": ["salary", "job"]
}
EOF
)

TXN1_RESP=$(curl -s -X POST "$BASE_URL/transactions" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$TXN1_PAYLOAD")

echo "Income Transaction Response:"
echo $TXN1_RESP | jq . || echo $TXN1_RESP

echo ""
echo "==== 7. Add Expense Transaction ($150 Groceries) ===="
TXN2_PAYLOAD=$(cat <<EOF
{
  "accountId": "$ACCOUNT_ID",
  "categoryId": "$CAT_GROCERIES_ID",
  "amount": 150.00,
  "currency": "USD",
  "type": "EXPENSE",
  "merchant": "Whole Foods",
  "description": "Weekly groceries",
  "transactionDate": "2024-04-03",
  "isRecurring": false,
  "tags": ["food", "groceries", "weekend"]
}
EOF
)

TXN2_RESP=$(curl -s -X POST "$BASE_URL/transactions" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$TXN2_PAYLOAD")

echo "Expense Transaction Response:"
echo $TXN2_RESP | jq . || echo $TXN2_RESP

echo ""
echo "==== 8. Get Bank Account (Verify Balance = $4850) ===="
GET_ACCOUNT_RESP=$(curl -s -X GET "$BASE_URL/bank-accounts/$ACCOUNT_ID" \
  -H "Authorization: Bearer $TOKEN")

echo "Get Account Response (Checking balance is \$4850):"
echo $GET_ACCOUNT_RESP | jq . || echo $GET_ACCOUNT_RESP

echo ""
echo "==== DONE! ===="
