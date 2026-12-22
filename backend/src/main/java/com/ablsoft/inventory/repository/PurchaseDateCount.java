package com.ablsoft.inventory.repository;

import java.time.LocalDate;

/** Projection: how many products were purchased on a given date. */
public record PurchaseDateCount(LocalDate purchaseDate, long count) {
}
