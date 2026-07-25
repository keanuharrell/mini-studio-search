# mini-studio-search

A small, single-process reimagining of Netflix's Studio Search architecture,
built to actually understand it rather than just read about it. Inspired by
the public Netflix Tech Blog series on federated graph search:

- [How Netflix Content Engineering makes a federated graph searchable](https://netflixtechblog.com/how-netflix-content-engineering-makes-a-federated-graph-searchable-5c0c1c7d7eaf)
- [Part 2](https://netflixtechblog.com/how-netflix-content-engineering-makes-a-federated-graph-searchable-part-2-49348511c06c)
- [Reverse Searching Netflix's Federated Graph](https://netflixtechblog.com/reverse-searching-netflixs-federated-graph-222ac5d23576)
- [The AI Evolution of Graph Search at Netflix](https://netflixtechblog.com/the-ai-evolution-of-graph-search-at-netflix-d416ec5b1151)

This is an independent, from-scratch educational project. It does not use
any Netflix proprietary code, data, or infrastructure - only the publicly
described architecture concepts, reimplemented at a scale that runs entirely
on a laptop.

## Why this exists

Standing up the real system (federated GraphQL, Kafka, Flink, an
Elasticsearch cluster) is multi-day infra work with little payoff for
understanding the *ideas*. Every piece here is swapped for a local,
single-process equivalent that preserves the concept:

| Blog concept | Real Netflix stack | Here |
|---|---|---|
| Independent domain services (Movie/Production/Talent) | Separate GraphQL DGSes + federation gateway | Plain Java repositories + one `Gateway` class that joins them |
| CDC change events | Kafka + Avro | An in-memory `EventBus` (observer pattern) |
| Pipeline processing | Apache Flink | The `Gateway` reacting synchronously to bus events |
| Search index | Elasticsearch cluster | Embedded Apache Lucene (the engine ES is built on) |
| DSL parser | ANTLR grammar | The same: ANTLR4, fully local |
| Percolator / reverse search | Elasticsearch percolator | `FilterMatcher` evaluating a parsed filter directly against one document |
| NL -> DSL (optional future work) | Field RAG + vector search + LLM | Out of scope here - see "Not implemented" below |

## Architecture

```
                 ┌──────────────┐   ┌──────────────┐   ┌──────────────┐
                 │MovieRepository│   │ProductionRepo │   │ TalentRepo   │
                 └──────┬───────┘   └──────┬───────┘   └──────┬───────┘
                        │ DomainEvent      │ DomainEvent      │ DomainEvent
                        └────────┬─────────┴────────┬─────────┘
                                 ▼                   
                            ┌─────────┐
                            │EventBus │
                            └────┬────┘
                                 ▼
                            ┌─────────┐   reverse lookup (findMovieIdsByField)
                            │ Gateway │◄───────────────────────────┐
                            └────┬────┘                            │
                                 │ flattened Document               │
                                 ▼                                  │
                          ┌─────────────┐                           │
                          │ SearchIndex │───────────────────────────┘
                          │  (Lucene)   │
                          └──────┬──────┘
                                 │
              ┌──────────────────┴──────────────────┐
              ▼                                      ▼
     FilterToLuceneQuery                       FilterMatcher
   (DSL -> Lucene Query,                 (DSL -> direct boolean eval,
    forward search)                     used by ReverseSearchService)
```

**Forward search:** a user's DSL query is parsed by an ANTLR grammar
(`Filter.g4`), translated into a real Lucene `Query` by
`FilterToLuceneQuery`, and run against the index.

**Reverse search / percolation:** the same parsed filter can instead be
evaluated directly against a single document via `FilterMatcher` - this is
what `ReverseSearchService` uses to answer "which saved searches now match
this document that just changed", the local equivalent of Elasticsearch's
percolator.

**Reverse lookup on entity change:** when a `Talent` or `Production` entity
changes (not the `Movie` itself), the `Gateway` doesn't know which movies
reference it directly - so, just like the real pipeline, it queries the
search index itself (`findMovieIdsByField`) to find affected movies and
rebuilds them.

## Data model

`Movie`, `ProductionCompany`, and `Person` are owned by separate
repositories (simulating separate domain services). `Credit` and
`MovieProductionLink` are the associative entities joining them - a
specific person's role on a specific movie, and a specific company's
production of a specific movie.

## The Filter DSL

```
genres == 'Science Fiction' AND releaseYear >= 2010
NOT (productionCompanies == 'Warner Bros. Pictures') OR cast == 'Keanu Reeves'
```

Supported fields: `title`, `overview`, `genres`, `releaseYear`,
`productionCompanies`, `cast`. Operators: `==`, `!=` on all fields;
`>`, `>=`, `<`, `<=` on `releaseYear` only (keyword fields are exact-match,
not full-text, by design - see Scope below).

## Running it

Requires Java 21 and Maven (already verified working with OpenJDK 21 /
Maven 3.9).

```
make test        # run the test suite
make run         # run the demo against bundled offline sample data
make run-live    # run the demo against live TMDb data
```

### Using live data instead of the offline fixture

By default the demo loads `src/main/resources/sample-movies.json`, a small
hand-curated fixture (6 movies) shaped exactly like a real TMDb API
response, so the project runs with no network access and no API key.

To pull real, current data from [TMDb](https://www.themoviedb.org) (The
Movie Database - free, no cost for this kind of use):

1. Create a free account at themoviedb.org
2. Go to Settings -> API and request a free API key
3. `export TMDB_API_KEY=your-key-here`
4. `make run-live`

The mapping code (`TmdbMapper`) is identical either way - it doesn't care
whether the JSON came from the live API or the fixture.

## Scope / deliberate simplifications

- **Reverse search is brute-force.** `ReverseSearchService` scans every
  saved search on each document change - O(number of saved searches). The
  real Elasticsearch percolator indexes saved queries themselves so it
  doesn't have to scan them all; that would be the natural next step if
  this ever needed to handle many subscriptions.
- **Keyword fields are exact-match only.** `title`/`overview` are indexed
  as analyzed text (so Lucene can tokenize them) but the DSL only supports
  `==`/`!=` on structured fields like `genres`/`cast`/`productionCompanies`,
  matching the blog's description of the real DSL targeting structured
  metadata, not full-text search.
- **No natural-language search.** The fourth blog post's RAG-based NL ->
  DSL translation is a natural extension but is intentionally out of scope
  here to keep the project small enough to finish and actually understand
  end to end.
- **Single-threaded, synchronous event bus.** No backpressure, no retries,
  no partial-failure handling - the real Kafka/Flink pipeline has to solve
  all of that; here every event is handled inline before the next line of
  code runs.

## Project layout

```
src/main/antlr4/.../dsl/Filter.g4      the grammar
src/main/java/.../model/               Movie, ProductionCompany, Person, Credit, MovieProductionLink
src/main/java/.../domain/              in-memory repositories (Movie/Production/Talent "services")
src/main/java/.../events/              DomainEvent + EventBus
src/main/java/.../gateway/             Gateway - the federation join + reverse lookup
src/main/java/.../index/               SearchIndex (embedded Lucene)
src/main/java/.../dsl/                 FilterParserFacade, FilterMatcher, FilterToLuceneQuery
src/main/java/.../reverse/             SavedSearch, ReverseSearchService (percolator equivalent)
src/main/java/.../ingest/              TMDb client + mapper + offline sample data source
src/main/java/.../Main.java             wires it all together and runs the demo
```
