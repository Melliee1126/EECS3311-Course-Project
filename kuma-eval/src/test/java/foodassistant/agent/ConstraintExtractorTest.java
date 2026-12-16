package foodassistant.agent;

import foodassistant.model.Constraint;
import foodassistant.model.RecommendationRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConstraintExtractorTest {
    private final ConstraintExtractor extractor = new ConstraintExtractor();

    @Test
    void extractsCuisineDietBudgetDistanceAndOccasion() {
        RecommendationRequest request = extractor.extract(
                "Find vegetarian Italian restaurants near me for dinner under $30",
                43.70,
                -79.38);

        assertEquals("$$", valueOf(request, Constraint.BUDGET));
        assertEquals("Italian", valueOf(request, Constraint.CUISINE));
        assertEquals("Vegetarian", valueOf(request, Constraint.DIETARY));
        assertEquals("near", valueOf(request, Constraint.DISTANCE));
        assertEquals("dinner", request.getOccasion());
        assertEquals(2.0, request.getMaxPrice());
        assertTrue(request.prefersDistance());
    }

    @Test
    void nullInputProducesAnEmptyRequest() {
        RecommendationRequest request = extractor.extract(null, 0, 0);

        assertEquals("", request.getQuery());
        assertTrue(request.getConstraints().isEmpty());
        assertEquals("", request.getOccasion());
        assertFalse(request.prefersDistance());
        assertEquals(0.0, request.getMaxPrice());
    }

    @Test
    void mapsBudgetThresholdBoundaryToPriceLevels() {
        RecommendationRequest atFifteen = extractor.extract("Restaurants under $15", 0, 0);
        RecommendationRequest atSixteen = extractor.extract("Restaurants under $16", 0, 0);

        assertEquals("$", valueOf(atFifteen, Constraint.BUDGET));
        assertEquals("$$", valueOf(atSixteen, Constraint.BUDGET));
    }

    private static String valueOf(RecommendationRequest request, String type) {
        return request.getConstraints().stream()
                .filter(constraint -> type.equals(constraint.getType()))
                .map(Constraint::getValue)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing constraint: " + type));
    }
}
