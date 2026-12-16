package foodassistant.server;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonTest {
    @Test
    void parsesAValidObject() {
        Object value = Json.parse("{\"id\":\"1\",\"ok\":true}");

        assertInstanceOf(Map.class, value);
        Map<?, ?> object = (Map<?, ?>) value;
        assertEquals("1", object.get("id"));
        assertEquals(Boolean.TRUE, object.get("ok"));
    }

    @Test
    void rejectsMalformedJson() {
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"id\": }"));
    }
}
