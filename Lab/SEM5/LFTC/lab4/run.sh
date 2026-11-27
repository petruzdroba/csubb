#!/bin/bash

bison -d parser.y
flex lex.l
gcc parser.tab.c lex.yy.c -o analyzer.exe
./analyzer.exe < program.txt