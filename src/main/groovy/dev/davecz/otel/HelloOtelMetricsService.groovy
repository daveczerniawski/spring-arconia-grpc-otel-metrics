package dev.davecz.otel

import dev.davecz.otel.proto.HelloOtelMetricsGrpc
import dev.davecz.otel.proto.HelloReply
import dev.davecz.otel.proto.HelloRequest
import io.grpc.Status
import io.grpc.stub.StreamObserver
import org.springframework.stereotype.Service

import java.util.concurrent.ThreadLocalRandom

/**
 * gRPC service served by the embedded Tomcat (HTTP/2 cleartext) through the gRPC servlet.
 * Adds a little random latency and the occasional error so the dashboards have
 * something interesting to show.
 */
@Service
class HelloOtelMetricsService extends HelloOtelMetricsGrpc.HelloOtelMetricsImplBase {

    @Override
    void sayHello(HelloRequest request, StreamObserver<HelloReply> responseObserver) {
        def random = ThreadLocalRandom.current()
        Thread.sleep(random.nextLong(5, 150))

        if (request.name == 'error' || random.nextInt(20) == 0) {
            responseObserver.onError(Status.INTERNAL.withDescription('simulated failure').asRuntimeException())
            return
        }

        def name = request.name ?: 'otel'
        responseObserver.onNext(HelloReply.newBuilder()
                .setMessage("Hello ${name}! gRPC OpenTelemetry metrics courtesy of arconia.io".toString())
                .build())
        responseObserver.onCompleted()
    }
}
