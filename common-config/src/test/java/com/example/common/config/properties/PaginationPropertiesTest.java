package com.example.common.config.properties;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaginationPropertiesTest {

    @Test
    void validate_WithDefaultValues_DoesNotThrow() {
        PaginationProperties properties = new PaginationProperties();
        assertDoesNotThrow(properties::validate);
    }

    @Test
    void validate_WithMinPageSizeLessThanOne_ThrowsIllegalArgumentException() {
        PaginationProperties properties = new PaginationProperties();
        properties.setMinPageSize(0);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, properties::validate);
        assertTrue(ex.getMessage().contains("minPageSize must be at least 1"));
    }

    @Test
    void validate_WithMaxPageSizeLessThanMinPageSize_ThrowsIllegalArgumentException() {
        PaginationProperties properties = new PaginationProperties();
        properties.setMinPageSize(10);
        properties.setMaxPageSize(5);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, properties::validate);
        assertTrue(ex.getMessage().contains("maxPageSize must be >= minPageSize"));
    }

    @Test
    void validate_WithDefaultPageSizeOutOfRange_ThrowsIllegalArgumentException() {
        PaginationProperties properties = new PaginationProperties();
        properties.setMinPageSize(5);
        properties.setMaxPageSize(50);
        properties.setDefaultPageSize(3);

        IllegalArgumentException exBelow = assertThrows(IllegalArgumentException.class, properties::validate);
        assertTrue(exBelow.getMessage().contains("defaultPageSize (3) must be between minPageSize (5) and maxPageSize (50)"));

        properties.setDefaultPageSize(60);
        IllegalArgumentException exAbove = assertThrows(IllegalArgumentException.class, properties::validate);
        assertTrue(exAbove.getMessage().contains("defaultPageSize (60) must be between minPageSize (5) and maxPageSize (50)"));
    }
}