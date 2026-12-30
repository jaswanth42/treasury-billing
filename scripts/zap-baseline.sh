#!/usr/bin/env bash
# Starts PostgreSQL and the service, runs an OWASP ZAP baseline scan, and writes zap-report.html.
# Exit 0 when the scan finishes with pass or warnings. Exit 1 when ZAP reports a failure.
set -euo pipefail

cd "$(dirname "$0")/.."
report="zap-report.html"

cleanup() {
    if [[ -n "${app_pid:-}" ]]; then
        kill "$app_pid" >/dev/null 2>&1 || true
    fi
}
trap cleanup EXIT

docker compose up -d --wait
./mvnw -B -DskipTests spring-boot:run > target/zap-app.log 2>&1 &
app_pid=$!

ready=0
for _ in $(seq 1 60); do
    code="$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/customers/1 || true)"
    if [[ "$code" != "000" && -n "$code" ]]; then
        ready=1
        break
    fi
    sleep 2
done
if [[ "$ready" -ne 1 ]]; then
    echo "The service did not start. See target/zap-app.log"
    exit 1
fi

set +e
docker run --rm \
    --add-host=host.docker.internal:host-gateway \
    -v "$PWD:/zap/wrk:rw" \
    ghcr.io/zaproxy/zaproxy:stable \
    zap-baseline.py -t http://host.docker.internal:8080 -r "$report"
zap_code=$?
set -e

echo "ZAP finished with code ${zap_code}. Review ${report}."
echo "Code 0 is a pass, code 2 is warnings, code 1 is a failure."
if [[ "$zap_code" -eq 1 ]]; then
    exit 1
fi
exit 0
