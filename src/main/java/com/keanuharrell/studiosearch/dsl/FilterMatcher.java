package com.keanuharrell.studiosearch.dsl;

import java.util.List;
import java.util.Map;

/**
 * Evaluates a parsed filter directly against a single document in memory -
 * the local equivalent of Elasticsearch's percolator: instead of asking
 * "which documents match this query", it answers "does this one document
 * match this query", which is exactly what reverse/saved search needs.
 */
public class FilterMatcher extends FilterBaseVisitor<Boolean> {

    /** DSL field name -> key used in the flattened Gateway document. */
    private static final Map<String, String> FIELD_ALIASES = Map.of(
            "productionCompanies", "productionCompanyNames",
            "cast", "castNames"
    );

    private final Map<String, Object> document;

    private FilterMatcher(Map<String, Object> document) {
        this.document = document;
    }

    public static boolean matches(FilterParser.FilterContext tree, Map<String, Object> document) {
        return new FilterMatcher(document).visit(tree);
    }

    @Override
    public Boolean visitFilter(FilterParser.FilterContext ctx) {
        return visit(ctx.expr());
    }

    @Override
    public Boolean visitParenExpr(FilterParser.ParenExprContext ctx) {
        return visit(ctx.expr());
    }

    @Override
    public Boolean visitNotExpr(FilterParser.NotExprContext ctx) {
        return !visit(ctx.expr());
    }

    @Override
    public Boolean visitAndExpr(FilterParser.AndExprContext ctx) {
        return visit(ctx.expr(0)) && visit(ctx.expr(1));
    }

    @Override
    public Boolean visitOrExpr(FilterParser.OrExprContext ctx) {
        return visit(ctx.expr(0)) || visit(ctx.expr(1));
    }

    @Override
    public Boolean visitComparisonExpr(FilterParser.ComparisonExprContext ctx) {
        return evaluate(ctx.comparison());
    }

    private boolean evaluate(FilterParser.ComparisonContext ctx) {
        String field = FIELD_ALIASES.getOrDefault(ctx.field.getText(), ctx.field.getText());
        String op = ctx.op.getText();
        Object expected = FilterValues.valueOf(ctx.val);
        Object actual = document.get(field);

        if (actual instanceof List<?> values) {
            return values.stream().anyMatch(v -> compare(v, op, expected));
        }
        return compare(actual, op, expected);
    }

    private boolean compare(Object actual, String op, Object expected) {
        if (actual == null) {
            return false;
        }
        if (expected instanceof Double expectedNum && actual instanceof Number actualNum) {
            return numericCompare(actualNum.doubleValue(), op, expectedNum);
        }
        String a = String.valueOf(actual);
        String e = String.valueOf(expected);
        return switch (op) {
            case "==" -> a.equals(e);
            case "!=" -> !a.equals(e);
            default -> throw new IllegalArgumentException("Operator " + op + " requires a numeric field");
        };
    }

    private boolean numericCompare(double actual, String op, double expected) {
        return switch (op) {
            case "==" -> actual == expected;
            case "!=" -> actual != expected;
            case ">" -> actual > expected;
            case ">=" -> actual >= expected;
            case "<" -> actual < expected;
            case "<=" -> actual <= expected;
            default -> throw new IllegalArgumentException("Unknown operator: " + op);
        };
    }
}
