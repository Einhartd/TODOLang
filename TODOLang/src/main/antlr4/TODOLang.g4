grammar TODOLang;

// Parser

program
    : statement* EOF
    ;

statement
    : expression
    | declaration
    | assignment
    | printStatement
    | readStatement
    ;

printStatement
    : PRINT (expression | ID) ';'
    ;

readStatement
    : READ ID ';'
    ;

assignment
    : ID '=' expression ';'
    ;

declaration
    : type ID ('=' expression)? ';'
    ;

type
    : INTEGER_TYPE
    | DOUBLE_TYPE
    | BOOL_TYPE
    ;

// Start of expression handling
expression
    : equality ;

equality
    : comparison ( ( '==' | '!=' ) comparison )*
    ;

comparison
    : term ( ( '>' | '<' | '>=' | '<=' ) term )*
    ;

term
    : factor ( ( '+' | '-' ) factor )*
    ;

factor
    : unary (('/' | '*') unary)*
    ;

unary
    : ('!' | '-') unary
    | primary
    ;

primary
    : NUMBER
    | REAL_NUMBER
    | TRUE
    | FALSE
    | NULL
    | '(' expression ')' ;
// End of expression handling

// Lexer

// Comment rules
SINGLE_LINE_COMMENT: '/todo' .*? '\r'? '\n' -> skip;
MULTI_LINE_COMMENT: '/TODO' .*? 'TODO/' -> skip;


INTEGER_TYPE: 'TODOint' ;
DOUBLE_TYPE: 'TODOdouble' ;
BOOL_TYPE: 'TODObool' ;

PRINT: 'TODOprint' ;
READ: 'TODOread' ;

LPAREN : '(' ;
RPAREN : ')' ;
PLUS : '+' ;
MINUS : '-' ;
MUL : '*' ;
DIV : '/' ;
FALSE: 'false' ;
TRUE: 'true' ;
NULL: 'null' ;

ID : [a-zA-Z][a-zA-Z0-9]* ;
NUMBER : [0-9]+ ;
REAL_NUMBER : [0-9]+ '.' [0-9]+ ;



// Skip whitespace
WS: [ \t\r\n]+ -> skip ;