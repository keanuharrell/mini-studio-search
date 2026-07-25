package com.keanuharrell.studiosearch.domain;

import com.keanuharrell.studiosearch.events.DomainEvent;
import com.keanuharrell.studiosearch.events.EntityType;
import com.keanuharrell.studiosearch.events.EventBus;
import com.keanuharrell.studiosearch.model.Movie;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Stand-in for the "Movie" domain service (its own DGS in the real architecture). */
public class MovieRepository {

    private final Map<String, Movie> movies = new ConcurrentHashMap<>();
    private final EventBus eventBus;

    public MovieRepository(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    public void save(Movie movie) {
        movies.put(movie.id(), movie);
        eventBus.publish(new DomainEvent(EntityType.MOVIE, movie.id()));
    }

    public Optional<Movie> find(String id) {
        return Optional.ofNullable(movies.get(id));
    }

    public Collection<Movie> all() {
        return movies.values();
    }
}
