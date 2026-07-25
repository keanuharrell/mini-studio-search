package com.keanuharrell.studiosearch.gateway;

import com.keanuharrell.studiosearch.domain.MovieRepository;
import com.keanuharrell.studiosearch.domain.ProductionRepository;
import com.keanuharrell.studiosearch.domain.TalentRepository;
import com.keanuharrell.studiosearch.events.EventBus;
import com.keanuharrell.studiosearch.index.SearchIndex;
import com.keanuharrell.studiosearch.model.Credit;
import com.keanuharrell.studiosearch.model.Movie;
import com.keanuharrell.studiosearch.model.Person;
import com.keanuharrell.studiosearch.model.ProductionCompany;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the reverse-lookup pipeline from the blog's Part 1: a change to a
 * Talent or Production entity (not the Movie itself) must still cause every
 * referencing movie to be rebuilt and reindexed.
 */
class GatewayTest {

    private EventBus eventBus;
    private MovieRepository movies;
    private ProductionRepository productions;
    private TalentRepository talents;
    private SearchIndex searchIndex;

    @BeforeEach
    void setUp() {
        eventBus = new EventBus();
        movies = new MovieRepository(eventBus);
        productions = new ProductionRepository(eventBus);
        talents = new TalentRepository(eventBus);
        searchIndex = new SearchIndex();
        new Gateway(movies, productions, talents, searchIndex, eventBus, doc -> { });

        productions.saveCompany(new ProductionCompany("wb", "Warner Bros. Pictures", "US"));
        talents.savePerson(new Person("nolan", "Christopher Nolan"));

        productions.linkMovieToCompany("inception", "wb");
        productions.linkMovieToCompany("interstellar", "wb");
        talents.addCredit(new Credit("inception", "nolan", "Director", "Directing"));
        talents.addCredit(new Credit("interstellar", "nolan", "Director", "Directing"));

        movies.save(new Movie("inception", "Inception", "...", LocalDate.of(2010, 7, 16), List.of("Action")));
        movies.save(new Movie("interstellar", "Interstellar", "...", LocalDate.of(2014, 11, 5), List.of("Drama")));
    }

    @AfterEach
    void tearDown() throws Exception {
        searchIndex.close();
    }

    @Test
    void talentChangeReindexesEveryMovieTheyAreCreditedOn() {
        talents.savePerson(new Person("nolan", "Christopher Nolan"));

        List<String> affected = searchIndex.findMovieIdsByField(SearchIndex.FIELD_TALENT_IDS, "nolan");
        assertTrue(affected.containsAll(List.of("inception", "interstellar")));
    }

    @Test
    void productionChangeReindexesEveryMovieItProduced() {
        productions.saveCompany(new ProductionCompany("wb", "Warner Bros. Pictures", "US"));

        List<String> affected = searchIndex.findMovieIdsByField(SearchIndex.FIELD_PRODUCTION_COMPANY_IDS, "wb");
        assertTrue(affected.containsAll(List.of("inception", "interstellar")));
    }

    @Test
    void reindexedDocumentContainsJoinedFields() {
        Map<String, Object> doc = searchIndex.getDocument("inception").orElseThrow();
        assertEquals("Inception", doc.get("title"));
        assertEquals(List.of("Warner Bros. Pictures"), doc.get("productionCompanies"));
    }
}
