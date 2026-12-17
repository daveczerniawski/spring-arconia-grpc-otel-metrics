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
 * Wires the OpenTelemetry gRPC instrumentation library (opentelemetry-grpc-1.6) into
 * Spring gRPC. The {@link OpenTelemetry} instance is the SDK auto-configured by Arconia,
 * so every metric the library records (rpc.server.call.duration, rpc.client.call.duration, ...)
 * is exported over OTLP by Arconia without any extra code.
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
