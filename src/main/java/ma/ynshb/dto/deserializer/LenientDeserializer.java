package ma.ynshb.dto.deserializer;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/**
 * Reads a malformed value as {@code null} instead of stopping at the first one, so that Bean Validation can report
 * every field at fault together. Use it only on components that also carry {@code @NotNull} or {@code @NotBlank},
 * otherwise the malformed value is silently ignored.
 *
 * @param <T> type of the value
 */
abstract class LenientDeserializer<T> extends ValueDeserializer<T> {

    /**
     * Reads the current JSON value.
     *
     * @param parser  JSON parser positioned on the value
     * @param context deserialization context
     * @return the value, or {@code null} if it is malformed
     */
    @Override
    public final T deserialize(JsonParser parser, DeserializationContext context) {
        JsonToken token = parser.currentToken();
        if (token.isStructStart()) {
            parser.skipChildren();
            return null;
        }
        return read(parser, token);
    }

    /**
     * Converts a scalar JSON value.
     *
     * @param parser JSON parser positioned on the value
     * @param token  type of the value
     * @return the value, or {@code null} if it is malformed
     */
    protected abstract T read(JsonParser parser, JsonToken token);
}
