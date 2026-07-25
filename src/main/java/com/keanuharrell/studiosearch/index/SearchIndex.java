package com.keanuharrell.studiosearch.index;

import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.IntPoint;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.IndexableField;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.MatchAllDocsQuery;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.apache.lucene.store.Directory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Embedded Apache Lucene index standing in for the Elasticsearch index in the
 * real architecture. Lucene is the engine Elasticsearch is built on, so this
 * exercises the same inverted-index concepts (fields, terms, stored values,
 * range queries) without needing a cluster.
 *
 * Documents are flattened, denormalized movie records assembled by the
 * Gateway - the local equivalent of the "subgraph document" the real
 * pipeline builds from a federated GraphQL query.
 */
public class SearchIndex implements AutoCloseable {

    /** Fields not exposed to the DSL - used only for reverse lookups (see Gateway). */
    public static final String FIELD_PRODUCTION_COMPANY_IDS = "productionCompanyIds";
    /** Every credited person (cast AND crew) - deliberately broader than the "cast" DSL field. */
    public static final String FIELD_TALENT_IDS = "talentIds";

    private final Directory directory;
    private final IndexWriter writer;

    public SearchIndex() {
        this.directory = new ByteBuffersDirectory();
        try {
            IndexWriterConfig config = new IndexWriterConfig(new StandardAnalyzer());
            this.writer = new IndexWriter(directory, config);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Upserts a flattened movie document. Expected keys: id, title, overview,
     * releaseYear (Integer), genres (List&lt;String&gt;), productionCompanyIds
     * (List&lt;String&gt;), productionCompanyNames (List&lt;String&gt;),
     * castIds (List&lt;String&gt;), castNames (List&lt;String&gt;).
     */
    public void index(Map<String, Object> doc) {
        String id = (String) doc.get("id");
        Document luceneDoc = new Document();
        luceneDoc.add(new StringField("id", id, Field.Store.YES));
        luceneDoc.add(new TextField("title", (String) doc.getOrDefault("title", ""), Field.Store.YES));
        luceneDoc.add(new TextField("overview", (String) doc.getOrDefault("overview", ""), Field.Store.YES));

        int releaseYear = (int) doc.getOrDefault("releaseYear", 0);
        luceneDoc.add(new IntPoint("releaseYear", releaseYear));
        luceneDoc.add(new StoredField("releaseYear", releaseYear));

        addMultiValued(luceneDoc, "genres", stringList(doc.get("genres")), true);
        addMultiValued(luceneDoc, FIELD_PRODUCTION_COMPANY_IDS, stringList(doc.get(FIELD_PRODUCTION_COMPANY_IDS)), false);
        addMultiValued(luceneDoc, "productionCompanies", stringList(doc.get("productionCompanyNames")), true);
        addMultiValued(luceneDoc, FIELD_TALENT_IDS, stringList(doc.get(FIELD_TALENT_IDS)), false);
        addMultiValued(luceneDoc, "cast", stringList(doc.get("castNames")), true);

        try {
            writer.updateDocument(new Term("id", id), luceneDoc);
            writer.commit();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void addMultiValued(Document luceneDoc, String field, List<String> values, boolean stored) {
        for (String value : values) {
            luceneDoc.add(new StringField(field, value, stored ? Field.Store.YES : Field.Store.NO));
        }
    }

    @SuppressWarnings("unchecked")
    private List<String> stringList(Object value) {
        if (value == null) {
            return List.of();
        }
        return (List<String>) value;
    }

    private static final int MAX_RESULTS = 1000;

    /** Runs a query built by FilterToLuceneQuery and returns matching movie ids. */
    public List<String> search(Query query) {
        return withSearcher(searcher -> {
            List<String> ids = new ArrayList<>();
            TopDocs topDocs = searcher.search(query, MAX_RESULTS);
            for (ScoreDoc scoreDoc : topDocs.scoreDocs) {
                ids.add(searcher.storedFields().document(scoreDoc.doc).get("id"));
            }
            return ids;
        });
    }

    @FunctionalInterface
    private interface SearcherFunction<T> {
        T apply(IndexSearcher searcher) throws IOException;
    }

    /** Every indexed movie id, unfiltered - used for a plain "list everything" view. */
    public List<String> allIds() {
        return search(new MatchAllDocsQuery());
    }

    /**
     * Reverse lookup: given a Production/Talent entity id that just changed,
     * find which movies reference it - mirrors the blog's technique of
     * "query the index for production.ptpId == 'abc' and extract movieId"
     * instead of asking every domain service which movies it affects.
     */
    public List<String> findMovieIdsByField(String field, String entityId) {
        return search(new TermQuery(new Term(field, entityId)));
    }

    public Optional<Map<String, Object>> getDocument(String id) {
        return withSearcher(searcher -> {
            TermQuery query = new TermQuery(new Term("id", id));
            TopDocs topDocs = searcher.search(query, 1);
            if (topDocs.scoreDocs.length == 0) {
                return Optional.empty();
            }
            Document doc = searcher.storedFields().document(topDocs.scoreDocs[0].doc);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", doc.get("id"));
            result.put("title", doc.get("title"));
            result.put("overview", doc.get("overview"));
            result.put("releaseYear", Integer.parseInt(doc.get("releaseYear")));
            result.put("genres", valuesOf(doc, "genres"));
            result.put("productionCompanies", valuesOf(doc, "productionCompanies"));
            result.put("cast", valuesOf(doc, "cast"));
            return Optional.of(result);
        });
    }

    private List<String> valuesOf(Document doc, String field) {
        List<String> values = new ArrayList<>();
        for (IndexableField f : doc.getFields(field)) {
            values.add(f.stringValue());
        }
        return values;
    }

    private <T> T withSearcher(SearcherFunction<T> fn) {
        try (DirectoryReader reader = DirectoryReader.open(writer)) {
            return fn.apply(new IndexSearcher(reader));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void close() throws IOException {
        writer.close();
        directory.close();
    }
}
