.PHONY: help build test run run-live package clean

help:
	@echo "make build      - compile (also generates the ANTLR parser)"
	@echo "make test       - run the JUnit test suite"
	@echo "make run        - run the demo against the bundled offline sample data"
	@echo "make run-live   - run the demo against live TMDb data (requires TMDB_API_KEY)"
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
		echo "TMDB_API_KEY is not set. Get a free key at https://www.themoviedb.org/settings/api"; \
		echo "then run: export TMDB_API_KEY=your-key-here"; \
		exit 1; \
	fi
	mvn -q exec:java

package:
	mvn -q package

clean:
	mvn -q clean
