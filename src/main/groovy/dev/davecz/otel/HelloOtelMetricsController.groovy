package dev.davecz.otel

import dev.davecz.otel.proto.HelloOtelMetricsGrpc
import dev.davecz.otel.proto.HelloRequest
import io.grpc.StatusRuntimeException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/** Convenience HTTP entry point: GET /hello-otel-metrics?name=you performs a gRPC call. */
@RestController
class HelloOtelMetricsController {

    private final HelloOtelMetricsGrpc.HelloOtelMetricsBlockingStub stub

    HelloOtelMetricsController(HelloOtelMetricsGrpc.HelloOtelMetricsBlockingStub stub) {
        this.stub = stub
    }

    @GetMapping('/hello-otel-metrics')
    Map<String, String> hello(@RequestParam(defaultValue = 'otel') String name) {
        [message: stub.sayHello(HelloRequest.newBuilder().setName(name).build()).message]
    }

    @ExceptionHandler(StatusRuntimeException)
    ResponseEntity<Map<String, String>> grpcError(StatusRuntimeException ex) {
        ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body([grpcStatus: ex.status.code.name(), description: ex.status.description ?: ''])
    }
}
