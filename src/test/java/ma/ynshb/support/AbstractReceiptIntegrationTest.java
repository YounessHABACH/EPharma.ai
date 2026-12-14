package ma.ynshb.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the whole application on a real port and a real PostgreSQL. The database is read through plain SQL, so the
 * checks do not rely on the code under test. Nothing is rolled back: the tables are emptied before each test instead.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, FixedClockConfiguration.class})
public abstract class AbstractReceiptIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected MutableClock clock;

    /** HTTP response with its parsed body. */
    protected record ApiResponse(int status, JsonNode body) {

        /**
         * Lists the fields at fault.
         *
         * @return the distinct names found in the error body
         */
        public List<String> errorFields() {
            return StreamSupport.stream(body.path("errors").spliterator(), false)
                    .map(error -> error.path("field").asString())
                    .distinct()
                    .toList();
        }
    }

    /** Every row of every table. */
    protected record StockState(
            List<Map<String, Object>> medications,
            List<Map<String, Object>> batches,
            List<Map<String, Object>> movements) {
    }

    @BeforeEach
    void resetState() {
        jdbc.execute("TRUNCATE stock_movements, batches, medications");
        clock.reset();
    }

    protected ApiResponse post(ReceiptBody receipt) {
        return post(receipt.toJson());
    }

    protected ApiResponse post(String json) {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/receipts"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            return new ApiResponse(response.statusCode(), JSON.readTree(response.body()));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    /** Records a receipt needed by a test, and fails at once if it is refused. */
    protected void given(ReceiptBody receipt) {
        ApiResponse response = post(receipt);
        assertThat(response.status()).as("setup receipt: %s", response.body()).isIn(200, 201);
    }

    protected StockState stockState() {
        return new StockState(
                jdbc.queryForList("SELECT * FROM medications ORDER BY id"),
                jdbc.queryForList("SELECT * FROM batches ORDER BY id"),
                jdbc.queryForList("SELECT * FROM stock_movements ORDER BY id"));
    }

    protected int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    /** Reads the stock of a batch, found by the exact recorded values. */
    protected int quantityOf(String name, String dosage, String form, String batchNumber) {
        return jdbc.queryForObject("""
                SELECT b.quantity FROM batches b JOIN medications m ON m.id = b.medication_id
                WHERE m.name = ? AND m.dosage = ? AND m.form = ? AND b.batch_number = ?
                """, Integer.class, name, dosage, form, batchNumber);
    }

    protected int quantityOfDoliprane(String batchNumber) {
        return quantityOf("Doliprane", "500 mg", "tablet", batchNumber);
    }

    protected void assertCounts(int medications, int batches, int movements) {
        assertThat(count("medications")).as("medications").isEqualTo(medications);
        assertThat(count("batches")).as("batches").isEqualTo(batches);
        assertThat(count("stock_movements")).as("stock movements").isEqualTo(movements);
    }

    /** Checks that a receipt is refused for exactly these fields, and that no row of any table changes. */
    protected void assertRejected(ReceiptBody receipt, int status, String... fields) {
        StockState before = stockState();
        ApiResponse response = post(receipt);
        assertThat(response.status()).as("%s -> %s", receipt, response.body()).isEqualTo(status);
        assertThat(response.errorFields()).as("fields at fault").containsExactlyInAnyOrder(fields);
        assertThat(stockState()).as("recorded data").isEqualTo(before);
    }

    /** Checks the refusal of an invalid receipt on an empty database, then when the same batch is already recorded. */
    protected void assertInvalidInAnyStockState(ReceiptBody receipt, String... fields) {
        assertRejected(receipt, 400, fields);
        given(ReceiptBody.valid());
        assertRejected(receipt, 400, fields);
    }
}
