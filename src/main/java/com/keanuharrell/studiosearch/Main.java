package com.keanuharrell.studiosearch;

import com.keanuharrell.studiosearch.engine.StudioSearchEngine;
import com.keanuharrell.studiosearch.ingest.DataSources;
import com.keanuharrell.studiosearch.ingest.IngestedMovie;
import com.keanuharrell.studiosearch.model.Person;
import com.keanuharrell.studiosearch.model.ProductionCompany;
import com.keanuharrell.studiosearch.reverse.SavedSearch;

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
        try (StudioSearchEngine engine = new StudioSearchEngine(Main::printMatches)) {
            System.out.println("=== Ingesting movies ===");
            List<IngestedMovie> ingestedMovies = engine.ingest(DataSources.select());
            for (IngestedMovie ingested : ingestedMovies) {
                System.out.println("Indexed: " + ingested.movie().title() + " (" + safeYear(ingested) + ")");
            }

            // Registered after the initial ingest so the reverse-search demo below
            // is the first time these subscriptions actually fire a notification.
            registerSavedSearches(engine);

            System.out.println();
            System.out.println("=== Forward search demo (DSL -> Lucene query) ===");
            runQuery(engine, "genres == 'Science Fiction' AND releaseYear >= 2010");
            runQuery(engine, "productionCompanies == 'Warner Bros. Pictures'");
            runQuery(engine, "NOT (genres == 'Comedy') AND releaseYear < 2015");

            System.out.println();
            System.out.println("=== Reverse lookup + reverse search demo: an entity changes ===");
            Person mostCredited = mostFrequent(ingestedMovies, IngestedMovie::people, Person::id);
            reactToTalentChange(engine, mostCredited);

            ProductionCompany mostCommonCompany =
                    mostFrequent(ingestedMovies, IngestedMovie::productionCompanies, ProductionCompany::id);
            reactToProductionChange(engine, mostCommonCompany);
        }
    }

    private static void reactToTalentChange(StudioSearchEngine engine, Person person) {
        List<String> affected = engine.moviesReferencingTalent(person.id());
        System.out.println("Talent record changed: " + person.name() + " (id=" + person.id() + ")");
        System.out.println("  Reverse lookup found " + affected.size() + " movie(s) referencing this person.");
        engine.updateTalent(person);
    }

    private static void reactToProductionChange(StudioSearchEngine engine, ProductionCompany company) {
        List<String> affected = engine.moviesReferencingProduction(company.id());
        System.out.println("Production record changed: " + company.name() + " (id=" + company.id() + ")");
        System.out.println("  Reverse lookup found " + affected.size() + " movie(s) referencing this company.");
        engine.updateProduction(company);
    }

    private static void runQuery(StudioSearchEngine engine, String filterText) {
        System.out.println("Query: " + filterText);
        List<Map<String, Object>> results = engine.search(filterText);
        if (results.isEmpty()) {
            System.out.println("  (no matches)");
        }
        for (Map<String, Object> doc : results) {
            System.out.println("  - " + doc.get("title") + " (" + doc.get("releaseYear") + ")");
        }
    }

    private static void registerSavedSearches(StudioSearchEngine engine) {
        engine.registerSavedSearch(new SavedSearch("s1", "Tiffany (Post-Production Coordinator)",
                "genres == 'Science Fiction' AND releaseYear >= 2010"));
        engine.registerSavedSearch(new SavedSearch("s2", "Studio Finance",
                "productionCompanies == 'Warner Bros. Pictures'"));
    }

    private static void printMatches(Map<String, Object> document, List<SavedSearch> matches) {
        for (SavedSearch match : matches) {
            System.out.println("  [notify] " + match.ownerName() + " <- \"" + match.filterText()
                    + "\" now matches " + document.get("title"));
        }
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
