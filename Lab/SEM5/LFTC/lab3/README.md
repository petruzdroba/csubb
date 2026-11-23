## What to do
Basically build the same lexical analyzer from [[LFTC_Lab1_P2]], but this time using a LEX/FLEX 

### What is Lex/Flex
#### Lex
- tool that generates lexical analyzers, using regex (regular expressions) to descirbe the rules
- takes rules and generates a C program that recognizes the tokens

#### Flex
- Fast Lexical Analyzer Generator -> modern faster, compatible (*mostly* with Lex)

### Workflow
Flex specification -> process -> generate source -> compiled executable

### File
a `.l` file with 3 sections:
1. C declarations (*headers, variables*)
2. Definitions (*digits, letter, identifier etc.*)
3. Rules and actions


## REgex
| Token      | Definition                                                        |
| ---------- | ----------------------------------------------------------------- |
| DIGIT      | A digit from 0 to 9                                               |
| LETTER     | An ASCII letter or underscore                                     |
| IDENTIFIER | Starts with a letter or underscore, followed by letters or digits |
| INTEGER    | One or more digits                                                |
| DECIMAL    | Digits, decimal point, digits                                     |
| NUMBER     | Integer or decimal                                                |
| STRING     | Double-quoted string without newlines                             |

## How to diff `=` from `==`
Flex uses the longest matching rule (like our anal lex from [[LFTC_Lab2_P2]])
Same for `int` (keyword) vs `int_var_2016`(identifier for a variable)