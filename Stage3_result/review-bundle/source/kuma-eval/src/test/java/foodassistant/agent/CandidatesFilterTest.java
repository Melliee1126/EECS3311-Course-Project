package foodassistant.agent;

import foodassistant.model.Constraint;
import foodassistant.model.Restaurant;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class CandidatesFilterTest {
    private final CandidatesFilter filter = new CandidatesFilter();

    @Test
    void enforcesBudgetAndAvoidanceConstraints() {
        Restaurant affordableItalian = restaurant("1", "Via Roma", "Italian", "$", List.of("pasta"));
        Restaurant porkItalian = restaurant("2", "Pork House", "Italian", "$", List.of("pork"));
        Restaurant expensiveItalian = restaurant("3", "Fine Italian", "Italian", "$$$", List.of("pasta"));

        List<Restaurant> result = filter.filter(
                List.of(affordableItalian, porkItalian, expensiveItalian),
                List.of(
                        new Constraint(Constraint.BUDGET, "$$", 1),
                        new Constraint(Constraint.AVOID, "pork", 1)));

        assertEquals(1, result.size());
        assertSame(affordableItalian, result.get(0));
    }

    @Test
    void relaxesCuisineWhenNoCuisineMatchesButKeepsBudget() {
        Restaurant affordableItalian = restaurant("1", "Via Roma", "Italian", "$", List.of("pasta"));
        Restaurant expensiveThai = restaurant("2", "Thai Place", "Thai", "$$$", List.of("curry"));

        List<Restaurant> result = filter.filter(
                List.of(affordableItalian, expensiveThai),
                List.of(
                        new Constraint(Constraint.CUISINE, "Thai", 2),
                        new Constraint(Constraint.BUDGET, "$$", 1)));

        assertEquals(1, result.size());
        assertSame(affordableItalian, result.get(0));
    }

    private static Restaurant restaurant(String id, String name, String cuisine, String price, List<String> tags) {
        return new Restaurant(id, name, cuisine, "Toronto", null, 4.0, price, "", tags, "OPEN");
    }
}
