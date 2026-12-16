package foodassistant.kuma;

import foodassistant.account.SupabaseDatabase;
import foodassistant.agent.FoodAgent;
import foodassistant.llm.LLMFactory;
import foodassistant.model.Recommendation;
import foodassistant.model.Restaurant;
import foodassistant.places.PlacesSearch;
import foodassistant.server.Json;
import foodassistant.taste.MemoryService;
import foodassistant.telemetry.EvaluationObservability;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.context.Scope;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** KUMA's persistent JSON-lines entry point for the real restaurant Agent. */
public final class KumaEvalMain {
    private static final double TORONTO_LAT = 43.70;
    private static final double TORONTO_LNG = -79.38;
    private static final int HISTORY_LIMIT = 16;

    private KumaEvalMain() { }

    public static void main(String[] args) {
        if (args.length != 1 || !"--eval-session".equals(args[0])) {
            System.err.println("Usage: java -jar my-agent.jar --eval-session");
            System.exit(2);
        }
        try {
            run();
        } catch (Exception error) {
            System.err.println("KUMA evaluation session failed: " + safeMessage(error));
            System.exit(1);
        }
    }

    private static void run() throws Exception {
        Path settings = Path.of("supabase.local");
        SupabaseDatabase database = SupabaseDatabase.open(settings);
        FoodAgent agent = new FoodAgent(
                PlacesSearch.fromFile(settings),
                new MemoryService(database),
                LLMFactory.fromFile(settings));
        List<FoodAgent.Turn> history = new ArrayList<>();

        try (BufferedReader input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
             BufferedWriter output = new BufferedWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8))) {
            String line;
            while ((line = input.readLine()) != null) {
                Map<String, Object> request = object(Json.parse(line), "request");
                String id = requiredText(request, "id");
                String text = requiredText(request, "input");
                Map<String, Object> otlp = object(request.get("otlp"), "otlp settings");
                String answer;
                List<Restaurant> places = List.of();
                boolean exported = false;
                boolean forYou = "for you".equalsIgnoreCase(text.trim())
                        || "foryou".equalsIgnoreCase(text.trim());
                try (KumaEvalTrace trace = KumaEvalTrace.open(otlp)) {
                    Span invocation = trace.tracer().spanBuilder("invoke_agent foodassistant").startSpan();
                    invocation.setAttribute("gen_ai.operation.name", "invoke_agent");
                    invocation.setAttribute("gen_ai.agent.name", "FoodAssistant");
                    try (Scope ignored = invocation.makeCurrent();
                         EvaluationObservability.Scope observed = EvaluationObservability.install(trace)) {
                        try {
                            FoodAgent.Answer result = agent.processRequest(
                                    "",
                                    forYou ? "" : text,
                                    List.of(),
                                    List.copyOf(history),
                                    TORONTO_LAT,
                                    TORONTO_LNG,
                                    forYou);
                            answer = result.reply();
                            places = result.recommendations().stream()
                                    .map(Recommendation::getRestaurant)
                                    .toList();
                        } catch (IllegalArgumentException error) {
                            if (!"Use 500 characters or fewer.".equals(error.getMessage())) {
                                throw error;
                            }
                            // Mirror the Agent's input validation while preserving the JSON-lines contract.
                            answer = error.getMessage();
                        }
                        invocation.setStatus(StatusCode.OK);
                    } catch (RuntimeException error) {
                        invocation.setStatus(StatusCode.ERROR, error.getClass().getSimpleName());
                        throw error;
                    } finally {
                        invocation.end();
                    }
                    try {
                        exported = trace.requireDelivered();
                    } catch (RuntimeException exportError) {
                        System.err.println("Trace export incomplete; returning the actual Agent answer.");
                    }
                }

                remember(history, forYou ? "For you" : text, answer, places);
                Map<String, Object> response = new LinkedHashMap<>();
                response.put("id", id);
                response.put("output", answer);
                response.put("telemetry_export_ok", exported);
                output.write(Json.stringify(response));
                output.newLine();
                output.flush();
            }
        }
    }

    private static void remember(List<FoodAgent.Turn> history, String asked, String reply, List<Restaurant> places) {
        history.add(new FoodAgent.Turn("user", asked));
        if (reply != null && !reply.isBlank()) {
            history.add(new FoodAgent.Turn("assistant", reply.strip(), places));
        }
        if (history.size() > HISTORY_LIMIT) {
            history.subList(0, history.size() - HISTORY_LIMIT).clear();
        }
    }

    private static String requiredText(Map<String, Object> value, String key) {
        Object item = value.get(key);
        if (!(item instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException("Request field '" + key + "' must be a non-empty string.");
        }
        return text;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(Object value, String label) {
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("Expected a JSON object for " + label + ".");
        }
        return (Map<String, Object>) map;
    }

    private static String safeMessage(Exception error) {
        String message = error.getMessage();
        return message == null || message.isBlank() ? error.getClass().getSimpleName() : message;
    }
}
