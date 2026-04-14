package com.ebookconverter.service.validation;

import com.ebookconverter.model.Book;
import com.ebookconverter.model.ValidationIssue;

import java.util.List;

/**
 * Strategy interface for document validation.
 */
public interface ValidationStrategy {

    /**
     * Validate the given book model and return all issues found.
     * Must not throw — validation errors are returned as {@link ValidationIssue} objects.
     */
    List<ValidationIssue> validate(Book book);

    /**
     * Returns the name of this validator (e.g. "EPUBCheck", "Accessibility").
     */
    String getValidatorName();
}
