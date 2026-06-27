/**
 * Gramática ANTLR4 para um subconjunto da linguagem Pascal.
 *
 * Baseada na especificação ISO 7185 (Pascal padrão), adaptada para fins didáticos
 * na disciplina de Construção de Compiladores — DC/UFSCar.
 *
 * Subconjunto suportado:
 *   - Tipos: integer, real, boolean, char, string, array unidimensional
 *   - Constantes (const) e variáveis (var)
 *   - Procedimentos e funções com parâmetros (por valor e por referência)
 *   - Comandos: atribuição, if/then/else, while, for, begin/end
 *   - E/S: writeln, write, readln, read
 *   - Operadores: aritméticos, lógicos e relacionais
 *   - Comentários: { }, (* *) e //
 *   - Case-insensitive (program = PROGRAM = Program)
 *
 * Fonte original: https://en.wikipedia.org/wiki/Pascal_(programming_language)
 */
grammar Pascal;

options {
    // Pascal é case-insensitive: BEGIN = begin = Begin
    caseInsensitive = true;
}

// ─── Regra inicial ───────────────────────────────────────────────────────────
// Um programa Pascal começa com "program Nome;", seguido de declarações opcionais
// de constantes, variáveis e subprogramas, e termina com um bloco principal e ".".

programa
    : PROGRAM IDENT SEMI
      secaoConst?       // seção de constantes (opcional)
      secaoVar?         // seção de variáveis globais (opcional)
      subprograma*      // zero ou mais procedimentos/funções
      blocoComandos DOT EOF
    ;

// ─── Seções de declaração ─────────────────────────────────────────────────────

// Seção de constantes: const NOME = valor;
secaoConst
    : CONST declaracaoConst+
    ;

// Uma declaração de constante: ex: MAX = 100;
declaracaoConst
    : IDENT EQUALS literal SEMI
    ;

// Seção de variáveis: var a, b: integer;
secaoVar
    : VAR declaracaoVar+
    ;

// Uma declaração de variáveis: ex: x, y: real;
declaracaoVar
    : listaIdents COLON tipo SEMI
    ;

// Lista de identificadores separados por vírgula: a, b, c
listaIdents
    : IDENT (COMMA IDENT)*
    ;

// Tipo de variável: simples ou array unidimensional
// Ex: integer   ou   array[1..10] of real
tipo
    : tipoSimples
    | ARRAY LBRACKET NUM_INT DOTDOT NUM_INT RBRACKET OF tipoSimples
    ;

// Tipos primitivos suportados
tipoSimples
    : INTEGER_KW   // números inteiros → int em C
    | REAL_KW      // números reais    → double em C
    | BOOLEAN_KW   // verdadeiro/falso → int em C (0 ou 1)
    | CHAR_KW      // caractere único  → char em C
    | STRING_KW    // cadeia de texto  → char[256] em C
    ;

// ─── Subprogramas ─────────────────────────────────────────────────────────────

subprograma
    : procedimento
    | funcao
    ;

// Procedimento: não retorna valor (void em C)
// Ex: procedure Imprimir(x: integer);
procedimento
    : PROCEDURE IDENT (LPAREN listaParametros RPAREN)? SEMI
      secaoVar?
      blocoComandos SEMI
    ;

// Função: retorna um valor do tipo declarado após ":"
// Ex: function Soma(a, b: integer): integer;
// O retorno é feito atribuindo ao nome da função: Soma := a + b;
funcao
    : FUNCTION IDENT (LPAREN listaParametros RPAREN)? COLON tipoSimples SEMI
      secaoVar?
      blocoComandos SEMI
    ;

// Lista de grupos de parâmetros separados por ";"
// Ex: (a, b: integer; var c: real)
listaParametros
    : grupoParametro (SEMI grupoParametro)*
    ;

// Grupo de parâmetros do mesmo tipo
// "var" indica passagem por referência (ponteiro em C)
grupoParametro
    : VAR? listaIdents COLON tipoSimples
    ;

// ─── Bloco de comandos ────────────────────────────────────────────────────────
// Bloco delimitado por begin...end contendo comandos separados por ";"

blocoComandos
    : BEGIN comando (SEMI comando)* SEMI? END
    ;

// Um comando pode ser qualquer uma das construções abaixo, ou vazio (;; é válido)
comando
    : atribuicao
    | chamadaProc
    | condicional
    | repeticaoWhile
    | repeticaoFor
    | blocoComandos     // blocos aninhados são permitidos
    | writeln
    | readln
    | /* vazio */       // ponto-e-vírgula extra é ignorado
    ;

// Atribuição: variavel := expressão
// Também usada para retorno de função: NomeFuncao := valor
atribuicao
    : variavelEsq ASSIGN expr
    ;

// Lado esquerdo de atribuição: variável simples ou elemento de array
variavelEsq
    : IDENT (LBRACKET expr RBRACKET)?
    ;

// Chamada de procedimento: Proc  ou  Proc(arg1, arg2)
chamadaProc
    : IDENT (LPAREN listaExpr RPAREN)?
    ;

// Condicional: if condição then cmd [else cmd]
condicional
    : IF expr THEN comando (ELSE comando)?
    ;

// Laço while: while condição do comando
repeticaoWhile
    : WHILE expr DO comando
    ;

// Laço for: for i := ini to fim do comando  (incremento sempre +1)
repeticaoFor
    : FOR IDENT ASSIGN expr TO expr DO comando
    ;

// Saída: writeln adiciona '\n' ao final; write não adiciona
writeln
    : (WRITELN | WRITE) LPAREN listaExpr RPAREN
    ;

// Entrada: lê valores do teclado para as variáveis informadas
readln
    : (READLN | READ) LPAREN listaIdentsRead RPAREN
    ;

listaIdentsRead
    : variavelEsq (COMMA variavelEsq)*
    ;

listaExpr
    : expr (COMMA expr)*
    ;

// ─── Expressões ───────────────────────────────────────────────────────────────
// Hierarquia de precedência (menor para maior):
//   expr → exprSimples → termo → fator

// Expressão com operador relacional opcional
// Ex: a + b > c  ou  x = 0
expr
    : exprSimples (opRelacional exprSimples)?
    ;

opRelacional
    : EQUALS   // =  (igual)
    | NEQ      // <> (diferente)
    | LT       // <
    | LE       // <=
    | GT       // >
    | GE       // >=
    ;

// Adição, subtração e "or" lógico
// Sinal unário opcional no início: -x, +y
exprSimples
    : (PLUS | MINUS)? termo ((PLUS | MINUS | OR_KW) termo)*
    ;

// Multiplicação, divisão inteira (div), resto (mod) e "and" lógico
termo
    : fator ((STAR | SLASH | DIV_KW | MOD_KW | AND_KW) fator)*
    ;

// Unidade atômica de expressão
fator
    : varOuChamada          // variável ou chamada de função
    | NUM_INT               // literal inteiro: 42
    | NUM_REAL              // literal real: 3.14
    | STRING_LITERAL        // literal string: 'texto'
    | TRUE_KW               // literal booleano verdadeiro
    | FALSE_KW              // literal booleano falso
    | NOT_KW fator          // negação lógica: not x
    | LPAREN expr RPAREN    // expressão entre parênteses
    ;

// Uso de variável (simples ou array) ou chamada de função com argumentos
varOuChamada
    : IDENT (LBRACKET expr RBRACKET)?   // variável: x  ou  v[i]
    | IDENT LPAREN listaExpr RPAREN     // chamada de função: f(a, b)
    ;

// Literal usado em declarações de constantes
literal
    : NUM_INT
    | NUM_REAL
    | STRING_LITERAL
    | TRUE_KW
    | FALSE_KW
    ;

// ─── Palavras-chave ───────────────────────────────────────────────────────────
// Todas são case-insensitive graças à opção definida no início

PROGRAM     : 'program' ;
BEGIN       : 'begin' ;
END         : 'end' ;
VAR         : 'var' ;
CONST       : 'const' ;
PROCEDURE   : 'procedure' ;
FUNCTION    : 'function' ;
IF          : 'if' ;
THEN        : 'then' ;
ELSE        : 'else' ;
WHILE       : 'while' ;
DO          : 'do' ;
FOR         : 'for' ;
TO          : 'to' ;
OF          : 'of' ;
ARRAY       : 'array' ;
NOT_KW      : 'not' ;
AND_KW      : 'and' ;
OR_KW       : 'or' ;
DIV_KW      : 'div' ;   // divisão inteira
MOD_KW      : 'mod' ;   // resto da divisão
TRUE_KW     : 'true' ;
FALSE_KW    : 'false' ;
INTEGER_KW  : 'integer' ;
REAL_KW     : 'real' ;
BOOLEAN_KW  : 'boolean' ;
CHAR_KW     : 'char' ;
STRING_KW   : 'string' ;
WRITELN     : 'writeln' ;
WRITE       : 'write' ;
READLN      : 'readln' ;
READ        : 'read' ;

// ─── Símbolos ────────────────────────────────────────────────────────────────

ASSIGN      : ':=' ;   // atribuição (diferente de '=' que é igualdade)
EQUALS      : '=' ;
NEQ         : '<>' ;
LE          : '<=' ;
GE          : '>=' ;
LT          : '<' ;
GT          : '>' ;
PLUS        : '+' ;
MINUS       : '-' ;
STAR        : '*' ;
SLASH       : '/' ;    // divisão real
LPAREN      : '(' ;
RPAREN      : ')' ;
LBRACKET    : '[' ;
RBRACKET    : ']' ;
SEMI        : ';' ;
COLON       : ':' ;
COMMA       : ',' ;
DOT         : '.' ;    // fim do programa
DOTDOT      : '..' ;   // intervalo de array: [1..10]

// ─── Literais ────────────────────────────────────────────────────────────────

// NUM_REAL deve vir antes de NUM_INT para que "3.14" não seja tokenizado como "3" + "." + "14"
NUM_REAL    : [0-9]+ '.' [0-9]+ ;
NUM_INT     : [0-9]+ ;

// Strings delimitadas por aspas simples: 'texto'
STRING_LITERAL : '\'' (~['\n\r])* '\'' ;

// Identificadores: começam com letra ou _, seguidos de letras, dígitos ou _
IDENT       : [a-zA-Z_] [a-zA-Z0-9_]* ;

// ─── Ignorados ───────────────────────────────────────────────────────────────
// Três estilos de comentário suportados, todos descartados pelo lexer

COMMENT_BRACE   : '{' ~[}]* '}'     -> skip ;  // { comentário }
COMMENT_PAREN   : '(*' .*? '*)'     -> skip ;  // (* comentário *)
COMMENT_LINE    : '//' ~[\r\n]*     -> skip ;  // // comentário de linha
WS              : [ \t\r\n]+        -> skip ;  // espaços e quebras de linha
