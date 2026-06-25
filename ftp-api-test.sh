#!/bin/bash

# FTP API Test Script
# Tests the FTP connection endpoints with dlptest.com test credentials
# Usage: bash ftp-api-test.sh

set -e

API_BASE_URL="${API_BASE_URL:-http://localhost:8081}"
ONBOARDING_ID="ONB-0001"
FTP_HOST="ftp.dlptest.com"
FTP_USER="dlpuser"
FTP_PASS="rNrKYTX9g7z3RgJRmxWuGHbeu"

echo "════════════════════════════════════════════════════════════════"
echo "FTP API Test Suite"
echo "════════════════════════════════════════════════════════════════"
echo "API Base URL: $API_BASE_URL"
echo "Test Onboarding ID: $ONBOARDING_ID"
echo "FTP Server: $FTP_HOST"
echo "FTP User: $FTP_USER"
echo "════════════════════════════════════════════════════════════════"
echo ""

# Color codes for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

print_section() {
  echo -e "${BLUE}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
  echo -e "${BLUE}$1${NC}"
  echo -e "${BLUE}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
}

print_success() {
  echo -e "${GREEN}✓ $1${NC}"
}

print_error() {
  echo -e "${RED}✗ $1${NC}"
}

print_info() {
  echo -e "${YELLOW}ℹ $1${NC}"
}

# Test 1: Add FTP Connection
print_section "Test 1: Add FTP Connection"
echo "Endpoint: POST /api/v1/onboardings/ftp/add"
echo ""

FTP_ADD_RESPONSE=$(curl -s -X POST "$API_BASE_URL/api/v1/onboardings/ftp/add" \
  -H "Content-Type: application/json" \
  -d "{
    \"onboardingId\": \"$ONBOARDING_ID\",
    \"host\": \"$FTP_HOST\",
    \"port\": 21,
    \"protocol\": \"FTP\",
    \"username\": \"$FTP_USER\",
    \"password\": \"$FTP_PASS\",
    \"privateKey\": null,
    \"sslConfig\": null,
    \"connectionTimeout\": 30
  }")

echo "Response:"
echo "$FTP_ADD_RESPONSE" | jq '.'

if echo "$FTP_ADD_RESPONSE" | jq -e '.success == true' > /dev/null 2>&1; then
  print_success "FTP connection added successfully"
  CONNECTION_ID=$(echo "$FTP_ADD_RESPONSE" | jq -r '.data.connectionId')
  echo "Connection ID: $CONNECTION_ID"
else
  print_error "Failed to add FTP connection"
  echo "$FTP_ADD_RESPONSE" | jq '.error'
fi

echo ""

# Test 2: Test Stored FTP Connection
print_section "Test 2: Test Stored FTP Connection"
echo "Endpoint: POST /api/v1/onboardings/{id}/ftp/test"
echo "Onboarding ID: $ONBOARDING_ID"
echo ""

FTP_TEST_RESPONSE=$(curl -s -X POST "$API_BASE_URL/api/v1/onboardings/$ONBOARDING_ID/ftp/test" \
  -H "Content-Type: application/json")

echo "Response:"
echo "$FTP_TEST_RESPONSE" | jq '.'

if echo "$FTP_TEST_RESPONSE" | jq -e '.success == true' > /dev/null 2>&1; then
  print_success "FTP connection test successful"
  STATUS=$(echo "$FTP_TEST_RESPONSE" | jq -r '.data.connectionStatus')
  echo "Connection Status: $STATUS"
else
  print_error "FTP connection test failed"
  echo "$FTP_TEST_RESPONSE" | jq '.error'
fi

echo ""

# Test 3: Direct FTP Test (without storing)
print_section "Test 3: Direct FTP Test (without storing)"
echo "Endpoint: POST /api/v1/onboardings/ftp/test"
echo ""

FTP_DIRECT_TEST=$(curl -s -X POST "$API_BASE_URL/api/v1/onboardings/ftp/test" \
  -H "Content-Type: application/json" \
  -d "{
    \"host\": \"$FTP_HOST\",
    \"port\": 21,
    \"protocol\": \"FTP\",
    \"username\": \"$FTP_USER\",
    \"password\": \"$FTP_PASS\",
    \"folderPath\": \"/\"
  }")

echo "Response:"
echo "$FTP_DIRECT_TEST" | jq '.'

if echo "$FTP_DIRECT_TEST" | jq -e '.success == true' > /dev/null 2>&1; then
  print_success "Direct FTP test successful"
else
  print_error "Direct FTP test failed"
fi

echo ""

# Test 4: Update FTP Connection
print_section "Test 4: Update FTP Connection"
echo "Endpoint: PUT /api/v1/onboardings/ftp/update"
echo ""

FTP_UPDATE_RESPONSE=$(curl -s -X PUT "$API_BASE_URL/api/v1/onboardings/ftp/update" \
  -H "Content-Type: application/json" \
  -d "{
    \"onboardingId\": \"$ONBOARDING_ID\",
    \"host\": \"$FTP_HOST\",
    \"port\": 21,
    \"protocol\": \"FTP\",
    \"username\": \"$FTP_USER\",
    \"password\": \"$FTP_PASS\",
    \"privateKey\": null,
    \"sslConfig\": null,
    \"connectionTimeout\": 60
  }")

echo "Response:"
echo "$FTP_UPDATE_RESPONSE" | jq '.'

if echo "$FTP_UPDATE_RESPONSE" | jq -e '.success == true' > /dev/null 2>&1; then
  print_success "FTP connection updated successfully"
else
  print_error "Failed to update FTP connection"
fi

echo ""

# Summary
print_section "Test Summary"
print_info "All FTP endpoint tests completed!"
echo ""
echo "Test FTP Server Details:"
echo "  Host: ftp.dlptest.com"
echo "  User: dlpuser"
echo "  Pass: rNrKYTX9g7z3RgJRmxWuGHbeu"
echo "  Note: Files are deleted after 10 minutes"
echo ""
echo "FileZilla Profile:"
echo "  https://dlptest.com/DLP_Test_FTP_FileZilla.xml"
echo ""
print_success "Test script completed"
echo ""

