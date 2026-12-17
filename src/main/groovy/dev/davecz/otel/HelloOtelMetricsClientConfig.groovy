package dev.davecz.otel

import dev.davecz.otel.proto.HelloOtelMetricsGrpc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.grpc.client.GrpcChannelFactory

@Configuration(proxyBeanMethods = false)
class HelloOtelMetricsClientConfig {

    /** Uses the "hello" channel from application.yaml (the app calls its own Tomcat). */
    @Bean
    HelloOtelMetricsGrpc.HelloOtelMetricsBlockingStub helloOtelMetricsStub(GrpcChannelFactory channels) {
        HelloOtelMetricsGrpc.newBlockingStub(channels.createChannel('hello'))
    }
}
