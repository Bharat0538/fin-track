#!/bin/bash

# Configuration
BASE_URL="http://localhost:8080/api/v1"
AUTH_URL="$BASE_URL/auth"

echo "==== 1. Register a User ===="
REGISTER_PAYLOAD='{
  "email": "invoicetest@fintrack.example.com",
  "password": "Password123!",
  "firstName": "Invoice",
  "lastName": "Tester",
  "organizationName": "Invoice Test Org",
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
  "email": "invoicetest@fintrack.example.com",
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
echo "==== 3. Create a Vendor ===="
VENDOR_PAYLOAD='{
  "name": "Acme Supplies Inc.",
  "email": "billing@acme.com",
  "phone": "+1-555-0100",
  "address": "{\"street\": \"123 Main St\", \"city\": \"Austin\", \"state\": \"TX\", \"zip\": \"78701\"}",
  "taxId": "TX-12345",
  "paymentTerms": 30,
  "bankDetails": "{\"bankName\": \"Chase\", \"accountNumber\": \"****1234\", \"routingNumber\": \"021000021\"}"
}'

VENDOR_RESP=$(curl -s -X POST "$BASE_URL/vendors" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$VENDOR_PAYLOAD")

echo "Vendor Create Response:"
echo $VENDOR_RESP | jq . || echo $VENDOR_RESP

VENDOR_ID=$(echo "$VENDOR_RESP" | jq -r '.data.id')
if [ "$VENDOR_ID" == "null" ] || [ -z "$VENDOR_ID" ]; then
    echo "Failed to create vendor"
    exit 1
fi
echo "Vendor ID: $VENDOR_ID"

echo ""
echo "==== 4. Create a Purchase Order ===="
PO_PAYLOAD=$(cat <<EOF
{
  "vendorId": "$VENDOR_ID",
  "poNumber": "PO-2024-001",
  "totalAmount": 5000.00,
  "currency": "USD",
  "issueDate": "2024-03-01",
  "expiryDate": "2024-06-01",
  "description": "Office supplies for Q2",
  "lineItems": "[{\"item\": \"Paper\", \"qty\": 100, \"unitPrice\": 25.00}, {\"item\": \"Ink\", \"qty\": 50, \"unitPrice\": 50.00}]"
}
EOF
)

PO_RESP=$(curl -s -X POST "$BASE_URL/purchase-orders" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$PO_PAYLOAD")

echo "PO Create Response:"
echo $PO_RESP | jq . || echo $PO_RESP

PO_ID=$(echo "$PO_RESP" | jq -r '.data.id')
if [ "$PO_ID" == "null" ] || [ -z "$PO_ID" ]; then
    echo "Failed to create purchase order"
    exit 1
fi

echo ""
echo "==== 5. Create an Invoice linked to the PO ===="
INV_PAYLOAD=$(cat <<EOF
{
  "vendorId": "$VENDOR_ID",
  "poId": "$PO_ID",
  "invoiceNumber": "INV-2024-001",
  "amount": 4500.00,
  "taxAmount": 405.00,
  "totalAmount": 4905.00,
  "currency": "USD",
  "invoiceDate": "2024-03-15",
  "dueDate": "2024-04-15",
  "documentUrl": "https://docs.example.com/inv-001.pdf",
  "lineItems": [{"description": "Paper", "quantity": 100, "unitPrice": 25.00}, {"description": "Ink", "quantity": 40, "unitPrice": 50.00}],
  "notes": "Partial delivery — 10 ink units backordered"
}
EOF
)

INV_RESP=$(curl -s -X POST "$BASE_URL/invoices" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "$INV_PAYLOAD")

echo "Invoice Create Response:"
echo $INV_RESP | jq . || echo $INV_RESP

INV_ID=$(echo "$INV_RESP" | jq -r '.data.id')
if [ "$INV_ID" == "null" ] || [ -z "$INV_ID" ]; then
    echo "Failed to create invoice"
    exit 1
fi

echo ""
echo "==== 6. Approve the Invoice ===="
APPROVE_RESP=$(curl -s -X PATCH "$BASE_URL/invoices/$INV_ID/status" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"status": "APPROVED"}')

echo "Approve Response:"
echo $APPROVE_RESP | jq . || echo $APPROVE_RESP

echo ""
echo "==== 7. Mark Invoice as Paid ===="
PAID_RESP=$(curl -s -X PATCH "$BASE_URL/invoices/$INV_ID/status" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"status": "PAID"}')

echo "Paid Response:"
echo $PAID_RESP | jq . || echo $PAID_RESP

echo ""
echo "==== 8. Get the Invoice (Final State) ===="
GET_RESP=$(curl -s -X GET "$BASE_URL/invoices/$INV_ID" \
  -H "Authorization: Bearer $TOKEN")

echo "Final Invoice State:"
echo $GET_RESP | jq . || echo $GET_RESP

echo ""
echo "==== DONE! ===="
