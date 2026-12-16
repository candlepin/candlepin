#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."

# :war also writes build/libs/candlepin.war. Repackage even if a previous
# build in this checkout used different test extensions.
./gradlew :war --rerun -Pdatabase_server=mysql
podman build --file containers/release.Containerfile --target development \
    --build-arg WAR_FILE=build/libs/candlepin.war \
    --tag localhost/candlepin:shared-amq-dev .
