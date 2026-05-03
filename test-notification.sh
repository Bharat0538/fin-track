#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"

echo "==== 1. Setup: Register & Login User ===="
REG_PAYLOAD='{"email":"notify'$(date +%s)'@test.example.com","password":"Password123!","firstName":"Notify","lastName":"Tester","organizationName":"NotifyOrg","userType":"INDIVIDUAL"}'
curl -s -X POST "$AUTH_URL/register" -H "Content-Type: application/json" -d "$REG_PAYLOAD" > /dev/null

EMAIL=$(echo $REG_PAYLOAD | jq -r '.email')
LOGIN_RESP=$(curl -s -X POST "$AUTH_URL/login" -H "Content-Type: application/json" -d '{"email":"'$EMAIL'","password":"Password123!"}')
TOKEN=$(echo "$LOGIN_RESP" | jq -r '.accessToken')
echo "Logged in as $EMAIL."

echo ""
echo "==== 2. Verify: Initial Notifications (Should be 0) ===="
curl -s -X GET "$BASE_URL/notifications" -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== 3. Action: Submit an Expense (Triggers Notification) ===="
EXPENSE_RESP=$(curl -s -X POST "$BASE_URL/expenses" -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"amount":150.00,"category":"Travel","description":"Uber to Airport","expenseDate":"'$(date +"%Y-%m-%d")'","receiptUrl":"http://example.com/receipt.jpg"}')
echo "Expense Submitted."

# Give it a tiny bit of time for the async-like event listener (though it is sync by default in Spring)
sleep 1

echo ""
echo "==== 4. Verify: Notification Received ===="
NOTIFS_RESP=$(curl -s -X GET "$BASE_URL/notifications" -H "Authorization: Bearer $TOKEN")
echo "$NOTIFS_RESP" | jq .

NOTIF_ID=$(echo "$NOTIFS_RESP" | jq -r '.data.content[0].id')

if [ "$NOTIF_ID" != "null" ]; then
    echo "PASS: Notification found with ID: $NOTIF_ID"
else
    echo "FAIL: No notification found."
    exit 1
fi

echo ""
echo "==== 5. Action: Mark Notification as Read ===="
curl -s -X PATCH "$BASE_URL/notifications/$NOTIF_ID/read" -H "Authorization: Bearer $TOKEN" | jq .

echo ""
echo "==== 6. Verify: Read Status ===="
READ_STATUS=$(curl -s -X GET "$BASE_URL/notifications?status=READ" -H "Authorization: Bearer $TOKEN" | jq -r '.data.content[0].status')

if [ "$READ_STATUS" == "READ" ]; then
    echo "PASS: Notification successfully marked as READ."
else
    echo "FAIL: Notification status is: $READ_STATUS"
    exit 1
fi

echo ""
echo "==== DONE! ===="
