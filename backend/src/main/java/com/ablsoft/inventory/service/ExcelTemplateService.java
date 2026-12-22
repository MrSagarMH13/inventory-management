package com.ablsoft.inventory.service;

/** Produces an empty, correctly formatted import workbook for users to fill in. */
public interface ExcelTemplateService {

    byte[] createTemplate();
}
