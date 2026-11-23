%{
    #include <stdio.h>
    #include <stdlib.h>
    #include <string.h>

    #define MAX_SYMBOLS 1024
    #define MAX_LENGTH 256

    int line = 1;
    int column = 1;

    int errors = 0;

    typedef struct {
    int code;
    char text[MAX_LENGTH];
    } Token;

    Token tokens[MAX_SYMBOLS];
    int token_count = 0;

    char identifiers[MAX_SYMBOLS][MAX_LENGTH];
    int identifier_count = 0;

    char constants[MAX_SYMBOLS][MAX_LENGTH];
    int constant_count = 0;

    void add_token(int code, const char *text) {
        if (token_count >= MAX_SYMBOLS) {
            fprintf(stderr, "Too many tokens\n");
            exit(1);
        }

        tokens[token_count].code = code;
        strcpy(tokens[token_count].text, text);
        token_count++;
    }

    int add_symbol(char table[][MAX_LENGTH], int *count, const char *text) {
        for (int i = 0; i < *count; i++) {
            if (strcmp(table[i], text) == 0) {
                return i;
            }
        }

        if (*count >= MAX_SYMBOLS) {
            fprintf(stderr, "Symbol table is full\n");
            exit(1);
        }

        strcpy(table[*count], text);
        return (*count)++;
    }
%}

DIGIT       [0-9]
LETTER      [a-zA-Z_]
IDENTIFIER  {LETTER}({LETTER}|{DIGIT})*
INTEGER     {DIGIT}+
DECIMAL     {DIGIT}+"."{DIGIT}+
NUMBER      {DIGIT}+("."{DIGIT}+)? 
STRING      \"[^\"\n]*\"

%%
"int"       { add_token(11, yytext); }
"double"    { add_token(12, yytext); }
"string"    { add_token(13, yytext); }

"cin"       { add_token(30, yytext); }
"cout"      { add_token(31, yytext); }
"if"        { add_token(32, yytext); }
"else"      { add_token(33, yytext); }
"while"     { add_token(34, yytext); }
"return"    { add_token(35, yytext); }
"struct"    { add_token(36, yytext); }
"main"      { add_token(37, yytext); }

"daca"      { add_token(38, yytext); }
"atunci"    { add_token(39, yytext); }
"sfarsitdaca" { add_token(40, yytext); }


"=="        { add_token(19, yytext); }
"!="        { add_token(20, yytext); }
"<="        { add_token(23, yytext); }
">="        { add_token(24, yytext); }
"<<"        { add_token(26, yytext); }
">>"        { add_token(27, yytext); }
"&&"        { add_token(28, yytext); }
"||"        { add_token(29, yytext); }

{STRING}    { add_token(1, yytext); }
{NUMBER}    { add_token(1, yytext); }
{IDENTIFIER} { add_token(0, yytext); }

";"         { add_token(2, yytext); }
"("         { add_token(3, yytext); }
")"         { add_token(4, yytext); }
"{"         { add_token(5, yytext); }
"}"         { add_token(6, yytext); }
","         { add_token(7, yytext); }
"."         { add_token(8, yytext); }
"\""        { add_token(9, yytext); }
"'"         { add_token(10, yytext); }

"+"         { add_token(14, yytext); }
"-"         { add_token(15, yytext); }
"*"         { add_token(16, yytext); }
"/"         { add_token(17, yytext); }
"%"         { add_token(18, yytext); }

"<"         { add_token(21, yytext); }
">"         { add_token(22, yytext); }
"="         { add_token(25, yytext); }

[ \t\r]+    { }
\n          { line++; column = 1; }
%%

int main(int argc, char **argv) {
    yylex();

    FILE *fip = fopen("FIP.txt", "w");
    FILE *ts_id = fopen("TS_id.txt", "w");
    FILE *ts_const = fopen("TS_const.txt", "w");

    if (!fip || !ts_id || !ts_const) {
        perror("Could not create output files");
        return 1;
    }

    for (int i = 0; i < token_count; i++) {
        int code = tokens[i].code;
        int position = -1;

        if (code == 0) {
            position = add_symbol(identifiers, &identifier_count, tokens[i].text);
        } else if (code == 1) {
            position = add_symbol(constants, &constant_count, tokens[i].text);
        }

        fprintf(fip, "%d %d\n", code, position);
    }

    for (int i = 0; i < identifier_count; i++) {
        fprintf(ts_id, "%s\n", identifiers[i]);
    }

    for (int i = 0; i < constant_count; i++) {
        fprintf(ts_const, "%s\n", constants[i]);
    }

    fclose(fip);
    fclose(ts_id);
    fclose(ts_const);

    return errors ? 1 : 0;
}