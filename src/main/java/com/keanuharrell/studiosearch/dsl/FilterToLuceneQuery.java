package com.keanuharrell.studiosearch.dsl;

import org.apache.lucene.document.IntPoint;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.BooleanClause;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.MatchAllDocsQuery;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.TermQuery;

/**
 * Translates a parsed filter into a real Lucene Query - the local equivalent
 * of translating the Studio Search DSL into an Elasticsearch query.
 *
 * Scope note: comparisons on "releaseYear" support the full operator set via
 * IntPoint range queries; comparisons on keyword-style fields (genres,
 * productionCompanies, cast) support == and != only, since they map to exact
 * term matches, not full-text search. That mirrors the real DSL being aimed
 * at structured metadata, not free-text search.
 */
public class FilterToLuceneQuery extends FilterBaseVisitor<Query> {

    public static Query translate(FilterParser.FilterContext tree) {
        return new FilterToLuceneQuery().visit(tree);
    }

    @Override
    public Query visitFilter(FilterParser.FilterContext ctx) {
        return visit(ctx.expr());
    }

    @Override
    public Query visitParenExpr(FilterParser.ParenExprContext ctx) {
        return visit(ctx.expr());
    }

    @Override
    public Query visitNotExpr(FilterParser.NotExprContext ctx) {
        return new BooleanQuery.Builder()
                .add(new MatchAllDocsQuery(), BooleanClause.Occur.MUST)
                .add(visit(ctx.expr()), BooleanClause.Occur.MUST_NOT)
                .build();
    }

    @Override
    public Query visitAndExpr(FilterParser.AndExprContext ctx) {
        return new BooleanQuery.Builder()
                .add(visit(ctx.expr(0)), BooleanClause.Occur.MUST)
                .add(visit(ctx.expr(1)), BooleanClause.Occur.MUST)
                .build();
    }

    @Override
    public Query visitOrExpr(FilterParser.OrExprContext ctx) {
        return new BooleanQuery.Builder()
                .add(visit(ctx.expr(0)), BooleanClause.Occur.SHOULD)
                .add(visit(ctx.expr(1)), BooleanClause.Occur.SHOULD)
                .setMinimumNumberShouldMatch(1)
                .build();
    }

    @Override
    public Query visitComparisonExpr(FilterParser.ComparisonExprContext ctx) {
        return buildQuery(ctx.comparison());
    }

    private Query buildQuery(FilterParser.ComparisonContext ctx) {
        String field = ctx.field.getText();
        String op = ctx.op.getText();
        Object value = FilterValues.valueOf(ctx.val);

        if (field.equals("releaseYear")) {
            return releaseYearQuery(field, op, ((Number) value).intValue());
        }
        return keywordQuery(field, op, String.valueOf(value));
    }

    private Query releaseYearQuery(String field, String op, int year) {
        return switch (op) {
            case "==" -> IntPoint.newExactQuery(field, year);
            case "!=" -> negate(IntPoint.newExactQuery(field, year));
            case ">" -> IntPoint.newRangeQuery(field, year + 1, Integer.MAX_VALUE);
            case ">=" -> IntPoint.newRangeQuery(field, year, Integer.MAX_VALUE);
            case "<" -> IntPoint.newRangeQuery(field, Integer.MIN_VALUE, year - 1);
            case "<=" -> IntPoint.newRangeQuery(field, Integer.MIN_VALUE, year);
            default -> throw new IllegalArgumentException("Unknown operator: " + op);
        };
    }

    private Query keywordQuery(String field, String op, String text) {
        TermQuery term = new TermQuery(new Term(field, text));
        return switch (op) {
            case "==" -> term;
            case "!=" -> negate(term);
            default -> throw new IllegalArgumentException(
                    "Operator " + op + " is only supported on releaseYear in this v1 scope");
        };
    }

    private Query negate(Query query) {
        return new BooleanQuery.Builder()
                .add(new MatchAllDocsQuery(), BooleanClause.Occur.MUST)
                .add(query, BooleanClause.Occur.MUST_NOT)
                .build();
    }
}
