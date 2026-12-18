package dev.davecz.otel

import io.grpc.ClientInterceptor
import io.grpc.ServerInterceptor
import io.opentelemetry.api.OpenTelemetry
import io.opentelemetry.instrumentation.grpc.v1_6.GrpcTelemetry
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.grpc.client.GlobalClientInterceptor
import org.springframework.grpc.server.GlobalServerInterceptor

/**
 * Wires the OpenTelemetry gRPC instrumentation library (opentelemetry-grpc-1.6) into Spring gRPC.
 *
 * The {@link OpenTelemetry} instance is the SDK that Arconia auto-configures (arconia-opentelemetry).
 * Unlike Spring Boot's own SDK, it has an SdkMeterProvider with an OTLP metric exporter, so
 * rpc.server.duration, rpc.client.duration, ... reach the OTLP backend without any extra code.
 * Micrometer metrics are exported separately by Micrometer's OtlpMeterRegistry, also configured by Arconia.
 */
@Configuration(proxyBeanMethods = false)
class GrpcOpenTelemetryConfig {

    @Bean
    GrpcTelemetry grpcTelemetry(OpenTelemetry openTelemetry) {
        GrpcTelemetry.create(openTelemetry)
    }

    @Bean
    @GlobalServerInterceptor
    ServerInterceptor otelGrpcServerInterceptor(GrpcTelemetry grpcTelemetry) {
        grpcTelemetry.createServerInterceptor()
    }

    @Bean
    @GlobalClientInterceptor
    ClientInterceptor otelGrpcClientInterceptor(GrpcTelemetry grpcTelemetry) {
        grpcTelemetry.createClientInterceptor()
    }
}
