package com.keanuharrell.studiosearch;

import com.keanuharrell.studiosearch.domain.MovieRepository;
import com.keanuharrell.studiosearch.domain.ProductionRepository;
import com.keanuharrell.studiosearch.domain.TalentRepository;
import com.keanuharrell.studiosearch.dsl.FilterParserFacade;
import com.keanuharrell.studiosearch.dsl.FilterToLuceneQuery;
import com.keanuharrell.studiosearch.events.EventBus;
import com.keanuharrell.studiosearch.gateway.Gateway;
import com.keanuharrell.studiosearch.index.SearchIndex;
import com.keanuharrell.studiosearch.ingest.IngestedMovie;
import com.keanuharrell.studiosearch.ingest.MovieDataSource;
import com.keanuharrell.studiosearch.ingest.SampleMovieDataSource;
import com.keanuharrell.studiosearch.ingest.TmdbClient;
import com.keanuharrell.studiosearch.ingest.TmdbMovieDataSource;
import com.keanuharrell.studiosearch.model.Credit;
import com.keanuharrell.studiosearch.model.Person;
import com.keanuharrell.studiosearch.model.ProductionCompany;
import com.keanuharrell.studiosearch.reverse.ReverseSearchService;
import com.keanuharrell.studiosearch.reverse.SavedSearch;
import org.apache.lucene.search.Query;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * End-to-end demo wiring every piece together: ingest movies (TMDb or the
 * offline fixture), federate them into search documents, run forward
 * (DSL -> Lucene) searches, then simulate a Production/Talent entity
 * changing and watch the reverse-lookup + reverse-search pipeline react.
 */
public class Main {

    public static void main(String[] args) throws Exception {
        EventBus eventBus = new EventBus();
        MovieRepository movieRepository = new MovieRepository(eventBus);
        ProductionRepository productionRepository = new ProductionRepository(eventBus);
        TalentRepository talentRepository = new TalentRepository(eventBus);
        ReverseSearchService reverseSearchService = new ReverseSearchService();

        try (SearchIndex searchIndex = new SearchIndex()) {
            new Gateway(movieRepository, productionRepository, talentRepository, searchIndex, eventBus,
                    document -> notifySavedSearchMatches(reverseSearchService, document));

            System.out.println("=== Ingesting movies ===");
            List<IngestedMovie> ingestedMovies = selectDataSource().load();
            for (IngestedMovie ingested : ingestedMovies) {
                ingest(movieRepository, productionRepository, talentRepository, ingested);
                System.out.println("Indexed: " + ingested.movie().title() + " (" + safeYear(ingested) + ")");
            }

            // Registered after the initial ingest so the reverse-search demo below
            // is the first time these subscriptions actually fire a notification.
            registerSavedSearches(reverseSearchService);

            System.out.println();
            System.out.println("=== Forward search demo (DSL -> Lucene query) ===");
            runQuery(searchIndex, "genres == 'Science Fiction' AND releaseYear >= 2010");
            runQuery(searchIndex, "productionCompanies == 'Warner Bros. Pictures'");
            runQuery(searchIndex, "NOT (genres == 'Comedy') AND releaseYear < 2015");

            System.out.println();
            System.out.println("=== Reverse lookup + reverse search demo: an entity changes ===");
            Person mostCredited = mostFrequent(ingestedMovies, IngestedMovie::people, Person::id);
            reactToTalentChange(searchIndex, talentRepository, mostCredited);

            ProductionCompany mostCommonCompany =
                    mostFrequent(ingestedMovies, IngestedMovie::productionCompanies, ProductionCompany::id);
            reactToProductionChange(searchIndex, productionRepository, mostCommonCompany);
        }
    }

    private static void ingest(MovieRepository movies, ProductionRepository productions,
                                TalentRepository talents, IngestedMovie ingested) {
        for (ProductionCompany company : ingested.productionCompanies()) {
            productions.saveCompany(company);
            productions.linkMovieToCompany(ingested.movie().id(), company.id());
        }
        for (Person person : ingested.people()) {
            talents.savePerson(person);
        }
        for (Credit credit : ingested.credits()) {
            talents.addCredit(credit);
        }
        movies.save(ingested.movie());
    }

    private static void reactToTalentChange(SearchIndex searchIndex, TalentRepository talentRepository,
                                             Person person) {
        List<String> affected = searchIndex.findMovieIdsByField(SearchIndex.FIELD_TALENT_IDS, person.id());
        System.out.println("Talent record changed: " + person.name() + " (id=" + person.id() + ")");
        System.out.println("  Reverse lookup found " + affected.size() + " movie(s) referencing this person.");
        talentRepository.savePerson(person); // re-publishes the change, triggering Gateway + reverse search
    }

    private static void reactToProductionChange(SearchIndex searchIndex, ProductionRepository productionRepository,
                                                 ProductionCompany company) {
        List<String> affected = searchIndex.findMovieIdsByField(SearchIndex.FIELD_PRODUCTION_COMPANY_IDS, company.id());
        System.out.println("Production record changed: " + company.name() + " (id=" + company.id() + ")");
        System.out.println("  Reverse lookup found " + affected.size() + " movie(s) referencing this company.");
        productionRepository.saveCompany(company); // re-publishes the change, triggering Gateway + reverse search
    }

    private static void runQuery(SearchIndex searchIndex, String filterText) {
        System.out.println("Query: " + filterText);
        Query query = FilterToLuceneQuery.translate(FilterParserFacade.parse(filterText));
        List<String> ids = searchIndex.search(query);
        if (ids.isEmpty()) {
            System.out.println("  (no matches)");
        }
        for (String id : ids) {
            searchIndex.getDocument(id).ifPresent(doc ->
                    System.out.println("  - " + doc.get("title") + " (" + doc.get("releaseYear") + ")"));
        }
    }

    private static void registerSavedSearches(ReverseSearchService reverseSearchService) {
        reverseSearchService.register(new SavedSearch("s1", "Tiffany (Post-Production Coordinator)",
                "genres == 'Science Fiction' AND releaseYear >= 2010"));
        reverseSearchService.register(new SavedSearch("s2", "Studio Finance",
                "productionCompanies == 'Warner Bros. Pictures'"));
    }

    private static void notifySavedSearchMatches(ReverseSearchService reverseSearchService,
                                                  Map<String, Object> document) {
        for (SavedSearch match : reverseSearchService.matchesFor(document)) {
            System.out.println("  [notify] " + match.ownerName() + " <- \"" + match.filterText()
                    + "\" now matches " + document.get("title"));
        }
    }

    private static MovieDataSource selectDataSource() {
        String apiKey = System.getenv("TMDB_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            System.out.println("(No TMDB_API_KEY set - using bundled offline sample data.)");
            return new SampleMovieDataSource();
        }
        System.out.println("(TMDB_API_KEY found - pulling live popular movies from TMDb.)");
        return new TmdbMovieDataSource(new TmdbClient(apiKey));
    }

    private static Object safeYear(IngestedMovie ingested) {
        return ingested.movie().releaseDate() != null ? ingested.movie().releaseDate().getYear() : "?";
    }

    /** Picks the item (by id) that recurs across the most movies - makes the reverse-lookup demo meaningful. */
    private static <T> T mostFrequent(List<IngestedMovie> movies,
                                       Function<IngestedMovie, List<T>> extractor,
                                       Function<T, String> idFn) {
        Map<String, Integer> counts = new HashMap<>();
        Map<String, T> representative = new HashMap<>();
        for (IngestedMovie movie : movies) {
            for (T item : extractor.apply(movie)) {
                String id = idFn.apply(item);
                counts.merge(id, 1, Integer::sum);
                representative.putIfAbsent(id, item);
            }
        }
        String bestId = Collections.max(counts.entrySet(), Map.Entry.comparingByValue()).getKey();
        return representative.get(bestId);
    }
}
