#!/bin/bash

bison -d activ.y
flex activ.l
gcc activ.tab.c lex.yy.c -o checker.exe -lfl
./checker.exe