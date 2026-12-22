package com.ablsoft.inventory.excel;

/** Result of converting a {@link RawCellValue} to a typed Java value. */
public sealed interface Conversion<T> {

    record Success<T>(T value) implements Conversion<T> {
    }

    record Failure<T>(String code, String message) implements Conversion<T> {
    }

    static <T> Conversion<T> success(T value) {
        return new Success<>(value);
    }

    static <T> Conversion<T> failure(String code, String message) {
        return new Failure<>(code, message);
    }
}
