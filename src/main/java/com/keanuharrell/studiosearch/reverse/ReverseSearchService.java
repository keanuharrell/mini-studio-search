package com.keanuharrell.studiosearch.reverse;

import com.keanuharrell.studiosearch.dsl.FilterMatcher;
import com.keanuharrell.studiosearch.dsl.FilterParser;
import com.keanuharrell.studiosearch.dsl.FilterParserFacade;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Local equivalent of Elasticsearch's percolator-based reverse search: given
 * a document that just changed, find every saved search that now matches it,
 * instead of a user having to poll every document themselves.
 *
 * This implementation is brute-force - O(number of saved searches) per
 * document change - since a percolator-style reverse index isn't needed at
 * this scale. The real system indexes saved queries themselves so it can
 * find matches without scanning all of them; worth mentioning as the next
 * optimization if this ever had to handle many subscriptions.
 */
public class ReverseSearchService {

    private record Registered(SavedSearch savedSearch, FilterParser.FilterContext parsed) {
    }

    private final List<Registered> savedSearches = new ArrayList<>();

    public void register(SavedSearch savedSearch) {
        FilterParser.FilterContext parsed = FilterParserFacade.parse(savedSearch.filterText());
        savedSearches.add(new Registered(savedSearch, parsed));
    }

    public List<SavedSearch> matchesFor(Map<String, Object> document) {
        List<SavedSearch> matches = new ArrayList<>();
        for (Registered registered : savedSearches) {
            if (FilterMatcher.matches(registered.parsed(), document)) {
                matches.add(registered.savedSearch());
            }
        }
        return matches;
    }
}
