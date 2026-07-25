package com.keanuharrell.studiosearch.ingest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Pulls several pages of currently-popular movies live from TMDb. Fetching
 * each movie's details+credits is an independent, I/O-bound HTTP call, so
 * this fans them out across virtual threads (Java 21) instead of doing them
 * one at a time - dozens of concurrent blocking calls without needing a
 * thread pool sized by hand.
 */
public class TmdbMovieDataSource implements MovieDataSource {

    private static final int DEFAULT_PAGES = 3; // TMDb returns ~20 movies per page

    private final TmdbClient client;
    private final int pages;

    public TmdbMovieDataSource(TmdbClient client) {
        this(client, DEFAULT_PAGES);
    }

    public TmdbMovieDataSource(TmdbClient client, int pages) {
        this.client = client;
        this.pages = pages;
    }

    @Override
    public List<IngestedMovie> load() {
        List<Integer> movieIds = new ArrayList<>();
        for (int page = 1; page <= pages; page++) {
            movieIds.addAll(client.popularMovieIds(page));
        }

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<IngestedMovie>> futures = movieIds.stream()
                    .map(id -> executor.submit(() -> TmdbMapper.map(client.fetchMovieWithCredits(id))))
                    .toList();

            List<IngestedMovie> movies = new ArrayList<>();
            for (Future<IngestedMovie> future : futures) {
                movies.add(future.get());
            }
            return movies;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while ingesting from TMDb", e);
        } catch (ExecutionException e) {
            throw new RuntimeException("Failed ingesting from TMDb", e.getCause());
        }
    }
}
