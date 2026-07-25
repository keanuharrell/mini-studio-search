package com.keanuharrell.studiosearch.dsl;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;

/**
 * Parses Filter DSL text into an ANTLR parse tree, failing fast on invalid
 * syntax instead of silently building a malformed tree - the same
 * "syntactic validation" step the AI-generated-query pipeline in the blog's
 * final article runs before trusting any filter.
 */
public final class FilterParserFacade {

    private FilterParserFacade() {
    }

    public static FilterParser.FilterContext parse(String text) {
        FilterLexer lexer = new FilterLexer(CharStreams.fromString(text));
        lexer.removeErrorListeners();
        lexer.addErrorListener(THROWING_LISTENER);

        FilterParser parser = new FilterParser(new CommonTokenStream(lexer));
        parser.removeErrorListeners();
        parser.addErrorListener(THROWING_LISTENER);

        return parser.filter();
    }

    private static final BaseErrorListener THROWING_LISTENER = new BaseErrorListener() {
        @Override
        public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol,
                                 int line, int charPositionInLine, String msg,
                                 RecognitionException e) {
            throw new IllegalArgumentException(
                    "Invalid filter syntax at " + line + ":" + charPositionInLine + " - " + msg);
        }
    };
}
