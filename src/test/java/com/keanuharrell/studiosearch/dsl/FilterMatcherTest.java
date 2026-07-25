package com.keanuharrell.studiosearch.dsl;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilterMatcherTest {

    private final Map<String, Object> document = Map.of(
            "title", "Inception",
            "releaseYear", 2010,
            "genres", List.of("Action", "Science Fiction", "Adventure"),
            "productionCompanyNames", List.of("Warner Bros. Pictures", "Legendary Pictures", "Syncopy"),
            "castNames", List.of("Leonardo DiCaprio", "Joseph Gordon-Levitt")
    );

    private boolean evaluate(String filter) {
        return FilterMatcher.matches(FilterParserFacade.parse(filter), document);
    }

    @Test
    void matchesSimpleEquality() {
        assertTrue(evaluate("genres == 'Science Fiction'"));
        assertFalse(evaluate("genres == 'Comedy'"));
    }

    @Test
    void matchesNumericComparison() {
        assertTrue(evaluate("releaseYear >= 2000"));
        assertFalse(evaluate("releaseYear > 2010"));
    }

    @Test
    void matchesAndOrNotWithParentheses() {
        assertTrue(evaluate("genres == 'Action' AND releaseYear == 2010"));
        assertTrue(evaluate("genres == 'Comedy' OR productionCompanies == 'Warner Bros. Pictures'"));
        assertTrue(evaluate("NOT (genres == 'Comedy')"));
        assertFalse(evaluate("NOT (genres == 'Action') AND releaseYear == 2010"));
    }

    @Test
    void resolvesFieldAliasesForDslFriendlyNames() {
        assertTrue(evaluate("cast == 'Leonardo DiCaprio'"));
        assertTrue(evaluate("productionCompanies == 'Syncopy'"));
    }

    @Test
    void rejectsInvalidSyntax() {
        assertThrows(IllegalArgumentException.class, () -> evaluate("genres === 'Comedy'"));
    }
}
