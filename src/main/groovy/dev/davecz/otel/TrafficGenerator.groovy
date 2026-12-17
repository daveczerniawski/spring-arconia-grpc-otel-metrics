package dev.davecz.otel

import dev.davecz.otel.proto.HelloOtelMetricsGrpc
import dev.davecz.otel.proto.HelloRequest
import io.grpc.StatusRuntimeException
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/** Sends a hello-otel-metrics gRPC request periodically so Grafana always has data. */
@Component
@ConditionalOnBooleanProperty(name = 'demo.traffic.enabled', matchIfMissing = true)
class TrafficGenerator {

    private static final Logger log = LoggerFactory.getLogger(TrafficGenerator)
    private static final List<String> NAMES = ['micrometer', 'otel', 'grafana', 'tomcat', 'grpc']

    private final HelloOtelMetricsGrpc.HelloOtelMetricsBlockingStub stub

    TrafficGenerator(HelloOtelMetricsGrpc.HelloOtelMetricsBlockingStub stub) {
        this.stub = stub
    }

    @Scheduled(initialDelayString = '${demo.traffic.initial-delay:5s}', fixedDelayString = '${demo.traffic.interval:1s}')
    void send() {
        try {
            def name = NAMES[(int) (Math.random() * NAMES.size())]
            log.debug(stub.sayHello(HelloRequest.newBuilder().setName(name).build()).message)
        }
        catch (StatusRuntimeException ex) {
            log.debug('gRPC call failed: {}', ex.status)
        }
    }
}
