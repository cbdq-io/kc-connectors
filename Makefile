.EXPORT_ALL_VARIABLES:

all: lint clean build test

build:
	docker compose run --rm mvn -B -e clean install
	docker compose pull --quiet kafka sbemulatorns sqledge
	docker compose build --quiet

changelog:
	docker run --quiet --rm --volume "${PWD}:/mnt/source" --workdir /mnt/source ghcr.io/cbdq-io/gitchangelog > CHANGELOG.md

clean:
	docker compose run --rm mvn -B clean
	docker compose down -t 0 --remove-orphans

get-lags:
	docker compose exec kafka kafka-consumer-groups --bootstrap-server localhost:9092 --describe --all-groups

lint:
	docker run --rm -i hadolint/hadolint < Dockerfile
	yamllint -s .

osv:
	docker run -it -v ${PWD}:/src -w /src ghcr.io/google/osv-scanner:latest scan --config /src/osv-scanner.toml --recursive /src

tag:
	@docker compose run --quiet --rm mvn help:evaluate -Dexpression=project.version -q -DforceStdout

test:
	docker compose run --rm mvn test
	docker compose up -d kafka sbemulatorns --wait
	docker compose up -d connect --wait
	pytest -v

trivy:
	trivy image --severity HIGH,CRITICAL --ignore-unfixed kc-connectors:latest

update-trivy-ignore:
	trivy image --format json --ignore-unfixed --severity HIGH,CRITICAL kc-connectors:latest | jq -r '.Results[1].Vulnerabilities[].VulnerabilityID' | sort -u | tee .trivyignore
