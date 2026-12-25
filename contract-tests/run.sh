#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export PACT_COMPOSE_PROJECT="pricing-pact-$$"
export PACT_DO_NOT_TRACK=true
mkdir -p build
rm -f build/consumer.log build/verification.log build/provider.log build/health.json build/provider-jar.log \
    build/compatible-verification.json build/incompatible-verification.json \
    build/pacts/checkout-client-pricing-service.json build/incompatible/checkout-client-pricing-service.json
compose=(docker compose -f compose.yml -p "$PACT_COMPOSE_PROJECT")
cleanup() {
    rc=$?
    trap - EXIT
    "${compose[@]}" logs --no-color --tail 200 > build/provider.log 2>&1 || true
    "${compose[@]}" down --volumes --remove-orphans || true
    exit "$rc"
}
trap cleanup EXIT
python -m unittest -v test_consumer 2>&1 | tee build/consumer.log
case "${USE_BUILT_PRICING_JAR:-false}" in
    true) echo "Using explicitly supplied pricing-service bootJar" ;;
    false) (cd .. && ./gradlew :pricing-service:bootJar --no-daemon --console=plain) ;;
    *) echo "USE_BUILT_PRICING_JAR must be true or false" >&2; exit 2 ;;
esac
python -m unittest -v test_validate_provider_jar
python validate_provider_jar.py ../pricing-service/build/libs/pricing-service.jar | tee build/provider-jar.log
"${compose[@]}" up -d --build
export PACT_PROVIDER_URL="http://$("${compose[@]}" port pricing 8080)"
# Only continue when the real Spring Boot provider and its SQL connection are healthy.
for attempt in $(seq 1 60); do
    if curl -fsS --max-time 2 "$PACT_PROVIDER_URL/actuator/health" > build/health.json; then
        break
    fi
    sleep 2
done
curl -fsS --max-time 2 "$PACT_PROVIDER_URL/actuator/health" > build/health.json
python -m unittest -v test_provider 2>&1 | tee build/verification.log
