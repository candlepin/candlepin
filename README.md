## Creating the image

### 1. Build the WAR file

```bash
./gradlew war -Ptest_extensions=hostedtest,manifestgen
```

### 2. Build the image

Run the following command from the root directory in the Candlepinr repo.

```bash
podman build -f ./containers/release.Containerfile \
	--target development \
	--build-arg WAR_FILE=./build/libs/candlepin.war \
	-t candlepin-broker-testing:1.0.0 \
	.
```

### 3. Run the docker-compose file

```bash
podman compose -f ./.github/containers/mariadb.docker-compose.yml up -d
```
