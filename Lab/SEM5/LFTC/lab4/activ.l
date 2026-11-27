%{
#include "activ.tab.h"
%}

%%

[0-9]+      { return NUMBER; }
"["         { return LBRACKET; }
"]"         { return RBRACKET; }
"*"         { return MULTIPLY; }
[ \t\n]+    { }
.           { return INVALID; }

%%

int yywrap() {
    return 1;
}