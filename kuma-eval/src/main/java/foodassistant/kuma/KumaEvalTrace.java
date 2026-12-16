package foodassistant.kuma;

import foodassistant.server.Json;
import foodassistant.telemetry.EvaluationObservability;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

/** Owns the current Input's OTLP exporter and manual observations around real calls. */
final class KumaEvalTrace implements AutoCloseable, EvaluationObservability.Recorder {
    private final SdkTracerProvider provider;
    private final OpenTelemetrySdk telemetry;
    private final CheckedExporter exporter;
    private final boolean enabled;

    private KumaEvalTrace(SdkTracerProvider provider, OpenTelemetrySdk telemetry, CheckedExporter exporter) {
        this.provider = provider;
        this.telemetry = telemetry;
        this.exporter = exporter;
        this.enabled = provider != null;
    }

    static KumaEvalTrace open(Map<String, Object> settings) {
        try {
            String endpoint = text(settings, "OTEL_EXPORTER_OTLP_TRACES_ENDPOINT");
            String protocol = text(settings, "OTEL_EXPORTER_OTLP_TRACES_PROTOCOL");
            String headers = text(settings, "OTEL_EXPORTER_OTLP_TRACES_HEADERS");
            String prefix = "Authorization=";
            if (!"http/protobuf".equals(protocol) || !headers.startsWith(prefix + "Bearer ")) {
                throw new IllegalArgumentException("Unexpected OTLP settings from the KUMA runner.");
            }
            SpanExporter delegate = OtlpHttpSpanExporter.builder()
                    .setEndpoint(endpoint)
                    .addHeader("Authorization", headers.substring(prefix.length()))
                    .setTimeout(Duration.ofSeconds(3))
                    .build();
            CheckedExporter checked = new CheckedExporter(delegate);
            SdkTracerProvider provider = SdkTracerProvider.builder()
                    .addSpanProcessor(SimpleSpanProcessor.create(checked))
                    .build();
            OpenTelemetrySdk telemetry = OpenTelemetrySdk.builder().setTracerProvider(provider).build();
            return new KumaEvalTrace(provider, telemetry, checked);
        } catch (RuntimeException error) {
            System.err.println("Trace setup unavailable; returning actual Agent answers without confirmed export.");
            return new KumaEvalTrace(null, null, null);
        }
    }

    Tracer tracer() {
        return enabled ? telemetry.getTracer("foodassistant.kuma") : OpenTelemetry.noop().getTracer("foodassistant.kuma");
    }

    boolean requireDelivered() {
        if (!enabled) return false;
        boolean flushed = provider.forceFlush().join(4, TimeUnit.SECONDS).isSuccess();
        boolean delivered = !exporter.results.isEmpty()
                && CompletableResultCode.ofAll(exporter.results).join(4, TimeUnit.SECONDS).isSuccess();
        return flushed && delivered;
    }

    @Override
    public EvaluationObservability.Call model(String model, List<Map<String, Object>> messages) {
        if (!enabled) return noOp();
        Span span = tracer().spanBuilder("chat " + model).setSpanKind(SpanKind.CLIENT).startSpan();
        span.setAttribute("gen_ai.operation.name", "chat");
        span.setAttribute("gen_ai.system", "openai");
        span.setAttribute("gen_ai.provider.name", "openai");
        span.setAttribute("gen_ai.request.model", model);
        span.setAttribute("gen_ai.input.messages", Json.stringify(messages));
        return complete(span, result -> span.setAttribute("gen_ai.output.messages", Json.stringify(List.of(result))));
    }

    @Override
    public EvaluationObservability.Call tool(String name, Map<String, Object> arguments) {
        if (!enabled) return noOp();
        Span span = tracer().spanBuilder("execute_tool " + name).setSpanKind(SpanKind.INTERNAL).startSpan();
        span.setAttribute("gen_ai.operation.name", "execute_tool");
        span.setAttribute("gen_ai.tool.name", name);
        span.setAttribute("gen_ai.tool.call.arguments", Json.stringify(arguments));
        return complete(span, result -> span.setAttribute("gen_ai.tool.call.result", Json.stringify(result)));
    }

    private static EvaluationObservability.Call complete(Span span, java.util.function.Consumer<Object> onSuccess) {
        return new EvaluationObservability.Call() {
            private boolean done;
            @Override public synchronized void success(Object result) {
                if (done) return;
                done = true;
                try {
                    onSuccess.accept(result);
                    span.setStatus(StatusCode.OK);
                } finally {
                    span.end();
                }
            }
            @Override public synchronized void failure(Throwable error) {
                if (done) return;
                done = true;
                try {
                    span.setStatus(StatusCode.ERROR, error.getClass().getSimpleName());
                } finally {
                    span.end();
                }
            }
        };
    }

    private static EvaluationObservability.Call noOp() {
        return new EvaluationObservability.Call() {
            @Override public void success(Object result) { }
            @Override public void failure(Throwable error) { }
        };
    }

    private static String text(Map<String, Object> object, String key) {
        Object value = object.get(key);
        return value instanceof String string ? string : "";
    }

    @Override
    public void close() {
        if (provider != null) provider.close();
    }

    private static final class CheckedExporter implements SpanExporter {
        private final SpanExporter delegate;
        private final Collection<CompletableResultCode> results = new ConcurrentLinkedQueue<>();

        private CheckedExporter(SpanExporter delegate) { this.delegate = delegate; }
        @Override public CompletableResultCode export(Collection<SpanData> spans) {
            CompletableResultCode result = delegate.export(spans);
            results.add(result);
            return result;
        }
        @Override public CompletableResultCode flush() { return delegate.flush(); }
        @Override public CompletableResultCode shutdown() { return delegate.shutdown(); }
    }
}
