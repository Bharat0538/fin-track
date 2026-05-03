#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"

echo "==== 1. Setup: Register User A (Admin) ===="
REG_A='{"email":"admin@split.test","password":"Password123!","firstName":"Admin","lastName":"User","organizationName":"SplitTest","userType":"INDIVIDUAL"}'
curl -s -X POST "$AUTH_URL/register" -H "Content-Type: application/json" -d "$REG_A" > /dev/null

echo "==== 2. Login User A ===="
TOKEN_A=$(curl -s -X POST "$AUTH_URL/login" -H "Content-Type: application/json" -d '{"email":"admin@split.test","password":"Password123!"}' | jq -r '.accessToken')
echo "User A Token obtained."

echo "==== 3. Setup: Register User B (Member) ===="
REG_B='{"email":"member@split.test","password":"Password123!","firstName":"Member","lastName":"User","organizationName":"SplitTest","userType":"INDIVIDUAL"}'
curl -s -X POST "$AUTH_URL/register" -H "Content-Type: application/json" -d "$REG_B" > /dev/null

echo "==== 4. Login User B ===="
LOGIN_B=$(curl -s -X POST "$AUTH_URL/login" -H "Content-Type: application/json" -d '{"email":"member@split.test","password":"Password123!"}')
TOKEN_B=$(echo "$LOGIN_B" | jq -r '.accessToken')
USER_B_ID=$(echo "$LOGIN_B" | jq -r '.user.id')
echo "User B Token & ID obtained."

echo ""
echo "==== 5. User A Creates Group (Flatmates) ===="
GROUP_RESP=$(curl -s -X POST "$BASE_URL/groups" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN_A" \
  -d '{"name": "Flatmates", "description": "Shared apartment expenses", "currency": "USD"}')
INVITE_CODE=$(echo "$GROUP_RESP" | jq -r '.data.inviteCode')
GROUP_ID=$(echo "$GROUP_RESP" | jq -r '.data.id')
echo "Group Created. ID: $GROUP_ID, Invite Code: $INVITE_CODE"

echo ""
echo "==== 6. User B Joins Group ===="
curl -s -X POST "$BASE_URL/groups/join?inviteCode=$INVITE_CODE" \
  -H "Authorization: Bearer $TOKEN_B" | jq .

echo ""
echo "==== 7. User A Logs $120 Dinner Expense (Equal Split) ===="
TX_PAYLOAD='{
  "amount": 120.00,
  "description": "Pizza Night",
  "expenseDate": "2024-03-08",
  "splitType": "EQUAL"
}'
curl -s -X POST "$BASE_URL/groups/$GROUP_ID/expenses" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN_A" \
  -d "$TX_PAYLOAD" | jq .

echo ""
echo "==== 8. User B Checks Debt Summary ===="
SUMMARY_B=$(curl -s -X GET "$BASE_URL/groups/$GROUP_ID/debt-summary" \
  -H "Authorization: Bearer $TOKEN_B")
echo "User B Debt Summary:"
echo "$SUMMARY_B" | jq .
NET_B=$(echo "$SUMMARY_B" | jq -r '.data.netBalance')
echo "Net Balance for B: $NET_B (Should be -60.00)"

echo ""
echo "==== 9. User B Settles $60.00 with User A ===="
SETTLE_PAYLOAD=$(cat <<EOF
{
  "toUser": "$(echo $GROUP_RESP | jq -r '.data.createdBy')",
  "amount": 60.00,
  "notes": "Paying back for pizza"
}
EOF
)
curl -s -X POST "$BASE_URL/groups/$GROUP_ID/settle" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN_B" \
  -d "$SETTLE_PAYLOAD" | jq .

echo ""
echo "==== 10. Verify Final Debt Summary for B (Should be 0.00) ===="
curl -s -X GET "$BASE_URL/groups/$GROUP_ID/debt-summary" \
  -H "Authorization: Bearer $TOKEN_B" | jq .

echo ""
echo "==== DONE! ===="
