# hello-otel-metrics: where did my gRPC OpenTelemetry metrics go?

A small Spring Boot 4.2 (Spring MVC, Groovy) app that shows what happens to a **Java library instrumented
with OpenTelemetry** when the app exports metrics with **Micrometer's OTLP registry** instead of an
OpenTelemetry SDK exporter. The library here is gRPC, via `io.opentelemetry.instrumentation:opentelemetry-grpc-1.6`.

**The result: the gRPC library's metrics stop reporting.** Every other metric still arrives.

- **Embedded Tomcat** serves REST and gRPC on one port (8080). gRPC runs on the `grpc-servlet-jakarta`
  servlet over HTTP/2 cleartext (h2c).
- **gRPC service** `HelloOtelMetrics/SayHello` (`src/main/proto/hello_otel_metrics.proto`) adds some random
  latency and fails about 5% of calls.
- **Micrometer** (`spring-boot-micrometer-metrics` + `micrometer-registry-otlp`) exports JVM, HTTP, Tomcat,
  executor and scheduled-task metrics over OTLP with Spring Boot's `OtlpMeterRegistry`.
- **OpenTelemetry gRPC instrumentation**: `GrpcOpenTelemetryConfig` passes the `OpenTelemetry` bean to
  `GrpcTelemetry` and registers its server and client interceptors globally, the same as with an
  OpenTelemetry-native setup. The interceptors run on every call.
- **No Spring Boot starters**: `build.gradle` declares each Spring Boot module directly (`spring-boot-webmvc`,
  `spring-boot-tomcat`, `spring-boot-grpc-server`, ...) instead of using `spring-boot-starter-*` dependencies.
- **grafana/otel-lgtm** (Docker Compose) receives the OTLP data. It comes with a pre-provisioned dashboard.

Spring Boot's own Micrometer gRPC observations are turned off (`spring.grpc.*.observation.enabled=false`),
so gRPC is instrumented **only** by the OpenTelemetry library.

## Why the gRPC metrics disappear

Spring Boot's OTLP metrics export needs `spring-boot-opentelemetry` on the classpath. That module
auto-configures an `OpenTelemetrySdk` bean, but Spring Boot deliberately does **not** configure an
`SdkMeterProvider`: metrics are Micrometer's job. So:

1. `GrpcTelemetry` gets an `OpenTelemetry` whose meter provider has no metric reader or exporter.
2. The interceptors record `rpc.server.duration`, `rpc.client.duration`, ... into that meter provider.
3. Nothing ever collects them, and Micrometer doesn't bridge metrics recorded through the OpenTelemetry API.
   Only Micrometer meters reach the OTLP endpoint.

## Run

```bash
# 1. Start Grafana LGTM
docker compose up -d

# 2. Run the app locally (exports OTLP to http://localhost:4318/v1/metrics)
./gradlew bootRun
```

Or run everything in containers:

```bash
docker compose -f compose.yaml -f compose.app.yaml up --build
```

If ports 3000/4317/4318/8080 are already in use, override the host ports:
`GRAFANA_PORT=3001 OTLP_HTTP_PORT=14318 docker compose up -d`. Then point the app at the new port with
`MANAGEMENT_OTLP_METRICS_EXPORT_URL=http://localhost:14318/v1/metrics ./gradlew bootRun`.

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
**Dashboards → gRPC OpenTelemetry Metrics (Micrometer OTLP)**.

- **Top row (Micrometer):** traffic generator runs/s and HTTP requests/s have data. The app is exporting
  fine, and it is making gRPC calls.
- **Everything below (OpenTelemetry gRPC instrumentation):** No data.

| Source | Metric | Prometheus name in LGTM | Arrives? |
|---|---|---|---|
| OpenTelemetry gRPC library | `rpc.server.duration`, `rpc.client.duration` | `rpc_server_duration_milliseconds_*`, `rpc_client_duration_milliseconds_*` | no |
| OpenTelemetry gRPC library | `rpc.{server,client}.{request,response}.size` | `rpc_*_request_size_bytes_*`, `rpc_*_response_size_bytes_*` | no |
| Micrometer | `http.server.requests` | `http_server_requests_milliseconds_*` | yes |
| Micrometer | `tasks.scheduled.execution` | `tasks_scheduled_execution_milliseconds_*` | yes |
| Micrometer | `jvm.*`, `process.*`, `tomcat.*`, ... | `jvm_*`, `process_*`, `tomcat_*`, ... | yes |

Micrometer metrics carry `service_name=hello-otel-metrics`. They're exported every 10s
(`management.otlp.metrics.export.step`).
