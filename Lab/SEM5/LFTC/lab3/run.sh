#!/bin/bash

flex lex.l
gcc lex.yy.c -o lexer.exe -lfl
./lexer.exe < program.txt