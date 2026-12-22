package com.ablsoft.inventory.validation;

import com.ablsoft.inventory.excel.ProductRow;
import com.ablsoft.inventory.exception.ErrorDetail;
import com.ablsoft.inventory.validation.DuplicateRecordDetector.ExistingRecord;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DuplicateRecordDetectorTest {

    private static final LocalDate D1 = LocalDate.of(2026, 1, 1);
    private static final LocalDate D2 = LocalDate.of(2026, 1, 2);

    private final DuplicateRecordDetector detector = new DuplicateRecordDetector();

    private static ProductRow row(int number, String sku, LocalDate date, String name) {
        return new ProductRow(number, sku, name, "Cat", date, new BigDecimal("9.99"), 5);
    }

    @Test
    void noDuplicates() {
        List<ProductRow> rows = List.of(row(2, "A", D1, "x"), row(3, "A", D2, "x"), row(4, "B", D1, "x"));

        assertThat(detector.findDuplicatesWithinFile(rows)).isEmpty();
        assertThat(detector.findDuplicatesAgainstExisting(rows, Map.of())).isEmpty();
    }

    @Test
    void exactDuplicateRowsWithinFile() {
        List<ErrorDetail> errors = detector.findDuplicatesWithinFile(
                List.of(row(2, "A", D1, "x"), row(3, "B", D1, "x"), row(4, "A", D1, "x")));

        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.row()).isEqualTo(4);
            assertThat(e.code()).isEqualTo(DuplicateRecordDetector.DUPLICATE_ROW);
            assertThat(e.message()).isEqualTo("Row 4 is an exact duplicate of row 2.");
        });
    }

    @Test
    void sameKeyDifferentValuesWithinFile() {
        List<ErrorDetail> errors = detector.findDuplicatesWithinFile(List.of(row(2, "A", D1, "x"), row(3, "A", D1, "y")));

        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.code()).isEqualTo(DuplicateRecordDetector.DUPLICATE_KEY);
            assertThat(e.message()).contains("as row 2", "must be unique");
        });
    }

    @Test
    void everyRepeatIsReportedAgainstTheFirstOccurrence() {
        List<ErrorDetail> errors = detector.findDuplicatesWithinFile(
                List.of(row(2, "A", D1, "x"), row(3, "A", D1, "x"), row(4, "A", D1, "z")));

        assertThat(errors).extracting(ErrorDetail::row, ErrorDetail::code).containsExactly(
                org.assertj.core.groups.Tuple.tuple(3, DuplicateRecordDetector.DUPLICATE_ROW),
                org.assertj.core.groups.Tuple.tuple(4, DuplicateRecordDetector.DUPLICATE_KEY));
    }

    @Test
    void existingRecords() {
        ProductRow stored = row(0, "A", D1, "x");
        ProductRow storedB = row(0, "B", D1, "x");
        Map<ProductRow.ProductKey, ExistingRecord> existing = Map.of(
                stored.key(), new ExistingRecord(stored, "first.xlsx"),
                storedB.key(), new ExistingRecord(storedB, "first.xlsx"));

        List<ErrorDetail> errors = detector.findDuplicatesAgainstExisting(
                List.of(row(2, "A", D1, "x"), row(3, "B", D1, "changed"), row(4, "C", D1, "x")), existing);

        assertThat(errors).extracting(ErrorDetail::row, ErrorDetail::code).containsExactly(
                org.assertj.core.groups.Tuple.tuple(2, DuplicateRecordDetector.RECORD_EXISTS),
                org.assertj.core.groups.Tuple.tuple(3, DuplicateRecordDetector.KEY_CONFLICT));
        assertThat(errors.getFirst().message()).contains("first.xlsx");
    }
}
