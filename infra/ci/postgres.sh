#!/usr/bin/env bash
set -euo pipefail

owner_password=$(openssl rand -hex 32)
runtime_password=$(openssl rand -hex 32)
test_jwt=$(openssl rand -base64 48)
demo_test_jwt=$(openssl rand -base64 48)
demo_jwt=$(openssl rand -base64 48)
for secret in "$owner_password" "$runtime_password" "$test_jwt" "$demo_test_jwt" "$demo_jwt"; do
  echo "::add-mask::$secret"
done

POSTGRES_PASSWORD=$owner_password docker run --detach --name cityfix-ci-pg \
  -p 127.0.0.1:5432:5432 -e POSTGRES_USER=cityfix_owner -e POSTGRES_PASSWORD \
  -e 'POSTGRES_INITDB_ARGS=--locale-provider=icu --icu-locale=und --auth-host=scram-sha-256' \
  postgres:17.12-bookworm
for attempt in {1..60}; do
  if docker exec cityfix-ci-pg pg_isready -h 127.0.0.1 -U cityfix_owner >/dev/null; then break; fi
  sleep 1
done

docker exec -i cityfix-ci-pg psql -U cityfix_owner -d postgres -v ON_ERROR_STOP=1 <<SQL
CREATE DATABASE cityfix_ci;
CREATE DATABASE cityfix_demo_ci;
COMMENT ON DATABASE cityfix_demo_ci IS 'CityFix demo sandbox only';
CREATE ROLE cityfix_demo_runtime LOGIN PASSWORD '$runtime_password';
DO \$check\$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_collation WHERE collprovider = 'i') THEN
        RAISE EXCEPTION 'ICU support is required';
    END IF;
END
\$check\$;
SQL

cat >> "$GITHUB_ENV" <<ENV
CITYFIX_TEST_DATABASE_URL=jdbc:postgresql://127.0.0.1:5432/cityfix_ci
CITYFIX_TEST_DATABASE_USERNAME=cityfix_owner
CITYFIX_TEST_DATABASE_PASSWORD=$owner_password
CITYFIX_TEST_JWT_SECRET=$test_jwt
CITYFIX_DEMO_TEST_DATABASE_URL=jdbc:postgresql://127.0.0.1:5432/cityfix_demo_ci
CITYFIX_DEMO_TEST_DATABASE_USERNAME=cityfix_owner
CITYFIX_DEMO_TEST_DATABASE_PASSWORD=$owner_password
CITYFIX_DEMO_TEST_JWT_SECRET=$demo_test_jwt
CITYFIX_CI_RUNTIME_PASSWORD=$runtime_password
CITYFIX_DEMO_JWT_SECRET=$demo_jwt
CITYFIX_COMPOSE_DB_PASSWORD=$owner_password
ENV
