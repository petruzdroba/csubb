%{
    #include <stdio.h>
    #include <stdlib.h>

    extern int line;

    int yylex(void);
    void yyerror(const char *message);
%}

%define parse.error verbose

%union {
    char *str;
}

%token INT DOUBLE STRING_TYPE

%token <str> IDENTIFIER_TOKEN CONSTANT

%token CIN COUT IF ELSE WHILE RETURN STRUCT MAIN

%token PLUS MINUS MULTIPLY DIVIDE MODULO
%token EQ NE LT GT LE GE
%token ASSIGN
%token SHL SHR
%token AND OR

%token SEMICOLON
%token LPAREN RPAREN
%token LBRACE RBRACE
%token COMMA DOT
%token DOUBLE_QUOTE SINGLE_QUOTE

%left OR
%left AND
%nonassoc EQ NE LT GT LE GE
%left PLUS MINUS
%left MULTIPLY DIVIDE MODULO

%precedence LOWER_THAN_ELSE
%precedence ELSE
%precedence UMINUS

%%

program:
    struct_definitions main_function
    ;

struct_definitions:
    %empty
    | struct_definitions struct_definition
    ;

struct_definition:
    STRUCT IDENTIFIER_TOKEN LBRACE field_declarations RBRACE SEMICOLON
    ;

field_declarations:
    %empty
    | field_declarations type IDENTIFIER_TOKEN SEMICOLON
    ;

main_function:
    INT MAIN LPAREN RPAREN block
    ;

block:
    LBRACE statement_list RBRACE
    ;

statement_list:
    %empty
    | statement_list statement
    ;

statement:
    declaration
    | assignment
    | input_statement
    | output_statement
    | return_statement
    | if_statement
    | while_statement
    | block
    ;

type:
    INT
    | DOUBLE
    | STRING_TYPE
    | IDENTIFIER_TOKEN
    ;

declaration:
    type declarator_list SEMICOLON
    ;

declarator_list:
    declarator
    | declarator_list COMMA declarator
    ;

declarator:
    IDENTIFIER_TOKEN
    | IDENTIFIER_TOKEN ASSIGN expression
    ;

assignment:
    variable ASSIGN expression SEMICOLON
    ;

variable:
    IDENTIFIER_TOKEN
    | IDENTIFIER_TOKEN DOT IDENTIFIER_TOKEN
    ;

input_statement:
    CIN SHR variable input_tail SEMICOLON
    ;

input_tail:
    %empty
    | input_tail SHR variable
    ;

output_statement:
    COUT SHL expression output_tail SEMICOLON
    ;

output_tail:
    %empty
    | output_tail SHL expression
    ;

return_statement:
    RETURN expression SEMICOLON
    ;

if_statement:
    IF LPAREN expression RPAREN statement %prec LOWER_THAN_ELSE
    | IF LPAREN expression RPAREN statement ELSE statement
    ;

while_statement:
    WHILE LPAREN expression RPAREN statement
    ;

expression:
    CONSTANT
    | variable
    | LPAREN expression RPAREN
    | expression PLUS expression
    | expression MINUS expression
    | expression MULTIPLY expression
    | expression DIVIDE expression
    | expression MODULO expression
    | expression EQ expression
    | expression NE expression
    | expression LT expression
    | expression GT expression
    | expression LE expression
    | expression GE expression
    | expression AND expression
    | expression OR expression
    | MINUS expression %prec UMINUS
    ;

%%

void yyerror(const char *message) {
    fprintf(stderr, "err: %s\n", message);
}

int main(void) {
    int result = yyparse();

    if (result == 0) {
        printf("ok\n");
    }

    return result;
}