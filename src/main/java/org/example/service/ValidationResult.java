package org.example.service;

import java.util.List;
import java.util.Set;

/**
 * Result of validating whether a user has all required record fields populated.
 *
 * <p>Contains the list of present types, missing types, and a boolean
 * indicating whether the profile is complete.
 */
public class ValidationResult {

    private final List<String> presentTypes;
    private final List<String> missingTypes;
    private final boolean complete;

    /**
     * @param presentTypes fields that are populated
     * @param missingTypes fields that are missing or blank
     * @param complete     {@code true} if no required fields are missing
     */
    public ValidationResult(List<String> presentTypes, List<String> missingTypes, boolean complete) {
        this.presentTypes = presentTypes;
        this.missingTypes = missingTypes;
        this.complete = complete;
    }

    /** @return list of record types that are present and valid */
    public List<String> getPresentTypes() {
        return presentTypes;
    }

    /** @return list of record types that are missing or blank */
    public List<String> getMissingTypes() {
        return missingTypes;
    }

    /** @return {@code true} if every required record type is present */
    public boolean isComplete() {
        return complete;
    }

    @Override
    public String toString() {
        return "ValidationResult{complete=" + complete
                + ", present=" + presentTypes
                + ", missing=" + missingTypes + "}";
    }
}
