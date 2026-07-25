package com.keanuharrell.studiosearch.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import com.keanuharrell.studiosearch.model.Credit;
import com.keanuharrell.studiosearch.model.Movie;
import com.keanuharrell.studiosearch.model.Person;
import com.keanuharrell.studiosearch.model.ProductionCompany;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Maps a single TMDb "movie details with credits" JSON payload (real API
 * response shape, {@code append_to_response=credits}) into our domain
 * model. Used identically whether the JSON came from the live API or the
 * bundled offline fixture, since both share the same shape.
 */
public final class TmdbMapper {

    private static final int MAX_CAST_MEMBERS = 10;

    private TmdbMapper() {
    }

    public static IngestedMovie map(JsonNode movieJson) {
        String movieId = movieJson.get("id").asText();
        Movie movie = new Movie(
                movieId,
                movieJson.get("title").asText(),
                movieJson.path("overview").asText(""),
                parseDate(movieJson.path("release_date").asText(null)),
                names(movieJson.path("genres"))
        );

        List<ProductionCompany> companies = new ArrayList<>();
        for (JsonNode company : movieJson.path("production_companies")) {
            companies.add(new ProductionCompany(
                    company.get("id").asText(),
                    company.get("name").asText(),
                    company.path("origin_country").asText("")
            ));
        }

        List<Person> people = new ArrayList<>();
        List<Credit> credits = new ArrayList<>();

        int castCount = 0;
        for (JsonNode member : movieJson.path("credits").path("cast")) {
            if (castCount++ >= MAX_CAST_MEMBERS) {
                break; // top-billed only, keeps the local demo dataset small
            }
            String personId = member.get("id").asText();
            people.add(new Person(personId, member.get("name").asText()));
            credits.add(new Credit(movieId, personId, member.path("character").asText(""), "Acting"));
        }

        for (JsonNode member : movieJson.path("credits").path("crew")) {
            if (!"Directing".equals(member.path("department").asText())) {
                continue;
            }
            String personId = member.get("id").asText();
            people.add(new Person(personId, member.get("name").asText()));
            credits.add(new Credit(movieId, personId, member.path("job").asText(""), "Directing"));
        }

        return new IngestedMovie(movie, companies, people, credits);
    }

    private static List<String> names(JsonNode arrayOfNamedObjects) {
        List<String> names = new ArrayList<>();
        for (JsonNode node : arrayOfNamedObjects) {
            names.add(node.get("name").asText());
        }
        return names;
    }

    private static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
