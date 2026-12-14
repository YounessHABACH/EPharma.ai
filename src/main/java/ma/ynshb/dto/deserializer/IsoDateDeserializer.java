package ma.ynshb.dto.deserializer;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;

/** Accepts existing dates written as {@code YYYY-MM-DD} only. */
public class IsoDateDeserializer extends LenientDeserializer<LocalDate> {

    private static final int ISO_DATE_LENGTH = "YYYY-MM-DD".length();

    @Override
    protected LocalDate read(JsonParser parser, JsonToken token) {
        // The ISO parser also accepts signed years of more than four digits, which the length rules out.
        if (token != JsonToken.VALUE_STRING || parser.getString().length() != ISO_DATE_LENGTH) {
            return null;
        }
        try {
            return LocalDate.parse(parser.getString());
        } catch (DateTimeParseException notADate) {
            return null;
        }
    }
}
