#!/usr/bin/env bash
set -euo pipefail

echo "Running NearSeva release hygiene checks..."

# 1. Prohibited broad permissions in AndroidManifest.xml
PROHIBITED_PERMS=(
  "READ_SMS"
  "RECEIVE_SMS"
  "READ_CONTACTS"
  "READ_EXTERNAL_STORAGE"
  "WRITE_EXTERNAL_STORAGE"
  "READ_MEDIA_IMAGES"
  "READ_MEDIA_VIDEO"
  "ACCESS_BACKGROUND_LOCATION"
  "ACCESS_FINE_LOCATION"
)
for perm in "${PROHIBITED_PERMS[@]}"; do
  if grep -q "$perm" app/src/main/AndroidManifest.xml; then
    echo "FAIL: Prohibited permission $perm found in AndroidManifest.xml"
    exit 1
  fi
done

# 2. Ensure no hardcoded Supabase service_role key, staging URLs, OTP bypasses, or synthetic fixtures in app/src/main
if grep -rnE "service_role|eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9|123456.*bypass|seed_dev_staging|nearseva\.test" app/src/main; then
  echo "FAIL: Forbidden secret, test credential, OTP bypass, or synthetic fixture detected in app/src/main!"
  exit 1
fi

# 3. Ensure no seed scripts are bundled in Android assets
if find app/src/main -name "*seed*" -o -name "*fixture*" | grep -q .; then
  echo "FAIL: Seed/fixture file found inside app/src/main!"
  exit 1
fi

echo "PASS: Release hygiene checks succeeded."
