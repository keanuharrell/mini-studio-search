package com.keanuharrell.studiosearch.engine;

import com.keanuharrell.studiosearch.domain.MovieRepository;
import com.keanuharrell.studiosearch.domain.ProductionRepository;
import com.keanuharrell.studiosearch.domain.TalentRepository;
import com.keanuharrell.studiosearch.dsl.FilterParserFacade;
import com.keanuharrell.studiosearch.dsl.FilterToLuceneQuery;
import com.keanuharrell.studiosearch.events.EventBus;
import com.keanuharrell.studiosearch.gateway.Gateway;
import com.keanuharrell.studiosearch.index.SearchIndex;
import com.keanuharrell.studiosearch.ingest.IngestedMovie;
import com.keanuharrell.studiosearch.ingest.MovieDataSource;
import com.keanuharrell.studiosearch.model.Credit;
import com.keanuharrell.studiosearch.model.Person;
import com.keanuharrell.studiosearch.model.ProductionCompany;
import com.keanuharrell.studiosearch.reverse.ReverseSearchService;
import com.keanuharrell.studiosearch.reverse.SavedSearch;
import org.apache.lucene.search.Query;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Everything from earlier that used to be wired by hand inside Main, pulled
 * into one reusable object: the CLI demo and the Spring Boot API both build
 * one of these and talk to it the same way, instead of duplicating the
 * repository/EventBus/Gateway/SearchIndex wiring in two places.
 */
public class StudioSearchEngine implements AutoCloseable {

    private final MovieRepository movieRepository;
    private final ProductionRepository productionRepository;
    private final TalentRepository talentRepository;
    private final ReverseSearchService reverseSearchService;
    private final SearchIndex searchIndex;

    public StudioSearchEngine() {
        this((document, matches) -> { });
    }

    /** onDocumentReindexed is called after every reindex with whichever saved searches now match it. */
    public StudioSearchEngine(BiConsumer<Map<String, Object>, List<SavedSearch>> onDocumentReindexed) {
        EventBus eventBus = new EventBus();
        this.movieRepository = new MovieRepository(eventBus);
        this.productionRepository = new ProductionRepository(eventBus);
        this.talentRepository = new TalentRepository(eventBus);
        this.reverseSearchService = new ReverseSearchService();
        this.searchIndex = new SearchIndex();

        new Gateway(movieRepository, productionRepository, talentRepository, searchIndex, eventBus,
                document -> onDocumentReindexed.accept(document, reverseSearchService.matchesFor(document)));
    }

    public List<IngestedMovie> ingest(MovieDataSource dataSource) {
        List<IngestedMovie> ingested = dataSource.load();
        ingested.forEach(this::ingestOne);
        return ingested;
    }

    private void ingestOne(IngestedMovie ingested) {
        for (ProductionCompany company : ingested.productionCompanies()) {
            productionRepository.saveCompany(company);
            productionRepository.linkMovieToCompany(ingested.movie().id(), company.id());
        }
        for (Person person : ingested.people()) {
            talentRepository.savePerson(person);
        }
        for (Credit credit : ingested.credits()) {
            talentRepository.addCredit(credit);
        }
        movieRepository.save(ingested.movie());
    }

    public void registerSavedSearch(SavedSearch savedSearch) {
        reverseSearchService.register(savedSearch);
    }

    public List<Map<String, Object>> search(String filterText) {
        Query query = FilterToLuceneQuery.translate(FilterParserFacade.parse(filterText));
        return documentsFor(searchIndex.search(query));
    }

    public List<Map<String, Object>> allMovies() {
        return documentsFor(searchIndex.allIds());
    }

    private List<Map<String, Object>> documentsFor(List<String> ids) {
        return ids.stream().map(id -> searchIndex.getDocument(id).orElseThrow()).toList();
    }

    public List<String> moviesReferencingTalent(String personId) {
        return searchIndex.findMovieIdsByField(SearchIndex.FIELD_TALENT_IDS, personId);
    }

    public List<String> moviesReferencingProduction(String companyId) {
        return searchIndex.findMovieIdsByField(SearchIndex.FIELD_PRODUCTION_COMPANY_IDS, companyId);
    }

    public void updateTalent(Person person) {
        talentRepository.savePerson(person);
    }

    public void updateProduction(ProductionCompany company) {
        productionRepository.saveCompany(company);
    }

    @Override
    public void close() throws IOException {
        searchIndex.close();
    }
}
