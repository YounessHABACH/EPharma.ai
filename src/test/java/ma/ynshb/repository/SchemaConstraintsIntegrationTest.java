package ma.ynshb.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ma.ynshb.support.AbstractReceiptIntegrationTest;
import ma.ynshb.support.ReceiptBody;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;

/** Last line of defence: the migrated schema itself refuses negative stock and duplicates. */
class SchemaConstraintsIntegrationTest extends AbstractReceiptIntegrationTest {

    @ParameterizedTest(name = "{displayName} [#{index}]")
    @DisplayName("schema-refuses-negative-stock-and-duplicates-test")
    @ValueSource(strings = {
            "UPDATE batches SET quantity = -1",
            "INSERT INTO batches (medication_id, batch_number, expiry_date, quantity)"
                    + " SELECT medication_id, 'l001', expiry_date, 1 FROM batches",
            "INSERT INTO medications (name, dosage, form, min_threshold, unit_price_cents, requires_prescription)"
                    + " VALUES ('DOLIPRANE', '500 MG', 'Tablet', 1, 1, false)",
            "DELETE FROM batches"
    })
    void refusesInconsistentData(String sql) {
        // ARRANGE
        given(ReceiptBody.valid());
        StockState before = stockState();

        // ACT and ASSERT
        assertThatThrownBy(() -> jdbc.update(sql)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(stockState()).isEqualTo(before);
    }
}
