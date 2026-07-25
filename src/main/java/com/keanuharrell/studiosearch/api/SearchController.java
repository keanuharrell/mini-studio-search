package com.keanuharrell.studiosearch.api;

import com.keanuharrell.studiosearch.engine.StudioSearchEngine;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class SearchController {

    private final StudioSearchEngine engine;

    public SearchController(StudioSearchEngine engine) {
        this.engine = engine;
    }

    @GetMapping("/api/movies")
    public List<Map<String, Object>> allMovies() {
        return engine.allMovies();
    }

    @GetMapping("/api/search")
    public ResponseEntity<?> search(@RequestParam("filter") String filter) {
        try {
            return ResponseEntity.ok(engine.search(filter));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
