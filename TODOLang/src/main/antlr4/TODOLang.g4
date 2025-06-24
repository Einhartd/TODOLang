grammar TODOLang;

/*
 * PARSER RULES
 * These rules define the syntactic structure of the language
 */

// The program is the root rule - a sequence of statements followed by EOF
program
    : statement* EOF
    ;

// Different types of statements supported by the language
statement
    : classDeclaration    // Expression statement (with trailing semicolon)
    | expression ';'
    | declaration       // Variable declaration
    | assignment        // Variable assignment (now includes array assignment)
    | printStatement    // Output statement
    | readStatement     // Input statement
    | conditional       // If statement
    | loop
    | functionDeclaration
    | structDeclaration
    | classInstantiation
    ;

// Deklaracja klasy
classDeclaration
    : CLASS ID '{' classMember* '}' ';'
    ;

// Członek klasy: pole lub metoda
classMember
    : type ID ';'                      # classField
    | methodDeclaration                # classMethod
    ;

methodDeclaration
    : (INTEGER_TYPE
      | DOUBLE_TYPE
      | FLOAT32_TYPE
      | BOOL_TYPE
      | STRING_TYPE
      | VOID_TYPE
      | ID                             // dla zwracania struktury/klasy
      )
      ID LPAREN parameterList? RPAREN functionBlock
    ;

// Tworzenie obiektu klasy
classInstantiation
    : ID ID '=' NEW ID '(' ')' ';'
    ;

// Odwołanie do pola lub metody klasy
classAccess
    : ID '.' ID                             # fieldAccess
    | ID '.' ID '(' argumentList? ')'       # methodCall
    ;


// Function declaration
functionDeclaration
    : (INTEGER_TYPE | DOUBLE_TYPE | BOOL_TYPE | STRING_TYPE | VOID_TYPE) ID LPAREN parameterList? RPAREN functionBlock
    ;

parameterList
    : parameter (',' parameter)*
    ;

parameter
    : typeSpecifier ID
    ;

functionBlock
    : '{' statement* returnStatement? '}'
    ;

returnStatement
    : RETURN expression? ';'
    ;

// Function call
functionCall
    : ID LPAREN argumentList? RPAREN
    ;

structAccess
    : ID '.' ID
    ;

// Argument list
argumentList
    : expression (',' expression)*
    ;

loop
    : LOOP LPAREN loopCondition RPAREN loopBlock
    ;

loopCondition
    : expression
    ;

// Print statement - outputs an expression value or variable
printStatement
    : PRINT (ID | arrayAccess | structAccess | STRING_LITERAL | expression) ';'
    ;

// Read statement - reads a value into a variable
readStatement
    : READ (ID | arrayAccess) ';'
    ;

// Assignment - sets a variable or array element to the value of an expression
assignment
    : structAccess '=' expression ';'
    | (ID | arrayAccess) '=' expression ';'
    ;

// Array access expression (only simple numeric indexing)
arrayAccess
    : ID '[' (NUMBER) ']'
    ;

// Array initializer
arrayInitializer
    : '{' expression (',' expression)* '}'
    ;

// Type specifier - can be a simple type or an array type
typeSpecifier
    : type
    | type '[' NUMBER ']'  // Array type
    ;

// Declaration - creates a new variable with optional initialization
declaration
    : type '[' NUMBER ']' ID ('=' arrayInitializer)? ';'  // Array declaration with optional initialization
    | type ID ('=' expression)? ';'
    ;

structDeclaration : STRUCT ID '{' structField+ '}' ';' ;
structField       : type ID ';' ;

// If statement with optional else
conditional
    : ifStatement (elseStatement)?
    ;

ifStatement
    : IF LPAREN condition RPAREN ifBlock
    ;

elseStatement
    : ELSE elseBlock
    ;

loopBlock
    : block
    ;

ifBlock
    : block
    ;

elseBlock
    : block
    ;

condition
    : expression
    ;

block
    : '{' statement* '}'
    ;

// Supported data types
type
    : INTEGER_TYPE    // Integer type (TODOint)
    | DOUBLE_TYPE     // Floating-point type (TODOdouble)
    | FLOAT32_TYPE    // dodatek
    | BOOL_TYPE       // Boolean type (TODObool)
    | STRING_TYPE     // String type (TODOstring)
    | VOID_TYPE       // Void type
    | ID
    ;

// Expression is the top-level expression rule
expression
    : booleanExpr
    ;

// Boolean operations (AND, OR, XOR) - all at the same precedence level
booleanExpr
    : comparison (andorxor comparison)*
    ;

andorxor
    : (AND | OR | XOR)
    ;

// Comparison operators (>, <, >=, <=) - precedence level 2
comparison
    : term ( (GREATER | LESS | GREATER_EQUAL | LESS_EQUAL| EQUAL | NOT_EQUAL) term )?
    ;

// Addition and subtraction (+, -) - precedence level 3
term
    : factor ( addsub factor )*
    ;

addsub
    : (PLUS | MINUS)
    ;

// Multiplication and division (*, /) - precedence level 4
factor
    : unary (muldiv unary)*
    ;

muldiv
    : (MUL | DIV)
    ;

// Unary operators (!, -) and type casts - precedence level 5
unary
    : (NOT | MINUS) unary   // Logical NOT and unary minus
    | typeCast
    | primary
    ;

// Type casting - convert between types (e.g., (TODOint) x)
typeCast
    : LPAREN type RPAREN unary
    ;

// Primary expressions - highest precedence (level 6)
primary
    : NUMBER              // Integer literal
    | REAL_NUMBER         // Floating-point literal
    | STRING_LITERAL      // String literal
    | TRUE                // Boolean literal 'true'
    | FALSE               // Boolean literal 'false'
    | NULL                // Null literal
    | ID                  // Variable reference
    | arrayAccess         // Array element access
    | functionCall        // Function call
    | structAccess
    | classAccess
    | LPAREN expression RPAREN  // Parenthesized expression
    ;

/*
 * LEXER RULES
 * These rules define the tokens of the language
 */

// Comment rules - these are skipped by the parser
SINGLE_LINE_COMMENT: '/todo' .*? '\r'? '\n' -> skip;  // Single-line comment
MULTI_LINE_COMMENT: '/TODO' .*? 'TODO/' -> skip;      // Multi-line comment

// struktury
STRUCT: 'TODOstruct';
CLASS: 'TODOclass';
NEW : 'new';

// Type keywords
INTEGER_TYPE: 'TODOint' ;
DOUBLE_TYPE: 'TODOdouble' | 'TODOfloat64' ;
FLOAT32_TYPE: 'TODOfloat32' ;
BOOL_TYPE: 'TODObool' ;
STRING_TYPE: 'TODOstring' ;

// I/O keywords
PRINT: 'TODOprint' ;
READ: 'TODOread' ;

// IF keyword
IF: 'TODOif' ;
ELSE: 'TODOelse' ;

// LOOP keyword
LOOP: 'TODOloop' ;

// RETURN keyword
RETURN: 'TODOreturn' ;

// VOID keyword
VOID_TYPE: 'TODOvoid' ;

// Boolean operators
AND: 'TODOand' | '&&' ;
OR: 'TODOor' | '||' ;
XOR: 'TODOxor' | '^' ;

// Symbols and operators
LPAREN : '(' ;
RPAREN : ')' ;
LBRACKET : '[' ;
RBRACKET : ']' ;
LBRACE : '{' ;
RBRACE : '}' ;
PLUS : '+' ;
MINUS : '-' ;
MUL : '*' ;
DIV : '/' ;
NOT : '!' ;

// Boolean literals and null
FALSE: 'false' ;
TRUE: 'true' ;
NULL: 'null' ;

// Comparison operators
EQUAL: '==' ;
NOT_EQUAL: '!=' ;
GREATER: '>' ;
LESS: '<' ;
GREATER_EQUAL: '>=' ;
LESS_EQUAL: '<=' ;

// String literals
STRING_LITERAL: '"' (~["\r\n] | '\\"')* '"';

// Identifiers and literals
ID : [a-zA-Z][a-zA-Z0-9]* ;          // Variable names (letters followed by letters/digits)
NUMBER : [0-9]+ ;                     // Integer literals
REAL_NUMBER: [0-9]+ '.' [0-9]+ [fFdD]? ;     // Floating-point literals

// Whitespace - skipped by the parser
WS: [ \t\r\n]+ -> skip ;