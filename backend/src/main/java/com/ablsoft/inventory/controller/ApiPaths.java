package com.ablsoft.inventory.controller;

/** Every public route in one place (the frontend mirrors these in api-endpoints.ts). */
public final class ApiPaths {

    public static final String API_V1 = "/api/v1";
    public static final String PRODUCTS = API_V1 + "/products";
    public static final String PRODUCTS_SUMMARY = "/summary";
    public static final String IMPORTS = API_V1 + "/imports";
    public static final String IMPORTS_CHECKSUM = "/checksums/{checksum}";
    public static final String IMPORTS_TEMPLATE = "/template";

    private ApiPaths() {
    }
}
