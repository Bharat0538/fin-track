#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"
CATEGORY_URL="$BASE_URL/categories"

echo "==== 1. Create a User ===="
REGISTER_PAYLOAD='{
  "email": "categorytest3@fintrack.example.com",
  "password": "Password123!",
  "firstName": "Category",
  "lastName": "Tester",
  "organizationName": "Test Category Org",
  "userType": "INDIVIDUAL"
}'

REGISTER_RESP=$(curl -s -X POST "$AUTH_URL/register" \
  -H "Content-Type: application/json" \
  -d "$REGISTER_PAYLOAD")

echo "Register Response:"
echo $REGISTER_RESP

echo ""
echo "==== 2. Login to get Token ===="
LOGIN_PAYLOAD='{
  "email": "categorytest3@fintrack.example.com",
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
echo "==== 3. Create a Custom Category ===="
CATEGORY_PAYLOAD='{
  "name": "Food & Dining",
  "type": "EXPENSE",
  "icon": "🍔",
  "color": "#FF5733",
  "displayOrder": 1
}'

CATEGORY_RESP=$(curl -s -X POST "$CATEGORY_URL" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$CATEGORY_PAYLOAD")

echo "Create Category Response:"
echo $CATEGORY_RESP | jq . || echo $CATEGORY_RESP

CATEGORY_ID=$(echo "$CATEGORY_RESP" | jq -r '.data.id // .id')

if [ "$CATEGORY_ID" == "null" ] || [ -z "$CATEGORY_ID" ]; then
    echo "Failed to create category"
    exit 1
fi

echo ""
echo "==== 4. Get System Categories ===="
GET_SYSTEM_RESP=$(curl -s -X GET "$CATEGORY_URL/system" \
  -H "Authorization: Bearer $TOKEN")

echo "Get System Categories Response:"
echo $GET_SYSTEM_RESP | jq . || echo $GET_SYSTEM_RESP

echo ""
echo "==== 5. Get My Active Categories ===="
GET_ACTIVE_RESP=$(curl -s -X GET "$CATEGORY_URL" \
  -H "Authorization: Bearer $TOKEN")

echo "Get Active Categories Response:"
echo $GET_ACTIVE_RESP | jq . || echo $GET_ACTIVE_RESP

echo ""
echo "==== 6. Update Custom Category ===="
UPDATE_PAYLOAD='{
  "name": "Restaurants & Dining",
  "type": "EXPENSE",
  "icon": "🍽️",
  "color": "#E74C3C",
  "displayOrder": 1
}'

UPDATE_RESP=$(curl -s -X PUT "$CATEGORY_URL/$CATEGORY_ID" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$UPDATE_PAYLOAD")

echo "Update Category Response:"
echo $UPDATE_RESP | jq . || echo $UPDATE_RESP

echo ""
echo "==== 7. Delete Custom Category ===="
DELETE_RESP=$(curl -s -X DELETE "$CATEGORY_URL/$CATEGORY_ID" \
  -H "Authorization: Bearer $TOKEN")

echo "Delete Category Response:"
echo $DELETE_RESP | jq . || echo $DELETE_RESP
