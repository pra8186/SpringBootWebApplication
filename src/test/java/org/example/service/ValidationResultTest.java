package org.example.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ValidationResult}.
 */
class ValidationResultTest {

    @Test
    void completeResult_isCompleteTrue() {
        ValidationResult result = new ValidationResult(
                List.of("NAME", "EMAIL"), List.of(), true);

        assertTrue(result.isComplete());
        assertTrue(result.getMissingTypes().isEmpty());
        assertEquals(2, result.getPresentTypes().size());
    }

    @Test
    void incompleteResult_isCompleteFalse() {
        ValidationResult result = new ValidationResult(
                List.of("NAME"), List.of("EMAIL", "PASSWORD"), false);

        assertFalse(result.isComplete());
        assertEquals(1, result.getPresentTypes().size());
        assertEquals(2, result.getMissingTypes().size());
    }

    @Test
    void emptyResult_allMissing() {
        ValidationResult result = new ValidationResult(
                List.of(), List.of("NAME", "EMAIL", "PASSWORD", "PROFILE_TYPE"), false);

        assertFalse(result.isComplete());
        assertTrue(result.getPresentTypes().isEmpty());
        assertEquals(4, result.getMissingTypes().size());
    }

    @Test
    void toString_containsAllFields() {
        ValidationResult result = new ValidationResult(
                List.of("NAME"), List.of("EMAIL"), false);

        String str = result.toString();
        assertTrue(str.contains("complete=false"));
        assertTrue(str.contains("NAME"));
        assertTrue(str.contains("EMAIL"));
    }
}
