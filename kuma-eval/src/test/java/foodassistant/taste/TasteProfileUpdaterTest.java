package foodassistant.taste;

import foodassistant.model.UserPreferences;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TasteProfileUpdaterTest {
    @Test
    void explicitTasteSignalBecomesALearnedLike() {
        UserPreferences updated = TasteProfileUpdater.apply(
                UserPreferences.empty(),
                List.of(new ChatPreference.Signal("Italian", 2)),
                List.of(),
                List.of(),
                List.of());

        assertTrue(updated.getLikes().contains("Italian"));
        assertEquals(2, updated.statedScore("Italian"));
    }

    @Test
    void clearingAStatedTasteRemovesItFromTheLearnedLikes() {
        UserPreferences stated = UserPreferences.empty().plusStated(Map.of("Italian", 2));
        UserPreferences learned = TasteProfileUpdater.learn(stated, List.of(), List.of());

        UserPreferences updated = TasteProfileUpdater.apply(
                learned,
                List.of(),
                List.of("Italian"),
                List.of(),
                List.of());

        assertEquals(0, updated.statedScore("Italian"));
        assertFalse(updated.getLikes().contains("Italian"));
    }
}
