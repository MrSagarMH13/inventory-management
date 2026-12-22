package com.ablsoft.inventory.excel;

/**
 * Library-independent view of a cell after formula evaluation. Modelled as a sealed
 * hierarchy so converters handle every case exhaustively via pattern matching.
 */
public sealed interface RawCellValue {

    record Blank() implements RawCellValue {
    }

    record Text(String value) implements RawCellValue {
    }

    record Numeric(double value, boolean dateFormatted) implements RawCellValue {
    }

    record Bool(boolean value) implements RawCellValue {
    }

    /** The cell holds an Excel error (#DIV/0!, #REF!...) or its formula could not be evaluated. */
    record Failed(String code, String message) implements RawCellValue {
    }

    Blank BLANK = new Blank();

    default boolean isBlank() {
        return this instanceof Blank || (this instanceof Text(String value) && value.isBlank());
    }
}
