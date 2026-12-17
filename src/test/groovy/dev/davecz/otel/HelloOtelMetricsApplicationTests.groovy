package dev.davecz.otel

import dev.davecz.otel.proto.HelloOtelMetricsGrpc
import dev.davecz.otel.proto.HelloRequest
import io.grpc.ManagedChannel
import io.grpc.Status
import io.grpc.StatusRuntimeException
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.grpc.client.GrpcChannelFactory

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertThrows
import static org.junit.jupiter.api.Assertions.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = [
        'demo.traffic.enabled=false',
        'management.otlp.metrics.export.enabled=false',
])
class HelloOtelMetricsApplicationTests {

    @LocalServerPort
    int port

    @Autowired
    GrpcChannelFactory channels

    ManagedChannel channel
    HelloOtelMetricsGrpc.HelloOtelMetricsBlockingStub stub

    @BeforeEach
    void setUp() {
        channel = channels.createChannel("static://localhost:${port}".toString())
        stub = HelloOtelMetricsGrpc.newBlockingStub(channel)
    }

    @AfterEach
    void tearDown() {
        channel.shutdownNow()
    }

    @Test
    void grpcCallOverEmbeddedTomcat() {
        // the service fails ~5% of calls at random; retry a few times
        def reply = (1..10).findResult { attempt ->
            try { stub.sayHello(HelloRequest.newBuilder().setName('test').build()) }
            catch (StatusRuntimeException ignored) { null }
        }
        assertTrue(reply.message.startsWith('Hello test!'))
    }

    @Test
    void simulatedError() {
        def ex = assertThrows(StatusRuntimeException) {
            stub.sayHello(HelloRequest.newBuilder().setName('error').build())
        }
        assertEquals(Status.Code.INTERNAL, ex.status.code)
    }
}
