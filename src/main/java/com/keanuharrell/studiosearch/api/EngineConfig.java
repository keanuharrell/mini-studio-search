package com.keanuharrell.studiosearch.api;

import com.keanuharrell.studiosearch.engine.StudioSearchEngine;
import com.keanuharrell.studiosearch.ingest.DataSources;
import com.keanuharrell.studiosearch.reverse.SavedSearch;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Builds the same StudioSearchEngine the CLI demo uses, ingesting once at startup. */
@Configuration
public class EngineConfig {

    @Bean(destroyMethod = "close")
    public StudioSearchEngine studioSearchEngine() {
        StudioSearchEngine engine = new StudioSearchEngine((document, matches) ->
                matches.forEach(match -> System.out.println(
                        "[notify] " + match.ownerName() + " <- \"" + match.filterText()
                                + "\" now matches " + document.get("title"))));

        System.out.println("=== Ingesting movies for the API ===");
        engine.ingest(DataSources.select());

        engine.registerSavedSearch(new SavedSearch("s1", "Tiffany (Post-Production Coordinator)",
                "genres == 'Science Fiction' AND releaseYear >= 2010"));
        engine.registerSavedSearch(new SavedSearch("s2", "Studio Finance",
                "productionCompanies == 'Warner Bros. Pictures'"));

        return engine;
    }
}
