#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"
ORG_URL="$BASE_URL/users/organization"
DEPT_URL="$BASE_URL/departments"
BUDGET_URL="$BASE_URL/budgets"
CAT_URL="$BASE_URL/categories/system"

echo "==== 1. Register an Organization User ===="
REGISTER_RESP=$(curl -s -X POST "$AUTH_URL/register" \
  -H "Content-Type: application/json" \
  -d '{
    "email": "org2_phase3@example.com",
    "password": "Password123!",
    "firstName": "Phase3",
    "lastName": "Admin",
    "accountType": "ORGANIZATION",
    "organizationName": "Phase 3 Test Org",
    "billingEmail": "billing@example.com"
  }')

echo "$REGISTER_RESP"
USER_ID=$(echo "$REGISTER_RESP" | grep -o '"id":"[^"]*' | cut -d'"' -f4)

echo -e "\n==== 2. Login to get Token ===="
LOGIN_RESP=$(curl -s -X POST "$AUTH_URL/login" \
  -H "Content-Type: application/json" \
  -d '{
    "email": "org2_phase3@example.com",
    "password": "Password123!"
  }')

TOKEN=$(echo "$LOGIN_RESP" | jq -r '.accessToken')
if [ -z "$TOKEN" ]; then
    echo "Login failed. Exiting."
    exit 1
fi
echo "Token received."

echo -e "\n==== 3. Fetch System Categories to Get an ID ===="
CAT_RESP=$(curl -s -X GET "$CAT_URL" \
  -H "Authorization: Bearer $TOKEN")
CATEGORY_ID=$(echo "$CAT_RESP" | grep -o '"id":"[^"]*' | head -n 1 | cut -d'"' -f4)
CATEGORY_NAME=$(echo "$CAT_RESP" | grep -o '"name":"[^"]*' | head -n 1 | cut -d'"' -f4)
echo "Got Category: $CATEGORY_NAME ($CATEGORY_ID)"

echo -e "\n==== 4. Create a Department ===="
DEPT_RESP=$(curl -s -X POST "$DEPT_URL" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Engineering"
  }')
echo "$DEPT_RESP"
DEPT_ID=$(echo "$DEPT_RESP" | grep -o '"id":"[^"]*' | cut -d'"' -f4)

echo -e "\n==== 5. Create a Budget linking Department and Category ===="
BUDGET_RESP=$(curl -s -X POST "$BUDGET_URL" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Q3 Engineering Budget",
    "periodType": "QUARTERLY",
    "startDate": "2026-07-01",
    "endDate": "2026-09-30",
    "totalAmount": 50000.00,
    "currency": "USD",
    "departmentId": "'"$DEPT_ID"'",
    "lineItems": [
      {
        "categoryId": "'"$CATEGORY_ID"'",
        "category": "'"$CATEGORY_NAME"'",
        "plannedAmount": 25000.00,
        "alertThresholdPct": 80.0
      }
    ]
  }')
echo "$BUDGET_RESP"

echo -e "\n==== 6. Verify Budget Fetch contains Department and Category ID ===="
BUDGET_ID=$(echo "$BUDGET_RESP" | grep -o '"id":"[^"]*' | cut -d'"' -f4)
curl -s -X GET "$BUDGET_URL/$BUDGET_ID" \
  -H "Authorization: Bearer $TOKEN" | jq .
