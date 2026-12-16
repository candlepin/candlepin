#!/usr/bin/env bash
# One consumer lifecycle per local node; run with bash from any directory.
set -eu
cd "$(dirname "$0")/../.."
export MYSQL_IN_USE=true
spec=org.candlepin.spec.consumers.ConsumerResourceSpecTest.shouldReturnGoneStatusCodeForDeletedConsumers
result=0
for port in 8443 8444; do
    printf '%s  Checking consumer lifecycle on localhost:%s\n' "$(date -u +%FT%TZ)" "$port"
    if ! ./gradlew :spec-tests:spec --tests "$spec" \
        -Dspec.test.client.host=127.0.0.1 -Dspec.test.client.port="$port" \
        -Dspec.test.client.timeout.connect.sec=5 -Dspec.test.client.timeout.read.sec=30; then
        printf 'Consumer check failed on localhost:%s\n' "$port" >&2
        result=1
    fi
done
exit "$result"
