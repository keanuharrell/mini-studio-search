package com.keanuharrell.studiosearch.events;

/**
 * Stand-in for a Kafka/CDC change event in the real pipeline: "this entity,
 * owned by this domain, just changed." The Gateway reacts to these the same
 * way Netflix's Data Mesh pipeline reacts to CDC events.
 */
public record DomainEvent(
        EntityType entityType,
        String entityId
) {
}
