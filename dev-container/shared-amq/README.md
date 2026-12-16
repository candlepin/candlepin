# Two traffic nodes, one worker and one shared AMQ broker

From this directory, use Podman to build/pull images and `docker-compose` (v2) to run
the stack. Ports 8443, 8444 and 3306 must be free (set `MARIADB_HOST_PORT` in
`.env` here to use a different host port for MariaDB). On Linux with rootless Podman,
point Compose at the same user's Podman socket so it sees the images you pull:

```sh
systemctl --user start podman.socket
export DOCKER_HOST="unix://${XDG_RUNTIME_DIR}/podman/podman.sock"
```

Build the broker locally. The Containerfile downloads Apache Artemis 2.10.0
from `archive.apache.org`, verifies its published SHA-512 checksum, and installs
the local `broker.xml`. Rebuild the image after editing that file. Build Candlepin
from the current checkout (requires the normal Candlepin Gradle build prerequisites),
pull MariaDB, then start Compose using only local images:

```sh
podman build -f Containerfile -t localhost/candlepin-artemis:2.10.0 .
bash build-candlepin.sh
podman pull docker.io/library/mariadb:10.11.18

docker-compose config -q
docker-compose up -d --wait --no-build --pull never
docker-compose ps
# Verify both published HTTPS endpoints accept TLS 1.3.
curl -fkSs --tlsv1.3 https://127.0.0.1:8443/candlepin/status
curl -fkSs --tlsv1.3 https://127.0.0.1:8444/candlepin/status
```

Each traffic node has one filtered job thread. The worker has six job threads
and no receive filter, so it can run jobs such as `RegenProductEntitlementCertsJob`.
It shares the traffic nodes' MariaDB and broker and publishes no host port.
To add it to an already healthy two-node stack, run:

```sh
docker-compose up -d --wait --no-deps --no-build --pull never worker
```

All three services use `localhost/candlepin:shared-amq-dev`. The build script
packages local source changes into a MariaDB-configured WAR without test
extensions, then uses the repository's development Containerfile target. Record
`git describe --tags --always --dirty` and the built image ID when comparing runs.
To switch an already-running stack or redeploy after source edits:

```sh
bash build-candlepin.sh
docker-compose up -d --wait --no-build --pull never --force-recreate --no-deps traffic-1 traffic-2 worker
```

Check the actual JVM and packaged client on a node:

```sh
docker-compose exec traffic-1 java -version
docker-compose exec traffic-1 sh -c 'ls /opt/tomcat/webapps/candlepin/WEB-INF/lib/artemis-core-client*.jar'
docker-compose logs --timestamps broker traffic-1 traffic-2 worker
```

MariaDB uses a fresh `mariadb-data` volume; the former PostgreSQL volume is not
reused or migrated. The first node manages the schema before the second starts.
The `-log` suffix is part of the running server's version string. The image tag
is `10.11.18`, and binary logging is enabled. Verify both after startup:

```sh
docker-compose exec mariadb mariadb -ucandlepin -pcandlepin candlepin -e 'SELECT VERSION(), @@log_bin;'
```

Check for successful broker connections from **all three** nodes and started job
receivers in their logs; an HTTP 200 alone doesn't establish either. Treat
authentication or incompatible-client errors during startup as baseline issues.
The HTTPS and MariaDB ports are published on loopback. Use synthetic data:
the dev image enables trusted auth and the local broker accepts unauthenticated
CORE connections from the Compose network.

`docker-compose down` stops the stack and preserves the named volumes;
`docker-compose down -v` also deletes this project's DB and broker data.

## Connect to MariaDB from the host

For an existing stack, apply the port mapping with `docker-compose up -d --wait --no-deps mariadb`.
This briefly interrupts database connections and preserves the `mariadb-data` volume.
Connect over TCP using the local development password `candlepin`:

```sh
mariadb -h 127.0.0.1 -P 3306 -u candlepin -p candlepin
```

If you changed the host port, use the port shown by `docker-compose port mariadb 3306`.

## Spec selection

All three nodes run in standalone application mode with the shared external broker.
The spec suite reads the mode from `/candlepin/status`: `@OnlyInHosted` tests
are skipped, while mixed-mode tests can exercise their standalone path.
Manifest-generator specs guarded by `hasManifestGenTestExtension()` skip when
the extension endpoint is absent. The `@NotWithMySql` condition reads
`MYSQL_IN_USE` from the **spec runner's environment**; it does not query
the server. Use the published IPv4 address; the spec client negotiates TLS normally:

```sh
# From the repository root
MYSQL_IN_USE=true ./gradlew :spec-tests:spec \
    -Dspec.test.client.host=127.0.0.1 -Dspec.test.client.port=8443
```

## Consumer-event and broker recovery smoke check

From this directory, using the same Podman socket as at startup:

1. Record the start time: `since=$(date -u +%FT%TZ)`. Run
   `bash check-consumer-events.sh`. It runs one existing spec against port 8443,
   then the same spec against port 8444. Each invocation registers a random
   consumer, deletes it with its identity certificate, and checks for HTTP 410
   on a subsequent lookup. Confirm the test passed rather than being skipped.
2. Confirm the broker-side effect separately: inspect `LoggingListener` output
   across all three nodes for the corresponding consumer UUID and both lifecycle events. A passing
   spec checks the HTTP lifecycle, not message delivery. If listener logging is
   unavailable, mark delivery unverified. Since the listener queue is shared,
   any node may log an event, independently of which node handled the request.
3. With the spec finished, run `docker-compose restart broker` for a planned
   restart. Check `docker-compose ps` for broker health and inspect the node
   logs for re-established sessions/receivers. Then rerun `bash check-consumer-events.sh`
   and compare delivery with step 2.
4. Collect the timeline: `docker-compose logs --timestamps --since "$since" broker traffic-1 traffic-2 worker`.
   Record HTTP results, event delivery, and receiver recovery separately.

## Production differences to close next

| Area | Local baseline | Next parity check |
|---|---|---|
| Broker | Single upstream Apache Artemis 2.10.0, NIO journal, persistent data, production multicast queue bindings and reconnect URI options | Production uses the Red Hat AMQ 7.5 distribution. Use a locally issued CA and client/server identities for mTLS on 61617; match the chart's address limits, expiry and redelivery policies. |
| HTTP | One dev HTTPS connector per node; host port 8444 reaches node 2's **8443** | Model separate probe and customer connectors, each with 12 threads and accept count 400. Production probes `/candlepin`, whereas local startup checks `/candlepin/status`. |
| Application | Two traffic nodes with one filtered job thread each; one worker with six unfiltered job threads | Production has twelve traffic nodes. Confirm the hosted build, JVM/GC and database engine/version before comparing timings or DB lock behavior. |
| Diagnostics | Per-node container logs | Retain broker and both application logs with timestamps, JVM thread dumps and per-connector busy-thread counts for comparison with the incident. |
