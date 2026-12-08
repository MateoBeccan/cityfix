#!/usr/bin/env bash
set -euo pipefail

cleanup() {
  if [[ -n ${preview_pid:-} ]]; then kill "$preview_pid" 2>/dev/null || true; fi
  docker stop cityfix-ci-app >/dev/null 2>&1 || true
}
trap cleanup EXIT

export CITYFIX_DEMO_DATABASE_USERNAME=$CITYFIX_DEMO_TEST_DATABASE_USERNAME
export CITYFIX_DEMO_DATABASE_PASSWORD=$CITYFIX_DEMO_TEST_DATABASE_PASSWORD
export CITYFIX_DEMO_DATABASE_URL=$CITYFIX_TEST_DATABASE_URL
db_env=(-e CITYFIX_DEMO_DATABASE_URL -e CITYFIX_DEMO_DATABASE_USERNAME -e CITYFIX_DEMO_DATABASE_PASSWORD)
if docker run --rm --network host "${db_env[@]}" cityfix:ci --migrate-demo; then
  echo 'The migration accepted a conventional database.' >&2
  exit 1
fi
test "$(docker exec cityfix-ci-pg psql -U cityfix_owner -d cityfix_ci -Atc \
  "SELECT to_regnamespace('cityfix_demo') IS NULL")" = t
export CITYFIX_DEMO_DATABASE_URL=$CITYFIX_DEMO_TEST_DATABASE_URL
docker run --rm --network host "${db_env[@]}" cityfix:ci --migrate-demo
docker exec -i cityfix-ci-pg psql -U cityfix_owner -d cityfix_demo_ci -v ON_ERROR_STOP=1 \
  < infra/postgres/grant-demo-runtime.sql
export CITYFIX_DEMO_DATABASE_USERNAME=cityfix_demo_runtime
export CITYFIX_DEMO_DATABASE_PASSWORD=$CITYFIX_CI_RUNTIME_PASSWORD

start_backend() {
  docker run --detach --rm --name cityfix-ci-app --network host "${db_env[@]}" \
    -e "PORT=$1" -e "SPRING_PROFILES_ACTIVE=$2" -e "CITYFIX_DEMO_CREATION_ENABLED=$3" \
    -e "CITYFIX_CORS_ALLOWED_ORIGINS=$4" -e CITYFIX_DEMO_JWT_SECRET \
    -e CITYFIX_DEMO_ENABLED=true -e CITYFIX_DEMO_MIGRATE_ON_STARTUP=false \
    -e CITYFIX_DEMO_TOKEN_TTL=15s -e CITYFIX_DEMO_SESSION_TTL=45s \
    -e CITYFIX_DEMO_CLEANUP_INTERVAL=2s cityfix:ci
  for attempt in {1..90}; do
    if curl -fsS --max-time 5 "http://localhost:$1/actuator/health/readiness" > /dev/null; then return; fi
    sleep 1
  done
  echo 'The image did not become ready.' >&2
  return 1
}

test "$(docker image inspect --format '{{.Config.User}}' cityfix:ci)" = 10001:10001
start_backend 10000 prod,demo false https://frontend.cityfix.test
test "$(curl -fsS http://localhost:10000/actuator/health/liveness)" = '{"status":"UP"}'
test "$(curl -fsS http://localhost:10000/actuator/health/readiness)" = '{"status":"UP"}'
for endpoint in /actuator /actuator/health /actuator/env /actuator/metrics /actuator/heapdump; do
  test "$(curl -sS -o /dev/null -w '%{http_code}' "http://localhost:10000$endpoint")" = 401
done
test "$(curl -sS -o /dev/null -w '%{http_code}' -H 'Content-Type: application/json' \
  -d '{"perspective":"CIUDADANO"}' http://localhost:10000/api/demo/sessions)" = 503
docker stop cityfix-ci-app

npm install --prefix "$RUNNER_TEMP/cityfix-browser" --no-save --no-audit playwright@1.58.2
playwright="$RUNNER_TEMP/cityfix-browser/node_modules/.bin/playwright"
"$playwright" install --with-deps chromium
npm --prefix cityfix-frontend run preview -- --host localhost --port 5173 --strictPort &
preview_pid=$!
start_backend 8080 demo true http://localhost:5173
for attempt in {1..30}; do
  if curl -fsS --max-time 3 http://localhost:5173/ > /dev/null; then break; fi
  sleep 1
done
CITYFIX_PLAYWRIGHT_MODULE="$RUNNER_TEMP/cityfix-browser/node_modules/playwright" \
  node cityfix-frontend/tests/demo.browser.cjs
