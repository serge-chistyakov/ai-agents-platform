# AI Agent Platform — Developer Notes

## Quick Start

```bash
# Start infrastructure
docker compose up -d postgres kafka

# Run app (dev profile)
./gradlew bootRun --args='--spring.profiles.active=dev'
```

## Smoke Test

After starting the app, run a quick end-to-end verification:

```bash
python3 scripts/smoke_test.py
```

The script tests: health, Swagger UI, model-providers CRUD, agents CRUD (create/update/delete), conversations list, and Prometheus metrics. Requires the app running on `localhost:8080`.

## Architecture

Spring Modulith monolith with enforced module boundaries. Run the architecture test:

```bash
./gradlew test --tests "*.ModuleVerificationTest"
```

Modules: `tenant`, `agent`, `chat`, `shared`. Cross-module access only via `*.api` packages annotated with `@NamedInterface`.

## Key Ports

| Service  | Port  |
|----------|-------|
| App      | 8080  |
| Postgres | 5432  |
| Kafka    | 29092 (host) / 9092 (internal) |

## Implementation Plan

See `IMPLEMENTATION_PLAN.md` for the phased roadmap.
