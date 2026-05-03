#!/bin/bash

# Configuration
API_URL="http://localhost:8080/api/v1"
ADMIN_EMAIL="phase4v2@fintrack.com"
ADMIN_PASSWORD="SecurePassw0rd!"

echo "================================================="
echo "       FinTrack Phase 4 Verification             "
echo "================================================="

# 1. Login to get token
echo -e "\n1. Authenticating as Test User..."
LOGIN_RES=$(curl -s -X POST "$API_URL/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"$ADMIN_EMAIL\",\"password\":\"$ADMIN_PASSWORD\"}")
TOKEN=$(echo "$LOGIN_RES" | grep -o '"accessToken":"[^"]*' | cut -d'"' -f4)

if [ -z "$TOKEN" ]; then
    echo "ERROR: Failed to authenticate. Is the application running?"
    exit 1
fi
echo "SUCCESS: Retrieved JWT Token"

# 2. Test Notification Preferences API
echo -e "\n2. Testing Notification Preferences API..."
PREF_RES=$(curl -s -X GET "$API_URL/notifications/preferences" \
  -H "Authorization: Bearer $TOKEN")
echo "Preferences GET Response:"
echo "$PREF_RES" | json_pp 2>/dev/null || echo "$PREF_RES"

if [[ "$PREF_RES" == *"budgetAlertEmail"* ]]; then
    echo "SUCCESS: Fetched preferences."
else
    echo "FAILED: Could not fetch preferences."
fi

# 3. Test Budget Drift API (requires an existing budget ID)
echo -e "\n3. Testing Budget Drift API..."
# First get a budget
BUDGETS_RES=$(curl -s -X GET "$API_URL/budgets?size=1" \
  -H "Authorization: Bearer $TOKEN")
BUDGET_ID=$(echo "$BUDGETS_RES" | grep -o '"id":"[^"]*' | head -1 | cut -d'"' -f4)

if [ -n "$BUDGET_ID" ]; then
    DRIFT_RES=$(curl -s -X GET "$API_URL/analytics/budgets/$BUDGET_ID/drift" \
      -H "Authorization: Bearer $TOKEN")
    echo "Budget Drift GET Response for Budget $BUDGET_ID:"
    echo "$DRIFT_RES" | json_pp 2>/dev/null || echo "$DRIFT_RES"
    
    if [[ "$DRIFT_RES" == *"dataPoints"* ]]; then
        echo "SUCCESS: Fetched budget drift data."
    else
        echo "WARNING: Check drift response format."
    fi
else
    echo "WARNING: No existing budget found to test drift API. Create a budget first."
fi

# 4. Test Recurring Spend Detection API
echo -e "\n4. Testing Recurring Spend Detection API..."
RECURRING_RES=$(curl -s -X GET "$API_URL/analytics/recurring/detected?minConfidence=40.0" \
  -H "Authorization: Bearer $TOKEN")
echo "Recurring Detected GET Response:"
echo "$RECURRING_RES" | json_pp 2>/dev/null || echo "$RECURRING_RES"

if [[ "$RECURRING_RES" == *"success"* ]]; then
    echo "SUCCESS: Fetched recurring spend detection."
else
    echo "FAILED: Could not fetch recurring detection."
fi

echo -e "\n================================================="
echo "       Phase 4 Verification Complete             "
echo "================================================="
