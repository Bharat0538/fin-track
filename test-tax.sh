#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"

echo "==== 1. Setup: Register User (Tax Tester) ===="
REG_PAYLOAD='{"email":"tax@test.example.com","password":"Password123!","firstName":"Tax","lastName":"Tester","organizationName":"TaxTestOrg","userType":"INDIVIDUAL"}'
curl -s -X POST "$AUTH_URL/register" -H "Content-Type: application/json" -d "$REG_PAYLOAD" > /dev/null

echo "==== 2. Login User ===="
LOGIN_RESP=$(curl -s -X POST "$AUTH_URL/login" -H "Content-Type: application/json" -d '{"email":"tax@test.example.com","password":"Password123!"}')
TOKEN=$(echo "$LOGIN_RESP" | jq -r '.accessToken')
echo "Token obtained."

echo ""
echo "==== 3. Create Tax Year (2024) ===="
YEAR_PAYLOAD='{"year": 2024, "country": "US", "filingStatus": "SINGLE", "notes": "Tax filing for 2024"}'
YEAR_RESP=$(curl -s -X POST "$BASE_URL/tax-years" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$YEAR_PAYLOAD")

echo "Tax Year Created:"
echo "$YEAR_RESP" | jq .
TAX_YEAR_ID=$(echo "$YEAR_RESP" | jq -r '.data.id')

echo ""
echo "==== 4. Add Deduction (Home Office - $1200) ===="
DED_PAYLOAD='{
  "category": "Home Office",
  "subCategory": "Equipment",
  "amount": 1200.00,
  "description": "New desk and chair for work from home",
  "deductionDate": "2024-03-15"
}'
curl -s -X POST "$BASE_URL/tax-years/$TAX_YEAR_ID/deductions" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$DED_PAYLOAD" | jq .

echo ""
echo "==== 5. Get Deductions for 2024 ===="
curl -s -X GET "$BASE_URL/tax-years/$TAX_YEAR_ID/deductions" \
  -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== 6. Update Tax Year Status (TO FILING_READY) ===="
curl -s -X PATCH "$BASE_URL/tax-years/$TAX_YEAR_ID/status?status=FILING_READY" \
  -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== DONE! ===="
