#!/bin/sh
set -eu

KEYCLOAK_DB_NAME="${KEYCLOAK_DB:-keycloak}"

psql -v ON_ERROR_STOP=1 \
  --username "$POSTGRES_USER" \
  --dbname "$POSTGRES_DB" \
  --set=keycloak_db="$KEYCLOAK_DB_NAME" <<'EOSQL'
SELECT 'CREATE DATABASE ' || quote_ident(:'keycloak_db')
WHERE NOT EXISTS (
  SELECT FROM pg_database WHERE datname = :'keycloak_db'
)\gexec
EOSQL
