package com.keanuharrell.studiosearch.model;

/**
 * Associative entity between Movie and Person, owned by the "Talent" domain:
 * a specific person's involvement in a specific movie (cast role or crew job).
 */
public record Credit(
        String movieId,
        String personId,
        String role,       // e.g. character name for cast, job title for crew
        String department   // e.g. "Acting", "Directing", "Writing"
) {
}
