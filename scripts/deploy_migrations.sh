#!/usr/bin/env bash
set -euo pipefail

ENV_NAME="${NEARSEVA_ENV:-}"
PROJECT_REF="${SUPABASE_PROJECT_REF:-}"

if [[ "$ENV_NAME" != "development" && "$ENV_NAME" != "staging" && "$ENV_NAME" != "production" ]]; then
  echo "ERROR: NEARSEVA_ENV must be one of: development, staging, production"
  exit 1
fi

if [[ -z "$PROJECT_REF" ]]; then
  echo "ERROR: SUPABASE_PROJECT_REF is required for target environment (${ENV_NAME})."
  exit 1
fi

echo "Linking Supabase project ${PROJECT_REF} (${ENV_NAME})..."
supabase link --project-ref "$PROJECT_REF"

echo "Applying versioned schema, RLS, and production reference migrations..."
supabase db push

echo "Deploying server-side Edge Functions..."
supabase functions deploy resolve-session
supabase functions deploy create-booking
supabase functions deploy transition-booking
supabase functions deploy partner-onboarding
supabase functions deploy operations-action
supabase functions deploy register-fcm-token

echo "Done! Note: Production stays strictly schema + approved Shirpur reference data."
echo "For development/staging synthetic fixtures, explicitly run scripts/seed_dev_staging.sh."
