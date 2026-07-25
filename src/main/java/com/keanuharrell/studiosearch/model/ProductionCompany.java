package com.keanuharrell.studiosearch.model;

/** Owned by the "Production" domain, mirroring the blog's Production entity. */
public record ProductionCompany(
        String id,
        String name,
        String originCountry
) {
}
