package com.keanuharrell.studiosearch.domain;

import com.keanuharrell.studiosearch.events.DomainEvent;
import com.keanuharrell.studiosearch.events.EntityType;
import com.keanuharrell.studiosearch.events.EventBus;
import com.keanuharrell.studiosearch.model.Credit;
import com.keanuharrell.studiosearch.model.Person;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Stand-in for the "Talent" domain service. */
public class TalentRepository {

    private final Map<String, Person> people = new ConcurrentHashMap<>();
    private final Map<String, List<Credit>> creditsByMovieId = new ConcurrentHashMap<>();
    private final EventBus eventBus;

    public TalentRepository(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    /** Upserting a person simulates a change to an already-referenced entity. */
    public void savePerson(Person person) {
        people.put(person.id(), person);
        eventBus.publish(new DomainEvent(EntityType.TALENT, person.id()));
    }

    /** Structural ingestion: attach a credit without treating it as a "change" event. */
    public void addCredit(Credit credit) {
        creditsByMovieId.computeIfAbsent(credit.movieId(), id -> new ArrayList<>()).add(credit);
    }

    public Optional<Person> findPerson(String id) {
        return Optional.ofNullable(people.get(id));
    }

    public List<Credit> creditsForMovie(String movieId) {
        return creditsByMovieId.getOrDefault(movieId, List.of());
    }
}
