grammar TODOLang;

prog: ( stat? NEWLINE )*
  ;

stat: WRITE ID      
      | ID '=' expr0
      | READ ID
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

WRITE: 'TODOwrite' ;
READ: 'TODOread' ;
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
