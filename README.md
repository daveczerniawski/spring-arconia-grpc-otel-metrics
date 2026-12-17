# hello-otel-metrics: gRPC OpenTelemetry metrics, courtesy of Arconia

A small Spring Boot 4.2 (Spring Web, Groovy) app that shows how [Arconia](https://arconia.io) exports
OpenTelemetry metrics from a **Java library instrumented with OpenTelemetry**. Here that library is gRPC,
via `io.opentelemetry.instrumentation:opentelemetry-grpc-1.6`.

- **Embedded Tomcat** serves REST and gRPC on one port (8080). gRPC runs on the `grpc-servlet-jakarta`
  servlet over HTTP/2 cleartext (h2c).
- **gRPC service** `HelloOtelMetrics/SayHello` (`src/main/proto/hello_otel_metrics.proto`) adds some random
  latency and fails about 5% of calls, so the dashboard has errors to show.
- **Arconia** auto-configures the OpenTelemetry SDK and OTLP exporters. `GrpcOpenTelemetryConfig` passes
  that `OpenTelemetry` bean to `GrpcTelemetry` and registers its server and client interceptors globally.
  You don't write any export code.
- **grafana/otel-lgtm** (Docker Compose) receives the OTLP data. It comes with a pre-provisioned dashboard.

Spring Boot's own Micrometer gRPC observations are turned off (`spring.grpc.*.observation.enabled=false`),
so every gRPC metric you see comes from the OpenTelemetry instrumentation library.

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

Open Grafana at http://localhost:3000 (admin/admin) and go to **Dashboards → gRPC OpenTelemetry Metrics (Arconia)**.

| OpenTelemetry metric | Prometheus name in LGTM |
|---|---|
| `rpc.server.duration` | `rpc_server_duration_milliseconds_*` |
| `rpc.client.duration` | `rpc_client_duration_milliseconds_*` |
| `rpc.server.request.size` / `response.size` | `rpc_server_request_size_bytes_*` / `rpc_server_response_size_bytes_*` |
| `rpc.client.request.size` / `response.size` | `rpc_client_request_size_bytes_*` / `rpc_client_response_size_bytes_*` |

Attributes include `rpc_service`, `rpc_method`, `rpc_grpc_status_code` and `service_name=hello-otel-metrics`.
Metrics are exported every 10s (`arconia.otel.metrics.exporter.interval`).
