package com.keanuharrell.studiosearch.ingest;

/** Shared by every entry point (CLI demo, Spring Boot API) so they pick data the same way. */
public final class DataSources {

    private DataSources() {
    }

    public static MovieDataSource select() {
        String apiKey = System.getenv("TMDB_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            System.out.println("(No TMDB_API_KEY set - using bundled offline sample data.)");
            return new SampleMovieDataSource();
        }
        System.out.println("(TMDB_API_KEY found - pulling live popular movies from TMDb.)");
        return new TmdbMovieDataSource(new TmdbClient(apiKey));
    }
}
