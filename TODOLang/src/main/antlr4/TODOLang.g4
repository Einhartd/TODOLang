grammar TODOLang;

prog: ( stat? ';' )*
  ;

stat: READ ID      
      | ID '=' expr0
      | PRINT ID
  ;

expr0: expr1
    | expr1 ADD expr1   
    | expr1 SUB expr1     
  ;

expr1: expr2
    | expr2 MULT expr2
    | expr2 DIV expr2
  ;

expr2: type
    | SUB type
    | TOINT expr2
    | TOREAL expr2
    | '(' expr0 ')'
  ;


type: INT
    | REAL
    | ID
  ;

READ: 'TODOread' ;
PRINT: 'TODOprint' ;
TOINT: '(TODOint)' ;
TOREAL: '(TODOreal)' ;
ID: ('a'..'z'|'A'..'Z')+ ;
ADD: '+' ;
SUB: '-' ;
MULT: '*' ;
DIV: '/' ;
NEWLINE: [\r\n]+ ;
REAL: [0-9]+'.'[0-9]+ ;
INT: [0-9]+ ;

WS: [ \t]+ -> skip ;
