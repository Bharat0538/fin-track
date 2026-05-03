#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"

# Date Calculations (macOS compatible)
TODAY=$(date +"%Y-%m-%d")
YESTERDAY=$(date -v-1d +"%Y-%m-%d" 2>/dev/null || date -d "1 day ago" +"%Y-%m-%d")
THIRTY_DAYS_AGO=$(date -v-30d +"%Y-%m-%d" 2>/dev/null || date -d "30 days ago" +"%Y-%m-%d")
THIRTY_ONE_DAYS_AGO=$(date -v-31d +"%Y-%m-%d" 2>/dev/null || date -d "31 days ago" +"%Y-%m-%d")

echo "==== Advanced Cashflow Testing ===="
echo "Today: $TODAY"
echo "Yesterday: $YESTERDAY"
echo "30 Days Ago: $THIRTY_DAYS_AGO"
echo "31 Days Ago: $THIRTY_ONE_DAYS_AGO"

# 1. Register and Login
echo "==== 1. Setup: Register User ===="
REG_PAYLOAD='{"email":"cashflow_adv'$(date +%s)'@test.example.com","password":"Password123!","firstName":"Adv","lastName":"Tester","organizationName":"AdvOrg","userType":"INDIVIDUAL"}'
curl -s -X POST "$AUTH_URL/register" -H "Content-Type: application/json" -d "$REG_PAYLOAD" > /dev/null

EMAIL=$(echo $REG_PAYLOAD | jq -r '.email')
LOGIN_RESP=$(curl -s -X POST "$AUTH_URL/login" -H "Content-Type: application/json" -d '{"email":"'$EMAIL'","password":"Password123!"}')
TOKEN=$(echo "$LOGIN_RESP" | jq -r '.accessToken')
echo "Logged in as $EMAIL."

# 2. Create Sample Data for Edge Cases
echo "==== 2. Creating Edge Case Data ===="

# Case A: Today - Multiple Personal Transactions (Income + Expense)
echo "Adding Income ($1000) and Expense ($200) for TODAY..."
curl -s -X POST "$BASE_URL/transactions" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"amount":1000.00,"type":"INCOME","description":"Bonus","transactionDate":"'$TODAY'"}' > /dev/null
curl -s -X POST "$BASE_URL/transactions" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"amount":200.00,"type":"EXPENSE","description":"Dinner","transactionDate":"'$TODAY'"}' > /dev/null

# Case B: Yesterday - Mixed Personal and Business Expenses
echo "Adding Personal Expense ($30) and Business Expense ($70) for YESTERDAY..."
curl -s -X POST "$BASE_URL/transactions" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"amount":30.00,"type":"EXPENSE","description":"App store","transactionDate":"'$YESTERDAY'"}' > /dev/null
curl -s -X POST "$BASE_URL/expenses" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"amount":70.00,"category":"Travel","description":"Uber","expenseDate":"'$YESTERDAY'","receiptUrl":"http://example.com/receipt.jpg"}' > /dev/null

# Case C: 30 Days Ago - Boundary Case (Should be Included)
echo "Adding Expense ($50) for 30 DAYS AGO ($THIRTY_DAYS_AGO)..."
curl -s -X POST "$BASE_URL/transactions" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"amount":50.00,"type":"EXPENSE","description":"Hardware","transactionDate":"'$THIRTY_DAYS_AGO'"}' > /dev/null

# Case D: 31 Days Ago - Boundary Case (Should be EXCLUDED)
echo "Adding Income ($5000) for 31 DAYS AGO ($THIRTY_ONE_DAYS_AGO) - Expecting Omision..."
curl -s -X POST "$BASE_URL/transactions" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"amount":5000.00,"type":"INCOME","description":"Old Grant","transactionDate":"'$THIRTY_ONE_DAYS_AGO'"}' > /dev/null

echo ""
echo "==== 3. Verifying Advanced Cashflow Trends ===="
CASHFLOW_RESP=$(curl -s -X GET "$BASE_URL/cashflow/trends" -H "Authorization: Bearer $TOKEN")
echo "$CASHFLOW_RESP" | jq .

# 4. Assertions
echo ""
echo "==== 4. Running Assertions ===="

# Check if 31 days ago is present (it shouldn't be)
HAS_OLD_DATE=$(echo "$CASHFLOW_RESP" | jq -r '.data.monthlyTrends[] | select(.date == "'$THIRTY_ONE_DAYS_AGO'") | .date')
if [ -n "$HAS_OLD_DATE" ]; then
  echo "FAIL: $THIRTY_ONE_DAYS_AGO should be EXCLUDED."
else
  echo "PASS: $THIRTY_ONE_DAYS_AGO is correctly excluded."
fi

# Check if 30 days ago is present
HAS_BOUNDARY_DATE=$(echo "$CASHFLOW_RESP" | jq -r '.data.monthlyTrends[] | select(.date == "'$THIRTY_DAYS_AGO'") | .date')
if [ -n "$HAS_BOUNDARY_DATE" ]; then
  echo "PASS: $THIRTY_DAYS_AGO is correctly included."
else
  echo "FAIL: $THIRTY_DAYS_AGO should be INCLUDED."
fi

# Check Today's aggregation
TODAY_INCOME=$(echo "$CASHFLOW_RESP" | jq -r '.data.monthlyTrends[] | select(.date == "'$TODAY'") | .income')
TODAY_EXPENSE=$(echo "$CASHFLOW_RESP" | jq -r '.data.monthlyTrends[] | select(.date == "'$TODAY'") | .expenses')

if [[ $(echo "$TODAY_INCOME" | jq 'tonumber == 1000') == "true" ]] && [[ $(echo "$TODAY_EXPENSE" | jq 'tonumber == 200') == "true" ]]; then
  echo "PASS: Today's aggregation ($TODAY_INCOME vs $TODAY_EXPENSE) is correct."
else
  echo "FAIL: Today's aggregation is wrong. Got Income: $TODAY_INCOME, Expense: $TODAY_EXPENSE."
fi

# Check Yesterday's aggregation (Mixed Personal/Business: 30 + 70 = 100)
YEST_EXPENSE=$(echo "$CASHFLOW_RESP" | jq -r '.data.monthlyTrends[] | select(.date == "'$YESTERDAY'") | .expenses')
if [[ $(echo "$YEST_EXPENSE" | jq 'tonumber == 100') == "true" ]]; then
  echo "PASS: Yesterday's mixed expense aggregation ($YEST_EXPENSE) is correct."
else
  echo "FAIL: Yesterday's aggregation is wrong. Got Expense: $YEST_EXPENSE (Expected 100)."
fi

# Check Totals
ACTUAL_INFLOW=$(echo "$CASHFLOW_RESP" | jq -r '.data.totalInflow')
ACTUAL_OUTFLOW=$(echo "$CASHFLOW_RESP" | jq -r '.data.totalOutflow')

EXPECTED_INFLOW=1000
EXPECTED_OUTFLOW=350

if [[ $(echo "$ACTUAL_INFLOW" | jq 'tonumber == '$EXPECTED_INFLOW) == "true" ]] && [[ $(echo "$ACTUAL_OUTFLOW" | jq 'tonumber == '$EXPECTED_OUTFLOW) == "true" ]]; then
  echo "PASS: Grand totals are correct ($ACTUAL_INFLOW / $ACTUAL_OUTFLOW)."
else
  echo "FAIL: Grand totals mismatch. Got Inflow: $ACTUAL_INFLOW (Exp: $EXPECTED_INFLOW), Outflow: $ACTUAL_OUTFLOW (Exp: $EXPECTED_OUTFLOW)."
fi

echo ""
echo "==== ADVANCED TESTING COMPLETE ===="
