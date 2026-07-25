package com.keanuharrell.studiosearch.events;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * In-memory stand-in for Kafka: domain repositories publish DomainEvents here,
 * subscribers (the Gateway) react synchronously. Same shape as the real
 * "CDC event -> pipeline reacts" flow, just single-process and synchronous
 * instead of distributed and asynchronous.
 */
public class EventBus {

    private final List<Consumer<DomainEvent>> subscribers = new CopyOnWriteArrayList<>();

    public void subscribe(Consumer<DomainEvent> subscriber) {
        subscribers.add(subscriber);
    }

    public void publish(DomainEvent event) {
        for (Consumer<DomainEvent> subscriber : subscribers) {
            subscriber.accept(event);
        }
    }
}
