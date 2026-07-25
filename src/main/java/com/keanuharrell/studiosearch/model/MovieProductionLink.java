package com.keanuharrell.studiosearch.model;

/**
 * Associative entity between Movie and ProductionCompany, owned by the
 * "Production" domain: which company produced which movie.
 */
public record MovieProductionLink(
        String movieId,
        String companyId
) {
}
