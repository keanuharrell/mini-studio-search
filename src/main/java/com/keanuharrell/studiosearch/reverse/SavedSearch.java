package com.keanuharrell.studiosearch.reverse;

/** A standing subscription: notify `ownerName` whenever a document matches `filterText`. */
public record SavedSearch(String id, String ownerName, String filterText) {
}
