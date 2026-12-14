package ma.ynshb.dto.deserializer;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;

/** Accepts JSON strings only. */
public class TextDeserializer extends LenientDeserializer<String> {

    @Override
    protected String read(JsonParser parser, JsonToken token) {
        return token == JsonToken.VALUE_STRING ? parser.getString() : null;
    }
}
