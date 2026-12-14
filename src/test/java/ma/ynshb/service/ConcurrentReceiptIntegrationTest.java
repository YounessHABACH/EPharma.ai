package ma.ynshb.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import ma.ynshb.support.AbstractReceiptIntegrationTest;
import ma.ynshb.support.ReceiptBody;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * AC-9 and E17: simultaneous receipts, sent over HTTP from several threads and committed in separate transactions. The
 * repeated tests race freely. The "overlap" tests hold a database lock until both requests are waiting inside their
 * transactions, so the overlap is certain rather than probable.
 */
class ConcurrentReceiptIntegrationTest extends AbstractReceiptIntegrationTest {

    private static final int REPETITIONS = 50;
    private static final String INSERT_DOLIPRANE = """
            INSERT INTO medications (name, dosage, form, min_threshold, unit_price_cents, requires_prescription)
            VALUES ('Doliprane', '500 mg', 'tablet', 10, 1250, false)
            """;

    private final ExecutorService threads = Executors.newFixedThreadPool(6);

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void stopThreads() {
        threads.shutdownNow();
    }

    @RepeatedTest(value = REPETITIONS, name = "{displayName} {currentRepetition}/{totalRepetitions}")
    @DisplayName("ac-9-e17-simultaneous-receipts-of-existing-batch-test")
    void countsSimultaneousReceiptsOfExistingBatch() throws Exception {
        // ARRANGE
        given(ReceiptBody.valid());

        // ACT
        List<Integer> statuses = statusesOf(sendTogether(10, 20));

        // ASSERT
        assertThat(statuses).containsExactly(200, 200);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(130);
        assertCounts(1, 1, 3);
    }

    @RepeatedTest(value = REPETITIONS, name = "{displayName} {currentRepetition}/{totalRepetitions}")
    @DisplayName("ac-9-e17-simultaneous-first-receipts-of-unknown-medication-test")
    void countsSimultaneousFirstReceiptsOfUnknownMedication() throws Exception {
        // ARRANGE: the database is empty

        // ACT
        List<Integer> statuses = statusesOf(sendTogether(10, 20));

        // ASSERT
        assertThat(statuses).containsExactlyInAnyOrder(201, 200);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(30);
        assertCounts(1, 1, 2);
    }

    @RepeatedTest(value = REPETITIONS, name = "{displayName} {currentRepetition}/{totalRepetitions}")
    @DisplayName("e17-simultaneous-receipts-of-new-batch-of-known-medication-test")
    void countsSimultaneousReceiptsOfNewBatchOfKnownMedication() throws Exception {
        // ARRANGE
        given(ReceiptBody.valid().with("batchNumber", "L000"));

        // ACT
        List<Integer> statuses = statusesOf(sendTogether(10, 20));

        // ASSERT
        assertThat(statuses).containsExactlyInAnyOrder(201, 200);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(30);
        assertThat(quantityOfDoliprane("L000")).isEqualTo(100);
        assertCounts(1, 2, 3);
    }

    @RepeatedTest(value = 20, name = "{displayName} {currentRepetition}/{totalRepetitions}")
    @DisplayName("e17-six-simultaneous-first-receipts-test")
    void countsSixSimultaneousFirstReceipts() throws Exception {
        // ARRANGE: the database is empty

        // ACT
        List<Integer> statuses = statusesOf(sendTogether(1, 2, 4, 8, 16, 32));

        // ASSERT
        assertThat(statuses).containsExactlyInAnyOrder(201, 200, 200, 200, 200, 200);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(63);
        assertCounts(1, 1, 6);
    }

    @Test
    @DisplayName("ac-9-e17-guaranteed-overlap-on-existing-batch-test")
    void countsOverlappingReceiptsOfExistingBatch() throws Exception {
        // ARRANGE
        given(ReceiptBody.valid());

        // ACT
        List<Integer> statuses;
        try (Connection blocker = openTransaction("SELECT 1 FROM medications m JOIN batches b ON b.medication_id = m.id"
                + " FOR UPDATE")) {
            List<Future<ApiResponse>> receipts = sendTogether(10, 20);
            awaitBlockedRequests(2);
            blocker.commit();
            statuses = statusesOf(receipts);
        }

        // ASSERT
        assertThat(statuses).containsExactly(200, 200);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(130);
        assertCounts(1, 1, 3);
    }

    @Test
    @DisplayName("ac-9-e17-guaranteed-overlap-on-unknown-medication-test")
    void countsOverlappingFirstReceiptsOfUnknownMedication() throws Exception {
        // ARRANGE: another transaction is creating the medication, then gives up

        // ACT
        List<Integer> statuses;
        try (Connection blocker = openTransaction(INSERT_DOLIPRANE)) {
            List<Future<ApiResponse>> receipts = sendTogether(10, 20);
            awaitBlockedRequests(2);
            blocker.rollback();
            statuses = statusesOf(receipts);
        }

        // ASSERT
        assertThat(statuses).containsExactlyInAnyOrder(201, 200);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(30);
        assertCounts(1, 1, 2);
    }

    @Test
    @DisplayName("e17-medication-created-meanwhile-is-reused-test")
    void reusesMedicationCreatedMeanwhile() throws Exception {
        // ARRANGE: another transaction is creating the medication, and succeeds

        // ACT
        List<Integer> statuses;
        try (Connection blocker = openTransaction(INSERT_DOLIPRANE)) {
            List<Future<ApiResponse>> receipts = sendTogether(10, 20);
            awaitBlockedRequests(2);
            blocker.commit();
            statuses = statusesOf(receipts);
        }

        // ASSERT
        assertThat(statuses).containsExactlyInAnyOrder(201, 200);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(30);
        assertCounts(1, 1, 2);
    }

    /** Sends one receipt of batch L001 per quantity, each from its own thread, all released at the same moment. */
    private List<Future<ApiResponse>> sendTogether(int... quantities) {
        CyclicBarrier start = new CyclicBarrier(quantities.length);
        List<Future<ApiResponse>> responses = new ArrayList<>();
        for (int quantity : quantities) {
            ReceiptBody receipt = ReceiptBody.valid().with("quantity", quantity);
            responses.add(threads.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return post(receipt);
            }));
        }
        return responses;
    }

    private static List<Integer> statusesOf(List<Future<ApiResponse>> responses) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        for (Future<ApiResponse> response : responses) {
            statuses.add(response.get(30, TimeUnit.SECONDS).status());
        }
        return statuses;
    }

    private Connection openTransaction(String sql) throws SQLException {
        Connection connection = dataSource.getConnection();
        connection.setAutoCommit(false);
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
        return connection;
    }

    /** Waits until this many database sessions are blocked by a lock. */
    private void awaitBlockedRequests(int expected) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (blockedSessions() < expected) {
            assertThat(System.nanoTime()).as("both requests should be waiting for the lock").isLessThan(deadline);
            TimeUnit.MILLISECONDS.sleep(20);
        }
    }

    private int blockedSessions() {
        return jdbc.queryForObject("SELECT count(*) FROM pg_stat_activity WHERE datname = current_database()"
                + " AND cardinality(pg_blocking_pids(pid)) > 0", Integer.class);
    }
}
