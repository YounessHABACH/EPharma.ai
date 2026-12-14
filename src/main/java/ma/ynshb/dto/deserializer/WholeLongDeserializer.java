package ma.ynshb.dto.deserializer;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.exc.InputCoercionException;

/** Accepts JSON numbers without a decimal part that fit in {@code long}. */
public class WholeLongDeserializer extends LenientDeserializer<Long> {

    @Override
    protected Long read(JsonParser parser, JsonToken token) {
        if (token != JsonToken.VALUE_NUMBER_INT) {
            return null;
        }
        try {
            return parser.getLongValue();
        } catch (InputCoercionException outOfRange) {
            return null;
        }
    }
}
