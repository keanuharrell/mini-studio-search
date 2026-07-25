package com.keanuharrell.studiosearch.domain;

import com.keanuharrell.studiosearch.events.DomainEvent;
import com.keanuharrell.studiosearch.events.EntityType;
import com.keanuharrell.studiosearch.events.EventBus;
import com.keanuharrell.studiosearch.model.MovieProductionLink;
import com.keanuharrell.studiosearch.model.ProductionCompany;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Stand-in for the "Production" domain service. */
public class ProductionRepository {

    private final Map<String, ProductionCompany> companies = new ConcurrentHashMap<>();
    private final Map<String, List<String>> companyIdsByMovieId = new ConcurrentHashMap<>();
    private final EventBus eventBus;

    public ProductionRepository(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    /** Upserting a company simulates a change to an already-referenced entity. */
    public void saveCompany(ProductionCompany company) {
        companies.put(company.id(), company);
        eventBus.publish(new DomainEvent(EntityType.PRODUCTION, company.id()));
    }

    /** Structural ingestion: link a movie to a company without treating it as a "change" event. */
    public void linkMovieToCompany(String movieId, String companyId) {
        companyIdsByMovieId.computeIfAbsent(movieId, id -> new ArrayList<>()).add(companyId);
    }

    public Optional<ProductionCompany> findCompany(String id) {
        return Optional.ofNullable(companies.get(id));
    }

    public List<ProductionCompany> companiesForMovie(String movieId) {
        return companyIdsByMovieId.getOrDefault(movieId, List.of()).stream()
                .map(companies::get)
                .filter(java.util.Objects::nonNull)
                .toList();
    }
}
