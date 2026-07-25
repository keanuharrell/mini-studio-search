package com.keanuharrell.studiosearch.reverse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Percolator-equivalent: given a changed document, which saved searches now match it. */
class ReverseSearchServiceTest {

    private final ReverseSearchService service = new ReverseSearchService();

    @BeforeEach
    void setUp() {
        service.register(new SavedSearch("s1", "Tiffany",
                "genres == 'Science Fiction' AND releaseYear >= 2010"));
        service.register(new SavedSearch("s2", "Studio Finance",
                "productionCompanies == 'Warner Bros. Pictures'"));
    }

    @Test
    void returnsOnlySavedSearchesThatMatchTheDocument() {
        Map<String, Object> document = Map.of(
                "title", "Inception",
                "releaseYear", 2010,
                "genres", List.of("Science Fiction"),
                "productionCompanyNames", List.of("Warner Bros. Pictures")
        );

        List<SavedSearch> matches = service.matchesFor(document);

        assertEquals(2, matches.size());
        assertTrue(matches.stream().anyMatch(s -> s.id().equals("s1")));
        assertTrue(matches.stream().anyMatch(s -> s.id().equals("s2")));
    }

    @Test
    void excludesSavedSearchesThatDoNotMatch() {
        Map<String, Object> document = Map.of(
                "title", "Barbie",
                "releaseYear", 2023,
                "genres", List.of("Comedy"),
                "productionCompanyNames", List.of("Mattel")
        );

        assertEquals(List.of(), service.matchesFor(document));
    }
}
