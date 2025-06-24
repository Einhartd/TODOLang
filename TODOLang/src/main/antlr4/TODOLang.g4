grammar TODOLang;
/*
 * ============================================================================
 * TODOLang Grammar Definition
 * ============================================================================
 *
 * This grammar defines the syntax for TODOLang - a programming language with:
 * - Basic data types (int, double, float32, bool, string)
 * - Variables and arrays with initialization support
 * - Functions with parameters and return values
 * - Structures
 * - Control flow statements (if/else, loops)
 * - I/O operations (print, read)
 * - Arithmetic, boolean, and comparison expressions
 * - Type casting between compatible types
 * - Single-line and multi-line comments
 *
 * ============================================================================
 */

/*
 * ============================================================================
 * PARSER RULES
 * ============================================================================
 */

// Root rule - entry point for parsing any TODOLang program
program
    : statement* EOF
    ;

// Statement types supported by the language
// Each statement represents a complete action that can be executed
statement
    : expression ';'         // Expression statement (with mandatory trailing semicolon)
    | declaration           // Variable or array declaration with optional initialization
    | assignment            // Variable or array element assignment
    | printStatement        // Output statement for displaying values to console
    | readStatement         // Input statement for reading user input
    | conditional           // If-else conditional execution
    | loop                  // Loop for repeated execution
    | functionDeclaration   // Function definition with parameters and body
    | structureDeclaration  // Structure definition for composite data types
    | classDeclaration      // Class definition for object-oriented programming
    ;


structureDeclaration
    : STRUCT ID '{' structMember* '}' ';'
    ;

// Structure member - a typed field within a structure
structMember
    : typeSpecifier ID ';'
    ;

// Class declaration - defines a class with both data fields and methods
// Syntax: TODOclass ClassName { fields and methods };
classDeclaration
    : CLASS ID '{' classMember* '}' ';'
    ;

// Class member - can be either a data field or a method (function)
classMember
    : declaration              // Data field declaration
    | functionDeclaration      // Method declaration
    ;

/*
 * ----------------------------------------------------------------------------
 * FUNCTION DEFINITIONS
 * ----------------------------------------------------------------------------
 */

// Function declaration with return type, name, optional parameters, and body
// Syntax: return_type function_name(param1_type param1_name, ...) { statements }
functionDeclaration
    : (INTEGER_TYPE | DOUBLE_TYPE | BOOL_TYPE | STRING_TYPE | VOID_TYPE) ID LPAREN parameterList? RPAREN functionBlock
    ;

// Function parameter list - comma-separated parameters
parameterList
    : parameter (',' parameter)*
    ;

// Single function parameter with type and name
parameter
    : typeSpecifier ID
    ;

// Function body - block containing statements and optional return
functionBlock
    : '{' statement* returnStatement? '}'
    ;

// Return statement - returns a value from function (expression optional for void functions)
returnStatement
    : RETURN expression? ';'
    ;

// Function call - invokes a function with optional arguments
// Syntax: function_name(arg1, arg2, ...)
functionCall
    : ID LPAREN argumentList? RPAREN
    ;

// Structure/class member access using dot notation
// Syntax: object_name.member_name
structAccess
    : ID '.' ID
    ;

// Function call arguments - comma-separated expressions
argumentList
    : expression (',' expression)*
    ;

/*
 * ----------------------------------------------------------------------------
 * CONTROL FLOW STATEMENTS
 * ----------------------------------------------------------------------------
 */

// Loop statement - repeatedly executes block while condition is true
// Syntax: TODOloop (condition) { statements }
loop
    : LOOP LPAREN loopCondition RPAREN loopBlock
    ;

// Loop condition - expression that determines whether to continue looping
loopCondition
    : expression
    ;

// Print statement - outputs values to console
// Can print variables, array elements, string literals, or expression results
printStatement
    : PRINT (ID | arrayAccess | STRING_LITERAL | expression) ';'
    ;

// Read statement - reads input from user into a variable or array element
readStatement
    : READ (ID | arrayAccess) ';'
    ;

// Assignment statement - stores expression result in variable or array element
// Syntax: target = expression;
assignment
    : (ID | arrayAccess) '=' expression ';'
    ;

// Array element access using square bracket notation
// Currently supports only numeric literal indices
arrayAccess
    : ID '[' (NUMBER) ']'
    ;

// Array initializer for setting initial values
// Syntax: {expr1, expr2, expr3, ...}
arrayInitializer
    : '{' expression (',' expression)* '}'
    ;

// Type specifier - can be simple type or array type with size
typeSpecifier
    : type                     // Simple type
    | type '[' NUMBER ']'      // Array type with fixed size
    ;

// Variable and array declarations
declaration
    : type '[' NUMBER ']' ID ('=' arrayInitializer)? ';'  // Array declaration with optional initialization
    | type ID ('=' expression)? ';'                       // Variable declaration with optional initialization
    ;

// Conditional statement - if with optional else clause
conditional
    : ifStatement (elseStatement)?
    ;

// If statement - executes block if condition evaluates to true
ifStatement
    : IF LPAREN condition RPAREN ifBlock
    ;

// Else statement - executes block if condition evaluates to false
elseStatement
    : ELSE elseBlock
    ;

// Code blocks for different statement types
loopBlock
    : block
    ;

ifBlock
    : block
    ;

elseBlock
    : block
    ;

// Condition expression for control flow statements
condition
    : expression
    ;

// Generic code block - group of statements enclosed in curly braces
block
    : '{' statement* '}'
    ;

// Supported data types in TODOLang
type
    : INTEGER_TYPE      // Integer type (TODOint)
    | DOUBLE_TYPE       // Double-precision floating-point (TODOdouble, TODOfloat64)
    | FLOAT32_TYPE      // Single-precision floating-point (TODOfloat32)
    | BOOL_TYPE         // Boolean type (TODObool)
    | STRING_TYPE       // String type (TODOstring)
    | VOID_TYPE         // Void type for functions with no return value
    | ID                // User-defined types (structures, classes)
    ;

/*
 * ----------------------------------------------------------------------------
 * EXPRESSION SYSTEM
 * ----------------------------------------------------------------------------
 * Expressions are organized by operator precedence (lower in grammar = higher precedence)
 */

// Top-level expression entry point
expression
    : booleanExpr
    ;

// Boolean operations (AND, OR, XOR) - lowest precedence level
// All boolean operators have the same precedence and are left-associative
booleanExpr
    : comparison (andorxor comparison)*
    ;

// Boolean operators group
andorxor
    : (AND | OR | XOR)
    ;

// Comparison operators (==, !=, >, <, >=, <=) - precedence level 2
// Non-associative (cannot chain comparisons like a < b < c)
comparison
    : term ( (GREATER | LESS | GREATER_EQUAL | LESS_EQUAL| EQUAL | NOT_EQUAL) term )?
    ;

// Addition and subtraction (+, -) - precedence level 3
// Left-associative operators
term
    : factor ( addsub factor )*
    ;

// Additive operators group
addsub
    : (PLUS | MINUS)
    ;

// Multiplication and division (*, /) - precedence level 4 (higher than addition)
// Left-associative operators
factor
    : unary (muldiv unary)*
    ;

// Multiplicative operators group
muldiv
    : (MUL | DIV)
    ;

// Unary operators (!, -) and type casts - precedence level 5 (highest precedence)
// Right-associative for unary operators
unary
    : (NOT | MINUS) unary       // Logical NOT and unary minus (negation)
    | typeCast                  // Type casting expressions
    | primary                   // Primary expressions (highest precedence)
    ;

// Type casting - explicit conversion between compatible types
// Syntax: (target_type) expression
typeCast
    : LPAREN type RPAREN unary
    ;

// Primary expressions - atomic expressions with highest precedence
primary
    : NUMBER                    // Integer literals (e.g., 42, 0, 1234)
    | REAL_NUMBER              // Floating-point literals (e.g., 3.14, 2.0f)
    | STRING_LITERAL           // String literals (e.g., "hello world")
    | TRUE                     // Boolean literal 'true'
    | FALSE                    // Boolean literal 'false'
    | NULL                     // Null literal representing empty/uninitialized value
    | ID                       // Variable reference
    | arrayAccess              // Array element access (e.g., arr[5])
    | functionCall             // Function invocation
    | structAccess             // Structure/class member access
    | LPAREN expression RPAREN // Parenthesized expression for precedence override
    ;

/*
 * ============================================================================
 * LEXER RULES (TOKENS)
 * ============================================================================
 * Lexer rules define the tokens (terminal symbols) that make up the language.
 * These are the basic building blocks that the parser combines into larger constructs.
 */

/*
 * ----------------------------------------------------------------------------
 * COMMENT TOKENS
 * ----------------------------------------------------------------------------
 * Comments provide documentation and are ignored during parsing
 */

// Single-line comment - starts with '/todo' and continues to end of line
SINGLE_LINE_COMMENT: '/todo' .*? '\r'? '\n' -> skip;

// Multi-line comment - enclosed between '/TODO' and 'TODO/'
// Can span multiple lines and contain any characters except the closing sequence
MULTI_LINE_COMMENT: '/TODO' .*? 'TODO/' -> skip;

/*
 * ----------------------------------------------------------------------------
 * KEYWORD TOKENS
 * ----------------------------------------------------------------------------
 * Reserved words with special meaning in the language
 */

// Object-oriented programming keywords
STRUCT: 'TODOstruct';          // Structure definition keyword
CLASS: 'TODOclass';            // Class definition keyword

// Data type keywords
INTEGER_TYPE: 'TODOint' ;                     // 32-bit signed integer type
DOUBLE_TYPE: 'TODOdouble' | 'TODOfloat64' ;   // 64-bit floating-point type
FLOAT32_TYPE: 'TODOfloat32' ;                 // 32-bit floating-point type
BOOL_TYPE: 'TODObool' ;                       // Boolean type (true/false)
STRING_TYPE: 'TODOstring' ;                   // String type for text data

// Input/Output operation keywords
PRINT: 'TODOprint' ;           // Output/print statement keyword
READ: 'TODOread' ;             // Input/read statement keyword

// Control flow keywords
IF: 'TODOif' ;                 // Conditional statement keyword
ELSE: 'TODOelse' ;             // Alternative branch keyword
LOOP: 'TODOloop' ;             // Loop statement keyword
RETURN: 'TODOreturn' ;         // Function return keyword
VOID_TYPE: 'TODOvoid' ;        // Void return type for functions

// Boolean operation keywords (with alternative symbol representations)
AND: 'TODOand' | '&&' ;        // Logical AND operation
OR: 'TODOor' | '||' ;          // Logical OR operation
XOR: 'TODOxor' | '^' ;         // Logical XOR (exclusive OR) operation

/*
 * ----------------------------------------------------------------------------
 * PUNCTUATION AND OPERATOR TOKENS
 * ----------------------------------------------------------------------------
 * Symbols used for grouping, operations, and language syntax
 */

// Grouping and delimiter symbols
LPAREN : '(' ;                 // Left parenthesis for grouping and function calls
RPAREN : ')' ;                 // Right parenthesis
LBRACKET : '[' ;               // Left square bracket for array indexing and declarations
RBRACKET : ']' ;               // Right square bracket
LBRACE : '{' ;                 // Left curly brace for code blocks and initializers
RBRACE : '}' ;                 // Right curly brace

// Arithmetic operation symbols
PLUS : '+' ;                   // Addition operator
MINUS : '-' ;                  // Subtraction operator (also unary minus)
MUL : '*' ;                    // Multiplication operator
DIV : '/' ;                    // Division operator
NOT : '!' ;                    // Logical negation operator

// Comparison operation symbols
EQUAL: '==' ;                  // Equality comparison
NOT_EQUAL: '!=' ;              // Inequality comparison
GREATER: '>' ;                 // Greater than comparison
LESS: '<' ;                    // Less than comparison
GREATER_EQUAL: '>=' ;          // Greater than or equal comparison
LESS_EQUAL: '<=' ;             // Less than or equal comparison

/*
 * ----------------------------------------------------------------------------
 * LITERAL VALUE TOKENS
 * ----------------------------------------------------------------------------
 * Tokens representing constant values in source code
 */

// Boolean literal values
FALSE: 'false' ;               // Boolean false constant
TRUE: 'true' ;                 // Boolean true constant

// Null/empty value literal
NULL: 'null' ;                 // Represents null/uninitialized/empty value

// String literals - text enclosed in double quotes
// Supports escaped quote characters with \"
STRING_LITERAL: '"' (~["\r\n] | '\\"')* '"';

/*
 * ----------------------------------------------------------------------------
 * IDENTIFIER AND NUMERIC TOKENS
 * ----------------------------------------------------------------------------
 * Tokens for user-defined names and numeric constants
 */

// Identifiers - user-defined names for variables, functions, types, etc.
// Must start with letter, followed by any combination of letters and digits
ID : [a-zA-Z][a-zA-Z0-9]* ;

// Integer numeric literals - sequence of decimal digits
NUMBER : [0-9]+ ;

// Floating-point numeric literals - digits.digits with optional type suffix
// Suffix can be f/F (float) or d/D (double) to specify precision
REAL_NUMBER: [0-9]+ '.' [0-9]+ [fFdD]? ;

/*
 * ----------------------------------------------------------------------------
 * WHITESPACE TOKEN
 * ----------------------------------------------------------------------------
 * Characters that separate tokens but have no semantic meaning
 */

// Whitespace characters - spaces, tabs, carriage returns, and newlines
// These are skipped during parsing and serve only to separate other tokens
WS: [ \t\r\n]+ -> skip ;