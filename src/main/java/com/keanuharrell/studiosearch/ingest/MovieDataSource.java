package com.keanuharrell.studiosearch.ingest;

import java.util.List;

/** Where the initial catalog of movies comes from - live TMDb, or the offline fixture. */
public interface MovieDataSource {
    List<IngestedMovie> load();
}
