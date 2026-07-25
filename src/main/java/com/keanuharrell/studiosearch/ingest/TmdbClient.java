package com.keanuharrell.studiosearch.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

/** Thin client for the free TMDb v3 API (https://www.themoviedb.org/documentation/api). */
public class TmdbClient {

    private static final String BASE_URL = "https://api.themoviedb.org/3";

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String apiKey;

    public TmdbClient(String apiKey) {
        this.apiKey = apiKey;
    }

    public List<Integer> popularMovieIds(int page) {
        JsonNode root = get(BASE_URL + "/movie/popular?api_key=" + apiKey + "&page=" + page);
        List<Integer> ids = new ArrayList<>();
        for (JsonNode movie : root.path("results")) {
            ids.add(movie.get("id").asInt());
        }
        return ids;
    }

    /** Movie details plus cast/crew in one call via TMDb's append_to_response. */
    public JsonNode fetchMovieWithCredits(int movieId) {
        return get(BASE_URL + "/movie/" + movieId + "?api_key=" + apiKey + "&append_to_response=credits");
    }

    private JsonNode get(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("TMDb request failed (" + response.statusCode() + "): " + url);
            }
            return mapper.readTree(response.body());
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException("Failed calling TMDb: " + url, e);
        }
    }
}
