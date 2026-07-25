package com.keanuharrell.studiosearch.dsl;

final class FilterValues {

    private FilterValues() {
    }

    static Object valueOf(FilterParser.ValueContext ctx) {
        if (ctx instanceof FilterParser.StringValueContext stringCtx) {
            String text = stringCtx.STRING().getText();
            return text.substring(1, text.length() - 1); // strip surrounding quotes
        }
        if (ctx instanceof FilterParser.NumberValueContext numberCtx) {
            return Double.parseDouble(numberCtx.NUMBER().getText());
        }
        throw new IllegalStateException("Unknown value type: " + ctx.getText());
    }
}
