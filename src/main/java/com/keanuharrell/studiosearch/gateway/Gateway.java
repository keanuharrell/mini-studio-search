package com.keanuharrell.studiosearch.gateway;

import com.keanuharrell.studiosearch.domain.MovieRepository;
import com.keanuharrell.studiosearch.domain.ProductionRepository;
import com.keanuharrell.studiosearch.domain.TalentRepository;
import com.keanuharrell.studiosearch.events.DomainEvent;
import com.keanuharrell.studiosearch.events.EventBus;
import com.keanuharrell.studiosearch.index.SearchIndex;
import com.keanuharrell.studiosearch.model.Credit;
import com.keanuharrell.studiosearch.model.Movie;
import com.keanuharrell.studiosearch.model.Person;
import com.keanuharrell.studiosearch.model.ProductionCompany;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The local equivalent of the federated GraphQL gateway: it is the only
 * component that knows how to join Movie + Production + Talent into one
 * flattened, searchable document.
 *
 * On a MOVIE event it just rebuilds that one movie. On a PRODUCTION or TALENT
 * event (an entity change, not a new link) it does not know which movies are
 * affected directly - exactly the "reverse lookup" problem from the blog - so
 * it asks the search index itself, the same trick the real pipeline uses.
 */
public class Gateway {

    private final MovieRepository movies;
    private final ProductionRepository productions;
    private final TalentRepository talents;
    private final SearchIndex searchIndex;
    private final Consumer<Map<String, Object>> onDocumentIndexed;

    public Gateway(MovieRepository movies,
                   ProductionRepository productions,
                   TalentRepository talents,
                   SearchIndex searchIndex,
                   EventBus eventBus,
                   Consumer<Map<String, Object>> onDocumentIndexed) {
        this.movies = movies;
        this.productions = productions;
        this.talents = talents;
        this.searchIndex = searchIndex;
        this.onDocumentIndexed = onDocumentIndexed;
        eventBus.subscribe(this::onEvent);
    }

    private void onEvent(DomainEvent event) {
        switch (event.entityType()) {
            case MOVIE -> reindexMovie(event.entityId());
            case PRODUCTION -> searchIndex
                    .findMovieIdsByField(SearchIndex.FIELD_PRODUCTION_COMPANY_IDS, event.entityId())
                    .forEach(this::reindexMovie);
            case TALENT -> searchIndex
                    .findMovieIdsByField(SearchIndex.FIELD_TALENT_IDS, event.entityId())
                    .forEach(this::reindexMovie);
        }
    }

    /** Joins Movie + its Production companies + its Talent credits into one document. */
    public void reindexMovie(String movieId) {
        Movie movie = movies.find(movieId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown movie: " + movieId));

        List<ProductionCompany> companies = productions.companiesForMovie(movieId);
        List<Credit> credits = talents.creditsForMovie(movieId);

        List<String> castIds = credits.stream()
                .filter(c -> "Acting".equals(c.department()))
                .map(Credit::personId)
                .toList();

        List<String> castNames = castIds.stream()
                .map(id -> talents.findPerson(id).map(Person::name).orElse(null))
                .filter(Objects::nonNull)
                .toList();

        // Everyone credited, cast or crew - broader than "cast" so a change to a
        // director or writer still triggers reverse-lookup for this movie.
        List<String> talentIds = credits.stream()
                .map(Credit::personId)
                .distinct()
                .toList();

        Map<String, Object> document = new LinkedHashMap<>();
        document.put("id", movie.id());
        document.put("title", movie.title());
        document.put("overview", movie.overview());
        document.put("releaseYear", movie.releaseDate() != null ? movie.releaseDate().getYear() : 0);
        document.put("genres", movie.genres());
        document.put("productionCompanyIds", companies.stream().map(ProductionCompany::id).toList());
        document.put("productionCompanyNames", companies.stream().map(ProductionCompany::name).toList());
        document.put(SearchIndex.FIELD_TALENT_IDS, talentIds);
        document.put("castNames", castNames);

        searchIndex.index(document);
        onDocumentIndexed.accept(document);
    }
}
