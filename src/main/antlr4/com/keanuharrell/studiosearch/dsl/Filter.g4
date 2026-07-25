grammar Filter;

// Studio Search-style filter DSL:
//   genres == 'Science Fiction' AND releaseYear >= 2010
//   NOT (productionCompanies == 'Warner Bros. Pictures') OR cast == 'Keanu Reeves'
//
// Precedence, tightest to loosest: parentheses/comparison, NOT, AND, OR.

filter : expr EOF ;

expr
    : '(' expr ')'      # parenExpr
    | NOT expr          # notExpr
    | comparison        # comparisonExpr
    | expr AND expr     # andExpr
    | expr OR expr      # orExpr
    ;

comparison
    : field=FIELD op=OP val=value
    ;

value
    : STRING   # stringValue
    | NUMBER   # numberValue
    ;

AND : [Aa][Nn][Dd] ;
OR  : [Oo][Rr] ;
NOT : [Nn][Oo][Tt] ;

OP  : '==' | '!=' | '>=' | '<=' | '>' | '<' ;

FIELD  : [a-zA-Z_][a-zA-Z0-9_.]* ;
STRING : '\'' (~['])* '\'' | '"' (~["])* '"' ;
NUMBER : '-'? [0-9]+ ('.' [0-9]+)? ;

WS : [ \t\r\n]+ -> skip ;
