#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."

# :war also writes build/libs/candlepin.war. Repackage even if a previous
# build in this checkout used different test extensions.
# The 4.8 development image also copies build/candlepin.conf. Generate it for
# this stack, not a previous hosted-test deployment or a host-local database.
./gradlew :war --rerun :generateConfig -Pdatabase_server=mysql \
    -Pdb_host=mariadb -Pcpdb_password=candlepin
podman build --file containers/release.Containerfile --target development \
    --build-arg WAR_FILE=build/libs/candlepin.war \
    --tag localhost/candlepin:shared-amq-dev .
