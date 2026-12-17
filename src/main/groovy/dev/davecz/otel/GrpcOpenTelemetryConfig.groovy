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
 * The {@link OpenTelemetry} instance is the SDK that Spring Boot auto-configures
 * (spring-boot-opentelemetry). Spring Boot exports metrics with Micrometer's OtlpMeterRegistry and
 * does not configure an SdkMeterProvider, so this SDK has no metric reader. The interceptors still
 * run on every call, but rpc.server.duration, rpc.client.duration, ... are dropped and never reach
 * the OTLP backend. Micrometer does not bridge OpenTelemetry API metrics.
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
