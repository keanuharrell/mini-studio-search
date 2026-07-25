package com.keanuharrell.studiosearch.ingest;

import com.keanuharrell.studiosearch.model.Credit;
import com.keanuharrell.studiosearch.model.Movie;
import com.keanuharrell.studiosearch.model.Person;
import com.keanuharrell.studiosearch.model.ProductionCompany;

import java.util.List;

/** One movie plus everything needed to link it into the Production and Talent domains. */
public record IngestedMovie(
        Movie movie,
        List<ProductionCompany> productionCompanies,
        List<Person> people,
        List<Credit> credits
) {
}
