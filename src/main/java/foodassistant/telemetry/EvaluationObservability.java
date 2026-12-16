package foodassistant.telemetry;

import java.util.List;
import java.util.Map;

/** Optional per-request observation hooks used by the KUMA evaluation entry point. */
public final class EvaluationObservability {
    private static final ThreadLocal<Recorder> CURRENT = new ThreadLocal<>();
    private static final Call NO_OP = new Call() {
        @Override public void success(Object result) { }
        @Override public void failure(Throwable error) { }
    };

    private EvaluationObservability() { }

    public static Scope install(Recorder recorder) {
        Recorder previous = CURRENT.get();
        CURRENT.set(recorder);
        return () -> {
            if (previous == null) CURRENT.remove();
            else CURRENT.set(previous);
        };
    }

    public static Call model(String model, List<Map<String, Object>> messages) {
        Recorder recorder = CURRENT.get();
        return recorder == null ? NO_OP : recorder.model(model, messages);
    }

    public static Call tool(String name, Map<String, Object> arguments) {
        Recorder recorder = CURRENT.get();
        return recorder == null ? NO_OP : recorder.tool(name, arguments);
    }

    public interface Recorder {
        Call model(String model, List<Map<String, Object>> messages);
        Call tool(String name, Map<String, Object> arguments);
    }

    public interface Call {
        void success(Object result);
        void failure(Throwable error);
    }

    @FunctionalInterface
    public interface Scope extends AutoCloseable {
        @Override void close();
    }
}
