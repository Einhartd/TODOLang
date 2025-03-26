grammar TODOLang;

prog: ( stat? NEWLINE )*
  ;

stat: WRITE ID      
      | ID '=' expr
      | READ ID
  ;

expr: value MULT expr   
    | value DIV expr   
    | value ADD expr     
    | value SUB expr     
    | value
    | '(' expr ')'
  ;

value: ID
    | INT
  ;



WRITE: 'TODOwrite' ;
READ: 'TODOread' ;
ID: ('a'..'z'|'A'..'Z')+ ;
ADD: '+' ;
SUB: '-' ;
MULT: '*' ;
DIV: '/' ;
NEWLINE: [\r\n]+ ;
INT: [0-9]+ ;

WS: [ \t]+ -> skip ;
