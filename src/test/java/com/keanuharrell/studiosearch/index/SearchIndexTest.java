package com.keanuharrell.studiosearch.index;

import com.keanuharrell.studiosearch.dsl.FilterParserFacade;
import com.keanuharrell.studiosearch.dsl.FilterToLuceneQuery;
import org.apache.lucene.search.Query;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchIndexTest {

    private SearchIndex index;

    @BeforeEach
    void setUp() {
        index = new SearchIndex();
        index.index(Map.of(
                "id", "1",
                "title", "Inception",
                "overview", "A thief who steals corporate secrets.",
                "releaseYear", 2010,
                "genres", List.of("Action", "Science Fiction"),
                "productionCompanyIds", List.of("wb"),
                "productionCompanyNames", List.of("Warner Bros. Pictures"),
                SearchIndex.FIELD_TALENT_IDS, List.of("nolan"),
                "castNames", List.of("Leonardo DiCaprio")
        ));
        index.index(Map.of(
                "id", "2",
                "title", "Barbie",
                "overview", "Barbie and Ken.",
                "releaseYear", 2023,
                "genres", List.of("Comedy", "Fantasy"),
                "productionCompanyIds", List.of("wb"),
                "productionCompanyNames", List.of("Warner Bros. Pictures"),
                SearchIndex.FIELD_TALENT_IDS, List.of("gerwig"),
                "castNames", List.of("Margot Robbie")
        ));
    }

    @AfterEach
    void tearDown() throws Exception {
        index.close();
    }

    @Test
    void findsMoviesByTranslatedDslQuery() {
        Query query = FilterToLuceneQuery.translate(FilterParserFacade.parse("genres == 'Science Fiction'"));
        assertEquals(List.of("1"), index.search(query));
    }

    @Test
    void findsMoviesByReleaseYearRange() {
        Query query = FilterToLuceneQuery.translate(FilterParserFacade.parse("releaseYear >= 2020"));
        assertEquals(List.of("2"), index.search(query));
    }

    @Test
    void reverseLookupFindsMoviesReferencingAProductionCompany() {
        List<String> movieIds = index.findMovieIdsByField(SearchIndex.FIELD_PRODUCTION_COMPANY_IDS, "wb");
        assertTrue(movieIds.containsAll(List.of("1", "2")));
    }

    @Test
    void reverseLookupFindsMoviesReferencingATalent() {
        assertEquals(List.of("1"), index.findMovieIdsByField(SearchIndex.FIELD_TALENT_IDS, "nolan"));
    }
}
