package com.keanuharrell.studiosearch.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Bundled offline fixture so the project runs immediately with no API key
 * and no network access. Hand-curated, illustrative data - not a live TMDb
 * response - but shaped identically so {@link TmdbMapper} handles both.
 */
public class SampleMovieDataSource implements MovieDataSource {

    private static final String RESOURCE = "/sample-movies.json";

    @Override
    public List<IngestedMovie> load() {
        ObjectMapper mapper = new ObjectMapper();
        try (InputStream in = getClass().getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing bundled resource: " + RESOURCE);
            }
            JsonNode array = mapper.readTree(in);
            List<IngestedMovie> movies = new ArrayList<>();
            for (JsonNode movieJson : array) {
                movies.add(TmdbMapper.map(movieJson));
            }
            return movies;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
