# hello-otel-metrics: gRPC OpenTelemetry metrics, courtesy of Arconia

A small Spring Boot 4.2 (Spring MVC, Groovy) app that shows how [Arconia](https://arconia.io) exports the
metrics of a **Java library instrumented with OpenTelemetry**. The library here is gRPC, via
`io.opentelemetry.instrumentation:opentelemetry-grpc-1.6`.

This branch is the counterpart of `spring-grpc-otel-metrics`, which exports metrics with Spring Boot's
Micrometer OTLP registry only. There, the gRPC library's metrics never leave the app. The two branches
have the same code and as few dependency differences as possible (see [Compared with Spring Boot alone](#compared-with-spring-boot-alone)).

**The result: every metric arrives, including the gRPC library's.**

- **Embedded Tomcat** serves REST and gRPC on one port (8080). gRPC runs on the `grpc-servlet-jakarta`
  servlet over HTTP/2 cleartext (h2c).
- **gRPC service** `HelloOtelMetrics/SayHello` (`src/main/proto/hello_otel_metrics.proto`) adds some random
  latency and fails about 5% of calls.
- **Arconia** (`arconia-opentelemetry`) auto-configures the OpenTelemetry SDK with a meter provider and an
  OTLP metric exporter.
- **Micrometer** (`spring-boot-micrometer-metrics` + `micrometer-registry-otlp`) exports JVM, HTTP, Tomcat,
  executor and scheduled-task metrics over OTLP with Micrometer's `OtlpMeterRegistry`, configured by
  Arconia (`arconia-opentelemetry-micrometer-registry-otlp`).
- **OpenTelemetry gRPC instrumentation**: `GrpcOpenTelemetryConfig` passes Arconia's `OpenTelemetry` bean to
  `GrpcTelemetry` and registers its server and client interceptors globally. You don't write any export code.
- **No starters**: `build.gradle` declares each Spring Boot and Arconia module directly (`spring-boot-webmvc`,
  `spring-boot-tomcat`, `arconia-opentelemetry`, ...) instead of using `spring-boot-starter-*` or
  `arconia-opentelemetry-spring-boot-starter`.
- **grafana/otel-lgtm** (Docker Compose) receives the OTLP data. It comes with a pre-provisioned dashboard.

Spring Boot's own Micrometer gRPC observations are turned off (`spring.grpc.*.observation.enabled=false`),
so gRPC is instrumented **only** by the OpenTelemetry library.

## Compared with Spring Boot alone

| `spring-grpc-otel-metrics` | this branch |
|---|---|
| `spring-boot-opentelemetry`: OpenTelemetry SDK **without** a meter provider | `arconia-opentelemetry`: OpenTelemetry SDK **with** a meter provider |
| Spring Boot configures `OtlpMeterRegistry` | `arconia-opentelemetry-micrometer-registry-otlp` configures `OtlpMeterRegistry` |
| | `opentelemetry-exporter-otlp` + `arconia-opentelemetry-exporter-sender-http`: OTLP exporter for the SDK |
| `management.otlp.metrics.export.*` | `arconia.otel.*` |

The Arconia modules also bring `arconia-core`, the OTLP exporter common libraries and
`micrometer-tracing` (with `spring-boot-micrometer-tracing`). Everything else is the same, including the Micrometer timer unit: `base-time-unit: milliseconds` keeps
Arconia's names (`http_server_requests_milliseconds_*`) identical to Spring Boot's.

Arconia's SDK also exports traces and logs over OTLP. The Spring Boot branch doesn't.

## Run

```bash
# 1. Start Grafana LGTM
docker compose up -d

# 2. Run the app locally (exports OTLP to http://localhost:4318)
./gradlew bootRun
```

Or run everything in containers:

```bash
docker compose -f compose.yaml -f compose.app.yaml up --build
```

If ports 3000/4317/4318/8080 are already in use, override the host ports:
`GRAFANA_PORT=3001 OTLP_HTTP_PORT=14318 docker compose up -d`. Then point the app at the new port with
`ARCONIA_OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:14318 ./gradlew bootRun`.

## Send requests

A built-in traffic generator sends a `SayHello` call every second. Turn it off with `demo.traffic.enabled=false`.

```bash
# HTTP endpoint that makes a gRPC client call
curl 'localhost:8080/hello-otel-metrics?name=you'
curl 'localhost:8080/hello-otel-metrics?name=error'   # forces a gRPC INTERNAL error

# Direct gRPC call (plaintext; no server reflection, so pass the proto)
grpcurl -plaintext -proto src/main/proto/hello_otel_metrics.proto \
  -d '{"name":"you"}' localhost:8080 dev.davecz.otel.HelloOtelMetrics/SayHello
```

## View metrics

Open Grafana at http://localhost:3000 (admin/admin) and go to
**Dashboards → gRPC OpenTelemetry Metrics (Arconia)**. It's the same dashboard as on the Spring Boot branch.

- **Top row (Micrometer):** traffic generator runs/s and HTTP requests/s.
- **Everything below (OpenTelemetry gRPC instrumentation):** gRPC request rates, errors and latencies.

| Source | Metric | Prometheus name in LGTM | Arrives? |
|---|---|---|---|
| OpenTelemetry gRPC library | `rpc.server.duration`, `rpc.client.duration` | `rpc_server_duration_milliseconds_*`, `rpc_client_duration_milliseconds_*` | yes |
| OpenTelemetry gRPC library | `rpc.{server,client}.{request,response}.size` | `rpc_*_request_size_bytes_*`, `rpc_*_response_size_bytes_*` | yes |
| Micrometer | `http.server.requests` | `http_server_requests_milliseconds_*` | yes |
| Micrometer | `tasks.scheduled.execution` | `tasks_scheduled_execution_milliseconds_*` | yes |
| Micrometer | `jvm.*`, `process.*`, `tomcat.*`, ... | `jvm_*`, `process_*`, `tomcat_*`, ... | yes |

gRPC attributes include `rpc_service`, `rpc_method` and `rpc_grpc_status_code`. All metrics carry
`service_name=hello-otel-metrics` and are exported every 10s (`arconia.otel.metrics.exporter.interval`).
