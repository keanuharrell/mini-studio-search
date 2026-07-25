package com.keanuharrell.studiosearch.ingest;

import java.util.ArrayList;
import java.util.List;

/** Pulls a small page of currently-popular movies live from TMDb. */
public class TmdbMovieDataSource implements MovieDataSource {

    private static final int MOVIE_LIMIT = 6;

    private final TmdbClient client;

    public TmdbMovieDataSource(TmdbClient client) {
        this.client = client;
    }

    @Override
    public List<IngestedMovie> load() {
        List<IngestedMovie> movies = new ArrayList<>();
        for (Integer movieId : client.popularMovieIds(1)) {
            if (movies.size() >= MOVIE_LIMIT) {
                break;
            }
            movies.add(TmdbMapper.map(client.fetchMovieWithCredits(movieId)));
        }
        return movies;
    }
}
