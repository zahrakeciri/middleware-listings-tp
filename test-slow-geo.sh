#!/usr/bin/env bash
# Step 7 timeout test: plugs the API into a geocoder that never answers,
# runs the Bruno folder, then restores the normal configuration.
cd "$(dirname "$0")" || exit 1

override=$(mktemp --suffix=.yml)
printf 'services:\n  listings-api:\n    environment:\n      LISTINGS_GEO_ENDPOINT: "http://slow-geo"\n' > "$override"

restore() {
  echo "== restoring the normal configuration"
  docker compose up -d listings-api
  docker rm -f slow-geo >/dev/null 2>&1
  rm -f "$override"
}
trap restore EXIT

wait_api() {
  sleep 3
  for _ in $(seq 1 40); do
    curl -fsS localhost:8080/actuator/health >/dev/null 2>&1 && return 0
    sleep 3
  done
  echo "the API did not start"
  return 1
}

echo "== starting the slow geocoder"
docker rm -f slow-geo >/dev/null 2>&1
docker run -d --rm --name slow-geo --network middleware alpine:3.16.3 \
  sh -c 'nc -lk -p 80 -e sleep 3600' >/dev/null || exit 1
docker compose -f docker-compose.yml -f "$override" up -d listings-api || exit 1
wait_api || exit 1

(cd bruno && npx @usebruno/cli run "Step 7 - Geolocation timeout (bonus, needs slow-geo)" --env local)
result=$?

docker compose logs --since 1m listings-api | grep "Geocoding failed" | tail -1
exit $result
