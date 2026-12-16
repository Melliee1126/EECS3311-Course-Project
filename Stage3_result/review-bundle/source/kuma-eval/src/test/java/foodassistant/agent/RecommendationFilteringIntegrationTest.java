package foodassistant.agent;

import foodassistant.model.RecommendationRequest;
import foodassistant.model.Restaurant;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class RecommendationFilteringIntegrationTest {
    @Test
    void extractedRequestConstraintsFilterRestaurantCandidatesTogether() {
        ConstraintExtractor extractor = new ConstraintExtractor();
        CandidatesFilter filter = new CandidatesFilter();
        RecommendationRequest request = extractor.extract(
                "Find vegetarian Italian restaurants under $30 for dinner",
                43.70,
                -79.38);

        Restaurant matching = restaurant("1", "Green Table", "Italian", "$$", List.of("vegetarian"));
        Restaurant wrongDiet = restaurant("2", "Meat Table", "Italian", "$$", List.of("beef"));
        Restaurant overBudget = restaurant("3", "Pricey Green", "Italian", "$$$", List.of("vegetarian"));

        List<Restaurant> results = filter.filter(
                List.of(matching, wrongDiet, overBudget),
                request.getConstraints());

        assertEquals(1, results.size());
        assertSame(matching, results.get(0));
    }

    private static Restaurant restaurant(String id, String name, String cuisine, String price, List<String> tags) {
        return new Restaurant(id, name, cuisine, "Toronto", null, 4.0, price, "", tags, "OPEN");
    }
}
