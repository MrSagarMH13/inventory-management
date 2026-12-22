package com.ablsoft.inventory.validation;

import com.ablsoft.inventory.excel.ExcelColumn;
import com.ablsoft.inventory.excel.ProductRow;
import com.ablsoft.inventory.excel.ProductRow.ProductKey;
import com.ablsoft.inventory.exception.ErrorDetail;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Detects two kinds of duplicates, both inside the file and against stored data:
 * <ul>
 *     <li>{@code DUPLICATE_ROW} / {@code RECORD_EXISTS} – every column is identical</li>
 *     <li>{@code DUPLICATE_KEY} / {@code KEY_CONFLICT} – same SKU + Purchase Date (the unique
 *     key) but other values differ</li>
 * </ul>
 */
@Component
public class DuplicateRecordDetector {

    public static final String DUPLICATE_ROW = "DUPLICATE_ROW";
    public static final String DUPLICATE_KEY = "DUPLICATE_KEY";
    public static final String RECORD_EXISTS = "RECORD_EXISTS";
    public static final String KEY_CONFLICT = "KEY_CONFLICT";

    /** A record already stored in the system, with where it came from. */
    public record ExistingRecord(ProductRow row, String sourceFileName) {
    }

    public List<ErrorDetail> findDuplicatesWithinFile(List<ProductRow> rows) {
        Map<ProductKey, ProductRow> firstByKey = new LinkedHashMap<>();
        List<ErrorDetail> errors = new ArrayList<>();
        for (ProductRow row : rows) {
            ProductRow first = firstByKey.putIfAbsent(row.key(), row);
            if (first == null) {
                continue;
            }
            if (row.sameContentAs(first)) {
                errors.add(error(row, DUPLICATE_ROW,
                        "Row %d is an exact duplicate of row %d.".formatted(row.rowNumber(), first.rowNumber())));
            } else {
                errors.add(error(row, DUPLICATE_KEY,
                        "Row %d has the same Product SKU '%s' and Purchase Date %s as row %d but different values. SKU + Purchase Date must be unique."
                                .formatted(row.rowNumber(), row.sku(), row.purchaseDate(), first.rowNumber())));
            }
        }
        return errors;
    }

    public List<ErrorDetail> findDuplicatesAgainstExisting(List<ProductRow> rows,
                                                           Map<ProductKey, ExistingRecord> existing) {
        List<ErrorDetail> errors = new ArrayList<>();
        for (ProductRow row : rows) {
            ExistingRecord match = existing.get(row.key());
            if (match == null) {
                continue;
            }
            if (row.sameContentAs(match.row())) {
                errors.add(error(row, RECORD_EXISTS,
                        "Row %d already exists in the system (imported from '%s')."
                                .formatted(row.rowNumber(), match.sourceFileName())));
            } else {
                errors.add(error(row, KEY_CONFLICT,
                        "Row %d conflicts with an existing product: SKU '%s' purchased on %s was already imported from '%s' with different values."
                                .formatted(row.rowNumber(), row.sku(), row.purchaseDate(), match.sourceFileName())));
            }
        }
        return errors;
    }

    private static ErrorDetail error(ProductRow row, String code, String message) {
        return new ErrorDetail(row.rowNumber(), ExcelColumn.SKU.header(), ExcelColumn.SKU.field(),
                row.sku() + " / " + row.purchaseDate(), code, message);
    }
}
