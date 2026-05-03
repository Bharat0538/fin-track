#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"

# Use current month/year for dates to fall within "last 30 days"
CURRENT_DATE=$(date +"%Y-%m-%d")
DATE_1=$(date -v-3d +"%Y-%m-%d" 2>/dev/null || date -d "3 days ago" +"%Y-%m-%d")
DATE_2=$(date -v-5d +"%Y-%m-%d" 2>/dev/null || date -d "5 days ago" +"%Y-%m-%d")

echo "==== 1. Setup: Register User (Report Tester) ===="
REG_PAYLOAD='{"email":"report'$(date +%s)'@test.example.com","password":"Password123!","firstName":"Report","lastName":"Tester","organizationName":"ReportTestOrg","userType":"INDIVIDUAL"}'
curl -s -X POST "$AUTH_URL/register" -H "Content-Type: application/json" -d "$REG_PAYLOAD" > /dev/null

echo "==== 2. Login User ===="
EMAIL=$(echo $REG_PAYLOAD | jq -r '.email')
LOGIN_RESP=$(curl -s -X POST "$AUTH_URL/login" -H "Content-Type: application/json" -d '{"email":"'$EMAIL'","password":"Password123!"}')
TOKEN=$(echo "$LOGIN_RESP" | jq -r '.accessToken')
echo "Token obtained for $EMAIL."

echo ""
echo "==== 3. Prepare Categories ===="
echo "Creating Category 'Food'..."
CAT_RESP=$(curl -s -X POST "$BASE_URL/categories" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"name":"Food","type":"EXPENSE","icon":"fastfood","color":"#FF5733"}')
FOOD_CAT_ID=$(echo "$CAT_RESP" | jq -r '.data.id')
echo "Food Category ID: $FOOD_CAT_ID"

echo ""
echo "==== 4. Create Sample Data ===="

# 4a. Add Bank Account
echo "Adding Bank Account..."
curl -s -X POST "$BASE_URL/bank-accounts" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"accountName":"Main Checkings","accountType":"CHECKING","currency":"USD","currentBalance":5000.00}' | jq .

# 4b. Add Income Transaction
echo "Adding Income ($DATE_1)..."
curl -s -X POST "$BASE_URL/transactions" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"amount":3000.00,"type":"INCOME","description":"Salary","transactionDate":"'$DATE_1'"}' | jq .

# 4c. Add Personal Expense
echo "Adding Personal Expense ($DATE_2) with Category..."
curl -s -X POST "$BASE_URL/transactions" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"amount":150.00,"type":"EXPENSE","description":"Grocery","categoryId":"'$FOOD_CAT_ID'","transactionDate":"'$DATE_2'"}' | jq .

# 4d. Add Business Expense
echo "Adding Business Expense ($DATE_2)..."
curl -s -X POST "$BASE_URL/expenses" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"amount":20.00,"category":"Software","description":"Cloud Services","expenseDate":"'$DATE_2'"}' | jq .

# 4e. Add Savings Goal
echo "Adding Savings Goal..."
curl -s -X POST "$BASE_URL/savings-goals" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"name":"Rainy Day Fund","targetAmount":10000.00,"currentAmount":2000.00,"targetDate":"2026-12-31"}' | jq .

echo ""
echo "==== 5. Audit: List Business Expenses ===="
curl -s -X GET "$BASE_URL/expenses" -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== 6. Verify Financial Summary ===="
curl -s -X GET "$BASE_URL/reports/summary" \
  -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== 7. Verify Spending Breakdown ===="
curl -s -X GET "$BASE_URL/reports/spending" \
  -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== 8. Verify Cashflow Report ===="
curl -s -X GET "$BASE_URL/cashflow/trends" \
  -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== DONE! ===="
