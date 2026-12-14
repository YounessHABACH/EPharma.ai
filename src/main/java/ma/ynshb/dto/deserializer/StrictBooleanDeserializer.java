package ma.ynshb.dto.deserializer;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;

/** Accepts the JSON literals {@code true} and {@code false} only, not strings or numbers. */
public class StrictBooleanDeserializer extends LenientDeserializer<Boolean> {

    @Override
    protected Boolean read(JsonParser parser, JsonToken token) {
        return switch (token) {
            case VALUE_TRUE -> Boolean.TRUE;
            case VALUE_FALSE -> Boolean.FALSE;
            default -> null;
        };
    }
}
