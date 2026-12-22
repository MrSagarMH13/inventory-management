package com.ablsoft.inventory.support;

import com.ablsoft.inventory.service.StockAgeCalculator;
import com.ablsoft.inventory.validation.ProductRowValidator;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

public final class TestValidators {

    public static final Validator BEAN_VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private TestValidators() {
    }

    public static ProductRowValidator productRowValidator() {
        return new ProductRowValidator(BEAN_VALIDATOR, new StockAgeCalculator(TestClocks.FIXED));
    }
}
