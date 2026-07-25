# .env uses plain KEY=value lines, which is valid Makefile syntax too - so it
# can be included directly and exported to every recipe's environment (the
# JVM processes below read TMDB_API_KEY via System.getenv()).
-include .env
export

.PHONY: help build test run run-live api api-live package clean

help:
	@echo "make build      - compile (also generates the ANTLR parser)"
	@echo "make test       - run the JUnit test suite"
	@echo "make run        - run the CLI demo (uses TMDB_API_KEY from .env if set, else the offline fixture)"
	@echo "make run-live   - same as run, but fails fast if no TMDB_API_KEY is available anywhere"
	@echo "make api        - run the Spring Boot API + browser search page at http://localhost:8080"
	@echo "make api-live   - same as api, but fails fast if no TMDB_API_KEY is available anywhere"
	@echo "make package    - build a runnable jar under target/"
	@echo "make clean      - remove build output"

build:
	mvn -q compile

test:
	mvn -q test

run: build
	mvn -q exec:java

run-live: build
	@if [ -z "$$TMDB_API_KEY" ]; then \
		echo "TMDB_API_KEY is not set. Copy .env.example to .env and fill in a free key from https://www.themoviedb.org/settings/api"; \
		exit 1; \
	fi
	mvn -q exec:java

api: build
	mvn -q spring-boot:run

api-live: build
	@if [ -z "$$TMDB_API_KEY" ]; then \
		echo "TMDB_API_KEY is not set. Copy .env.example to .env and fill in a free key from https://www.themoviedb.org/settings/api"; \
		exit 1; \
	fi
	mvn -q spring-boot:run

package:
	mvn -q package

clean:
	mvn -q clean
