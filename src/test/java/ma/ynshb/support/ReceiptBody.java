package ma.ynshb.support;

import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * JSON body of a receipt. {@link #valid()} gives the valid receipt of the spec's examples, and each method returns a
 * changed copy, so tests show only what matters to them.
 */
public final class ReceiptBody {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final Map<String, Object> fields;

    private ReceiptBody(Map<String, Object> fields) {
        this.fields = fields;
    }

    /**
     * Gives a valid receipt: Doliprane 500 mg tablet, batch L001, 100 units expiring on 2027-06-30.
     *
     * @return the receipt
     */
    public static ReceiptBody valid() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("name", "Doliprane");
        fields.put("dosage", "500 mg");
        fields.put("form", "tablet");
        fields.put("batchNumber", "L001");
        fields.put("expiryDate", "2027-06-30");
        fields.put("quantity", 100);
        fields.put("minThreshold", 10);
        fields.put("unitPrice", 1250);
        fields.put("requiresPrescription", false);
        return new ReceiptBody(fields);
    }

    /**
     * Changes one field.
     *
     * @param field field name
     * @param value new value, possibly of the wrong type or {@code null}
     * @return the changed copy
     */
    public ReceiptBody with(String field, Object value) {
        Map<String, Object> copy = new LinkedHashMap<>(fields);
        copy.put(field, value);
        return new ReceiptBody(copy);
    }

    /**
     * Removes one field.
     *
     * @param field field name
     * @return the changed copy
     */
    public ReceiptBody without(String field) {
        Map<String, Object> copy = new LinkedHashMap<>(fields);
        copy.remove(field);
        return new ReceiptBody(copy);
    }

    /**
     * Writes the receipt as JSON.
     *
     * @return the JSON text
     */
    public String toJson() {
        return JSON.writeValueAsString(fields);
    }

    @Override
    public String toString() {
        return toJson();
    }
}
