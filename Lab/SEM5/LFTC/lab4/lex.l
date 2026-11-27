%{
    #include <stdio.h>
    #include <stdlib.h>
    #include <string.h>
    #include "parser.tab.h"

    int line = 0;
    int column = 1;

    int errors = 0;
%}

%option noyywrap

DIGIT       [0-9]
LETTER      [a-zA-Z_]
IDENTIFIER  {LETTER}({LETTER}|{DIGIT})*
NUMBER      {DIGIT}+("."{DIGIT}+)?
STRING      \"[^\"\n]*\"

%%

"int"       { return INT; }
"double"    { return DOUBLE; }
"string"    { return STRING_TYPE; }

"cin"       { return CIN; }
"cout"      { return COUT; }
"if"        { return IF; }
"else"      { return ELSE; }
"while"     { return WHILE; }
"return"    { return RETURN; }
"struct"    { return STRUCT; }
"main"      { return MAIN; }

"=="        { return EQ; }
"!="        { return NE; }
"<="        { return LE; }
">="        { return GE; }
"<<"        { return SHL; }
">>"        { return SHR; }
"&&"        { return AND; }
"||"        { return OR; }

{STRING}    { yylval.str = strdup(yytext); return CONSTANT; }
{NUMBER}    { yylval.str = strdup(yytext); return CONSTANT; }
{IDENTIFIER} { yylval.str = strdup(yytext); return IDENTIFIER_TOKEN; }

";"         { return SEMICOLON; }
"("         { return LPAREN; }
")"         { return RPAREN; }
"{"         { return LBRACE; }
"}"         { return RBRACE; }
","         { return COMMA; }
"."         { return DOT; }
"\""        { return DOUBLE_QUOTE; }
"'"         { return SINGLE_QUOTE; }

"+"         { return PLUS; }
"-"         { return MINUS; }
"*"         { return MULTIPLY; }
"/"         { return DIVIDE; }
"%"         { return MODULO; }

"<"         { return LT; }
">"         { return GT; }
"="         { return ASSIGN; }

[ \t\r]+    { }
\n          { line++; column = 1; }

.           {
                fprintf(stderr, "Unknown character '%s' at line %d\n", yytext, line);
                errors++;
            }

%%