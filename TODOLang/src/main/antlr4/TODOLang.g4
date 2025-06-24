grammar TODOLang;

/*
 * =============================================================================
 * TODOLang PROGRAMMING LANGUAGE GRAMMAR
 * =============================================================================
 * This file defines the complete grammar for the TODOLang programming language
 * using ANTLR4. The language supports:
 * - Basic data types (int, double, float32, bool, string)
 * - Structures and classes with methods
 * - Arrays and element access
 * - Functions with parameters and return values
 * - Control flow statements (if/else, loops)
 * - I/O operations (print, read)
 * - Single-line and multi-line comments
 * =============================================================================
 */

/*
 * =============================================================================
 * PARSER RULES
 * =============================================================================
 * Define the syntactic structure of the language, starting from the highest
 * level (program) down to the most detailed elements (primary expressions)
 */

// -----------------------------------------------------------------------------
// PROGRAM STRUCTURE
// -----------------------------------------------------------------------------

/**
 * Root of the grammar - a program consists of a sequence of statements
 * followed by end-of-file marker (EOF)
 */
program
    : statement* EOF
    ;

/**
 * Statement - main building block of the program
 * Supports all types of statements available in the language
 */
statement
    : classDeclaration      // Class declaration
    | expression ';'        // Expression with semicolon
    | declaration          // Variable declaration
    | assignment           // Value assignment
    | printStatement       // Print statement
    | readStatement        // Read statement
    | conditional          // Conditional statement (if/else)
    | loop                 // Loop statement
    | functionDeclaration  // Function declaration
    | structDeclaration    // Structure declaration
    | classInstantiation   // Class object creation
    ;

// -----------------------------------------------------------------------------
// CLASSES AND OBJECTS
// -----------------------------------------------------------------------------

/**
 * Class declaration - defines a new object type
 * Syntax: TODOclass ClassName { members... };
 */
classDeclaration
    : CLASS ID '{' classMember* '}' ';'
    ;

/**
 * Class member - can be either a field or a method
 */
classMember
    : type ID ';'              # classField    // Class field
    | methodDeclaration        # classMethod   // Class method
    ;

/**
 * Class method declaration
 * Supports all return types including user-defined types
 */
methodDeclaration
    : (INTEGER_TYPE
      | DOUBLE_TYPE
      | FLOAT32_TYPE
      | BOOL_TYPE
      | STRING_TYPE
      | VOID_TYPE
      | ID                     // User-defined type (struct/class)
      )
      ID LPAREN parameterList? RPAREN functionBlock
    ;

/**
 * Class instantiation - creating an instance of a class
 * Syntax: ClassName object = new ClassName();
 */
classInstantiation
    : ID ID '=' NEW ID '(' ')' ';'
    ;

/**
 * Class member access (fields and methods)
 */
classAccess
    : ID '.' ID                             # fieldAccess    // Field access
    | ID '.' ID '(' argumentList? ')'       # methodCall     // Method call
    ;

// -----------------------------------------------------------------------------
// FUNCTIONS
// -----------------------------------------------------------------------------

/**
 * Function declaration with return type, parameters, and body
 */
functionDeclaration
    : (INTEGER_TYPE | DOUBLE_TYPE | BOOL_TYPE | STRING_TYPE | VOID_TYPE)
      ID LPAREN parameterList? RPAREN functionBlock
    ;

/**
 * Parameter list - comma-separated function parameters
 */
parameterList
    : parameter (',' parameter)*
    ;

/**
 * Single function parameter (type + name)
 */
parameter
    : typeSpecifier ID
    ;

/**
 * Function body - block of statements with optional return statement
 */
functionBlock
    : '{' statement* returnStatement? '}'
    ;

/**
 * Return statement - returns a value from function
 */
returnStatement
    : RETURN expression? ';'
    ;

/**
 * Function call with argument list
 */
functionCall
    : ID LPAREN argumentList? RPAREN
    ;

/**
 * Argument list - comma-separated expressions
 */
argumentList
    : expression (',' expression)*
    ;

// -----------------------------------------------------------------------------
// STRUCTURES
// -----------------------------------------------------------------------------

/**
 * Structure declaration - composite data type
 * Syntax: TODOstruct StructName { fields... };
 */
structDeclaration
    : STRUCT ID '{' structField+ '}' ';'
    ;

/**
 * Structure field - type and name
 */
structField
    : type ID ';'
    ;

/**
 * Structure field access
 * Syntax: structure.field
 */
structAccess
    : ID '.' ID
    ;

// -----------------------------------------------------------------------------
// CONTROL FLOW STATEMENTS
// -----------------------------------------------------------------------------

/**
 * TODOloop - executes code block while condition is true
 */
loop
    : LOOP LPAREN loopCondition RPAREN loopBlock
    ;

/**
 * Loop condition - boolean expression
 */
loopCondition
    : expression
    ;

/**
 * Loop code block
 */
loopBlock
    : block
    ;

/**
 * Conditional statement - if with optional else
 */
conditional
    : ifStatement (elseStatement)?
    ;

/**
 * If part of conditional statement
 */
ifStatement
    : IF LPAREN condition RPAREN ifBlock
    ;

/**
 * Else part of conditional statement
 */
elseStatement
    : ELSE elseBlock
    ;

/**
 * Code blocks for conditional statements
 */
ifBlock
    : block
    ;

elseBlock
    : block
    ;

/**
 * Condition for conditional statement
 */
condition
    : expression
    ;

/**
 * Code block - sequence of statements in curly braces
 */
block
    : '{' statement* '}'
    ;

// -----------------------------------------------------------------------------
// I/O STATEMENTS
// -----------------------------------------------------------------------------

/**
 * Print statement - outputs value of variable, expression, or literal
 */
printStatement
    : PRINT (ID | arrayAccess | structAccess | STRING_LITERAL | expression) ';'
    ;

/**
 * Read statement - reads value into variable or array element
 */
readStatement
    : READ (ID | arrayAccess) ';'
    ;

// -----------------------------------------------------------------------------
// VARIABLES AND ASSIGNMENTS
// -----------------------------------------------------------------------------

/**
 * Assignment - to variable, struct field, or array element
 */
assignment
    : structAccess '=' expression ';'        // Assignment to struct field
    | (ID | arrayAccess) '=' expression ';'  // Assignment to variable/array
    ;

/**
 * Variable declaration with optional initialization
 * Supports both simple variables and arrays
 */
declaration
    : type '[' NUMBER ']' ID ('=' arrayInitializer)? ';'  // Array declaration
    | type ID ('=' expression)? ';'                       // Variable declaration
    ;

/**
 * Type specifier - simple or array type
 */
typeSpecifier
    : type                    // Simple type
    | type '[' NUMBER ']'     // Array type
    ;

/**
 * Data types supported by the language
 */
type
    : INTEGER_TYPE    // Integer numbers (TODOint)
    | DOUBLE_TYPE     // Double precision floating-point numbers
    | FLOAT32_TYPE    // Single precision floating-point numbers
    | BOOL_TYPE       // Boolean values (TODObool)
    | STRING_TYPE     // String values (TODOstring)
    | VOID_TYPE       // Void type (for functions)
    | ID              // User-defined types (structs/classes)
    ;

// -----------------------------------------------------------------------------
// ARRAYS
// -----------------------------------------------------------------------------

/**
 * Array element access - numeric indexing only
 */
arrayAccess
    : ID '[' (NUMBER) ']'
    ;

/**
 * Array initializer - list of expressions in curly braces
 */
arrayInitializer
    : '{' expression (',' expression)* '}'
    ;

// -----------------------------------------------------------------------------
// EXPRESSIONS
// -----------------------------------------------------------------------------

/**
 * Expression - top level of expression hierarchy
 */
expression
    : booleanExpr
    ;

/**
 * Boolean expressions (AND, OR, XOR) - all at same precedence level
 */
booleanExpr
    : comparison (andorxor comparison)*
    ;

/**
 * Boolean operators
 */
andorxor
    : (AND | OR | XOR)
    ;

/**
 * Comparison operators (>, <, >=, <=, ==, !=) - precedence level 2
 */
comparison
    : term ( (GREATER | LESS | GREATER_EQUAL | LESS_EQUAL| EQUAL | NOT_EQUAL) term )?
    ;

/**
 * Addition and subtraction (+, -) - precedence level 3
 */
term
    : factor ( addsub factor )*
    ;

/**
 * Addition and subtraction operators
 */
addsub
    : (PLUS | MINUS)
    ;

/**
 * Multiplication and division (*, /) - precedence level 4
 */
factor
    : unary (muldiv unary)*
    ;

/**
 * Multiplication and division operators
 */
muldiv
    : (MUL | DIV)
    ;

/**
 * Unary operators (!, -) and type casting - precedence level 5
 */
unary
    : (NOT | MINUS) unary   // Logical negation and unary minus
    | typeCast              // Type casting
    | primary               // Primary expression
    ;

/**
 * Type casting - conversion between types
 * Syntax: (type) expression
 */
typeCast
    : LPAREN type RPAREN unary
    ;

/**
 * Primary expressions - highest precedence level (level 6)
 * Includes literals, variables, function calls, etc.
 */
primary
    : NUMBER                           // Integer literal
    | REAL_NUMBER                      // Floating-point literal
    | STRING_LITERAL                   // String literal
    | TRUE                             // Boolean literal 'true'
    | FALSE                            // Boolean literal 'false'
    | NULL                             // Null literal
    | ID                               // Variable reference
    | arrayAccess                      // Array element access
    | functionCall                     // Function call
    | structAccess                     // Structure field access
    | classAccess                      // Class member access
    | LPAREN expression RPAREN         // Parenthesized expression
    ;

/*
 * =============================================================================
 * LEXER RULES
 * =============================================================================
 * Define the tokens of the language - smallest meaningful units
 * Tokens are recognized in the order they are defined
 */

// -----------------------------------------------------------------------------
// COMMENTS
// -----------------------------------------------------------------------------

/**
 * Single-line comment - from '/todo' to end of line
 * Skipped by the parser
 */
SINGLE_LINE_COMMENT: '/todo' .*? '\r'? '\n' -> skip;

/**
 * Multi-line comment - from '/TODO' to 'TODO/'
 * Skipped by the parser
 */
MULTI_LINE_COMMENT: '/TODO' .*? 'TODO/' -> skip;

// -----------------------------------------------------------------------------
// KEYWORDS - STRUCTURES AND CLASSES
// -----------------------------------------------------------------------------

STRUCT: 'TODOstruct';    // Keyword for structures
CLASS: 'TODOclass';      // Keyword for classes
NEW : 'new';             // Keyword for object creation

// -----------------------------------------------------------------------------
// KEYWORDS - DATA TYPES
// -----------------------------------------------------------------------------

INTEGER_TYPE: 'TODOint' ;                           // Integer type
DOUBLE_TYPE: 'TODOdouble' | 'TODOfloat64' ;         // Double precision floating-point type
FLOAT32_TYPE: 'TODOfloat32' ;                       // Single precision floating-point type
BOOL_TYPE: 'TODObool' ;                             // Boolean type
STRING_TYPE: 'TODOstring' ;                         // String type
VOID_TYPE: 'TODOvoid' ;                             // Void type

// -----------------------------------------------------------------------------
// KEYWORDS - I/O OPERATIONS
// -----------------------------------------------------------------------------

PRINT: 'TODOprint' ;     // Print statement
READ: 'TODOread' ;       // Read statement

// -----------------------------------------------------------------------------
// KEYWORDS - CONTROL FLOW
// -----------------------------------------------------------------------------

IF: 'TODOif' ;           // Conditional statement if
ELSE: 'TODOelse' ;       // Conditional statement else
LOOP: 'TODOloop' ;       // Loop statement
RETURN: 'TODOreturn' ;   // Return statement

// -----------------------------------------------------------------------------
// BOOLEAN OPERATORS
// -----------------------------------------------------------------------------

AND: 'TODOand' | '&&' ;  // Logical AND operator (both word and symbol forms)
OR: 'TODOor' | '||' ;    // Logical OR operator (both word and symbol forms)
XOR: 'TODOxor' | '^' ;   // Logical XOR operator (both word and symbol forms)

// -----------------------------------------------------------------------------
// SYMBOLS AND ARITHMETIC OPERATORS
// -----------------------------------------------------------------------------

// Brackets and separators
LPAREN : '(' ;           // Left parenthesis
RPAREN : ')' ;           // Right parenthesis
LBRACKET : '[' ;         // Left square bracket
RBRACKET : ']' ;         // Right square bracket
LBRACE : '{' ;           // Left curly brace
RBRACE : '}' ;           // Right curly brace

// Arithmetic operators
PLUS : '+' ;             // Addition
MINUS : '-' ;            // Subtraction
MUL : '*' ;              // Multiplication
DIV : '/' ;              // Division
NOT : '!' ;              // Logical negation

// -----------------------------------------------------------------------------
// BOOLEAN LITERALS AND NULL
// -----------------------------------------------------------------------------

FALSE: 'false' ;         // Boolean false value
TRUE: 'true' ;           // Boolean true value
NULL: 'null' ;           // Null value

// -----------------------------------------------------------------------------
// COMPARISON OPERATORS
// -----------------------------------------------------------------------------

EQUAL: '==' ;            // Equality
NOT_EQUAL: '!=' ;        // Inequality
GREATER: '>' ;           // Greater than
LESS: '<' ;              // Less than
GREATER_EQUAL: '>=' ;    // Greater than or equal
LESS_EQUAL: '<=' ;       // Less than or equal

// -----------------------------------------------------------------------------
// LITERALS
// -----------------------------------------------------------------------------

/**
 * String literal - sequence of characters in quotes
 * Supports escape sequences for quotes
 */
STRING_LITERAL: '"' (~["\r\n] | '\\"')* '"';

/**
 * Identifier - name of variable, function, class, etc.
 * Starts with letter, can contain letters and digits
 */
ID : [a-zA-Z][a-zA-Z0-9]* ;

/**
 * Integer literal - sequence of digits
 */
NUMBER : [0-9]+ ;

/**
 * Floating-point literal - number with decimal part
 * Optional suffix f/F/d/D specifies precision
 */
REAL_NUMBER: [0-9]+ '.' [0-9]+ [fFdD]? ;

// -----------------------------------------------------------------------------
// WHITESPACE
// -----------------------------------------------------------------------------

/**
 * Whitespace characters (spaces, tabs, newlines)
 * Skipped by the parser
 */
WS: [ \t\r\n]+ -> skip ;