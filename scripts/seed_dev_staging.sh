#!/usr/bin/env bash
set -euo pipefail

ENV_NAME="${NEARSEVA_ENV:-}"
DB_URL="${DATABASE_URL:-}"

if [[ "$ENV_NAME" != "development" && "$ENV_NAME" != "staging" ]]; then
  echo "ERROR: NEARSEVA_ENV must be 'development' or 'staging'. Got: '${ENV_NAME:-unset}'."
  echo "Refusing to seed production or unknown environment."
  exit 1
fi

if [[ -z "$DB_URL" ]]; then
  echo "ERROR: DATABASE_URL is required (pointing to the ${ENV_NAME} Supabase Postgres database)."
  exit 1
fi

echo "Seeding NearSeva synthetic data into ${ENV_NAME} database..."
psql "$DB_URL" -v ON_ERROR_STOP=1 -c "SET nearseva.environment = '${ENV_NAME}';" -f "supabase/seed/seed_dev_staging.sql"
echo "Seed completed for ${ENV_NAME}."
