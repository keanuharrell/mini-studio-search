package com.keanuharrell.studiosearch.model;

import java.time.LocalDate;
import java.util.List;

/** Core fields owned by the "Movie" domain, mirroring the blog's Movie entity. */
public record Movie(
        String id,
        String title,
        String overview,
        LocalDate releaseDate,
        List<String> genres
) {
}
