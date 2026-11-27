%{
#include <stdio.h>

int yylex(void);
void yyerror(const char *s);
%}

%token NUMBER LBRACKET RBRACKET INVALID
%left MULTIPLY

%%

input:
    expression
    ;

expression:
    NUMBER
    | expression MULTIPLY expression
    | LBRACKET expression RBRACKET
    ;

%%

void yyerror(const char *s) {
    printf("no\n");
}

int main() {
    if (yyparse() == 0) {
        printf("yes\n");
    }

    return 0;
}