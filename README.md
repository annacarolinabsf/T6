# T6 — Compilador de Pascal para C

Disciplina: Construção de Compiladores — DC/UFSCar
Professor: Daniel Lucrédio

**Membros do grupo:**
- Anna Carolina Brito Santos Farias (RA: 811448)
- Yasmin Victoria Oliveira (RA: 812308)
- Vitor Yuki Inumaru Ferreira (RA: 794041)

---

## Sobre a linguagem Pascal

**Pascal** é uma linguagem de programação imperativa e procedural criada por **Niklaus Wirth** entre 1968 e 1969 e publicada em 1970. Foi projetada para ser pequena, eficiente e incentivar boas práticas de programação por meio de programação estruturada e estruturação de dados. Recebe o nome em homenagem ao matemático, filósofo e físico francês **Blaise Pascal**, e foi desenvolvida com base na linguagem ALGOL 60.

> Fonte: [Wikipedia — Pascal (programming language)](https://en.wikipedia.org/wiki/Pascal_(programming_language))

---

## Este projeto: subconjunto de Pascal

Este compilador implementa um **subconjunto de Pascal**, adaptado para fins didáticos na disciplina de Construção de Compiladores. O compilador lê um arquivo `.pas` e gera **código C equivalente**, compilável com GCC.

### Diferenças em relação ao Pascal padrão (ISO 7185)

| Recurso | Pascal padrão | Este compilador |
|---|---|---|
| Tipos numéricos | `integer`, `real`, `longint`, `shortint`, `byte`, `word`, `single`, `double`, `extended`, `comp` | Apenas `integer` e `real` |
| Tipos de texto | `char`, `string`, `pchar` | `char` e `string` (fixo em 256 caracteres) |
| Tipo `boolean` | Sim | Sim (mapeado para `int` em C) |
| Arrays | Multidimensionais, de qualquer tipo | Apenas unidimensionais de tipos simples |
| Records (`record`) | Sim | Não suportado |
| Ponteiros | Sim (`^tipo`) | Não suportado |
| Sets (`set of`) | Sim | Não suportado |
| `repeat/until` | Sim | Não suportado |
| `case/of` | Sim | Não suportado |
| `goto` / `label` | Sim | Não suportado |
| Unidades (`unit`) e `uses` | Sim | Não suportado |
| Funções/procedimentos aninhados | Sim | Não suportado |
| `for/downto` | Sim | Não suportado (apenas `to`) |
| Case-insensitive | Sim | Sim |
| Comentários `{}`, `(**)`, `//` | Sim | Sim |

---

## Descrição do compilador

O compilador executa quatro fases em sequência: análise léxica, análise sintática, análise semântica e geração de código. Se qualquer fase anterior detectar erros, a compilação é interrompida e as mensagens de erro são escritas na saída seguidas de `Fim da compilacao`. Se o programa for válido, a saída é código C compilável com GCC.

---

## Formato da saída

| Situação | Saída gerada |
|---|---|
| Programa válido | Código C compilável (sem mensagens extras) |
| Erro léxico | `Linha N: <mensagem>` + `Fim da compilacao` |
| Erro sintático | `Linha N: <mensagem>` + `Fim da compilacao` |
| Erro semântico | Uma ou mais linhas `Linha N: <mensagem>` + `Fim da compilacao` |

---

## Subconjunto de Pascal suportado

| Construção | Suporte |
|---|---|
| `program`, `begin`, `end` | Sim |
| `var` (integer, real, boolean, char, string) | Sim |
| `array[a..b] of tipo` | Sim |
| `const` | Sim |
| `procedure` (com e sem parâmetros) | Sim |
| `function` (com e sem parâmetros) | Sim |
| Passagem de parâmetros por referência (`var`) | Sim |
| `if/then/else` | Sim |
| `while/do` | Sim |
| `for/to/do` | Sim |
| `writeln`, `write`, `readln`, `read` | Sim |
| Operadores aritméticos (`+`, `-`, `*`, `/`, `div`, `mod`) | Sim |
| Operadores lógicos (`and`, `or`, `not`) | Sim |
| Operadores relacionais (`=`, `<>`, `<`, `<=`, `>`, `>=`) | Sim |
| Blocos aninhados (`begin/end`) | Sim |
| Case-insensitive | Sim |

---

## Mapeamento Pascal → C

| Pascal | C |
|---|---|
| `integer` | `int` |
| `real` | `double` |
| `boolean` | `int` (0 = false, 1 = true) |
| `char` | `char` |
| `string` | `char[256]` |
| `array[a..b] of T` | `T nome[b-a+1]` |
| `const X = val` | `#define X val` |
| `procedure P` | `void P(params)` |
| `function F: tipo` | `tipo F(params)` |
| `writeln(x)` | `printf("...\n", x)` |
| `readln(x)` | `scanf("...", x)` |
| `if/then/else` | `if/else` |
| `while/do` | `while` |
| `for i := a to b do` | `for (i = a; i <= b; i++)` |
| `and` / `or` / `not` | `&&` / `\|\|` / `!` |
| `=` / `<>` | `==` / `!=` |
| `:=` | `=` |

---

## Verificações semânticas

| Erro | Mensagem |
|---|---|
| Identificador usado sem declaração | `Linha N: identificador 'X' não declarado.` |
| Identificador declarado mais de uma vez | `Linha N: identificador 'X' já declarado.` |
| Chamada com número errado de argumentos | `Linha N: 'X' esperava N argumento(s), mas recebeu M.` |
| Parâmetro duplicado | `Linha N: parâmetro 'X' já declarado.` |

---

## Pré-requisitos

| Ferramenta | Versão mínima | Como instalar |
|---|---|---|
| Java (JDK) | 11 | [adoptium.net](https://adoptium.net) ou `brew install --cask temurin` (macOS) |
| Apache Maven | 3.6 | [maven.apache.org](https://maven.apache.org/download.cgi) ou `brew install maven` (macOS) |
| GCC | qualquer | `brew install gcc` (macOS) / `apt install gcc` (Linux) |

Verifique se estão instalados:

```bash
java -version
mvn -version
gcc --version
```

---

## Como compilar

```bash
cd t6-compiladores
mvn package
```

O comando acima:
1. Executa o **ANTLR4** para gerar o lexer, o parser e o visitor a partir de `Pascal.g4`
2. Compila o código Java gerado junto com o código do projeto
3. Empacota tudo (incluindo o runtime do ANTLR4) em um único JAR executável

O JAR será gerado em:

```
t6-compiladores/target/compilador-pascal.jar
```

---

## Como executar

```bash
java -jar target/compilador-pascal.jar <arquivo_entrada> <arquivo_saida>
```

- `<arquivo_entrada>` — caminho para o arquivo Pascal de entrada (`.pas`)
- `<arquivo_saida>` — caminho para o arquivo onde a saída será gravada

> A saída é **sempre** gravada no arquivo. Nada é impresso no terminal.

### Exemplos

**Programa válido** — fatorial com função:

```pascal
program Fatorial;
var
  n, resultado: integer;

function fatorial(n: integer): integer;
var
  i, acc: integer;
begin
  acc := 1;
  for i := 1 to n do
    acc := acc * i;
  fatorial := acc;
end;

begin
  n := 5;
  resultado := fatorial(n);
  writeln(resultado);
end.
```

```c
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

int n, resultado;

int fatorial(int n);

int fatorial(int n) {
    int _ret_fatorial;
    int i, acc;
    acc = 1;
    for (i = 1; i <= n; i++) {
        acc = acc * i;
    }
    _ret_fatorial = acc;
    return _ret_fatorial;
}

int main() {
    n = 5;
    resultado = fatorial(n);
    printf("%d\n", resultado);
    return 0;
}
```

**Erro semântico** — variável não declarada:

```pascal
program Erro;
var
  x: integer;
begin
  y := 10;
end.
```

```
Linha 5: identificador 'y' não declarado.
Fim da compilacao
```

---

## Estrutura do projeto

```
t6-compiladores/
├── pom.xml                                        # Configuração Maven (ANTLR 4.13.1, Java 11, fat JAR)
├── README.md
├── src/
│   └── main/
│       ├── antlr4/
│       │   └── br/ufscar/dc/compiladores/pascal/
│       │       └── Pascal.g4                      # Gramática ANTLR4 do subconjunto Pascal
│       └── java/
│           └── br/ufscar/dc/compiladores/pascal/
│               ├── Principal.java                 # Ponto de entrada; pipeline das 4 fases
│               ├── PascalLexicalErrorListener.java  # Listener de erros léxicos
│               ├── PascalSyntaxErrorListener.java   # Listener de erros sintáticos
│               ├── PascalSemanticoVisitor.java       # Visitor de análise semântica
│               ├── PascalGeradorVisitor.java         # Visitor de geração de código C
│               ├── TabelaDeSimbolos.java             # Tabela de símbolos com escopos aninhados
│               └── EntradaTabelaDeSimbolos.java      # Entrada da tabela (nome, tipo, categoria, parâmetros)
└── casos-teste/
    ├── entrada/                                   # Arquivos .pas de entrada
    └── saida/                                     # Saídas esperadas (.c ou .txt)
```

> `PascalLexer.java`, `PascalParser.java` e `PascalBaseVisitor.java` são **gerados automaticamente** pelo ANTLR4 durante o build e não estão no repositório.

---

## Tecnologias utilizadas

- **Java 11+**
- **ANTLR 4.13.1** — gerador de lexer/parser/visitor a partir da gramática `Pascal.g4`
- **Maven 3.6+** — gerenciamento de dependências e build
- **GCC** — para compilar o código C gerado

---

## Vídeo demonstrativo

https://drive.google.com/file/d/1HvbPRyd9lwsmOUoMi0yFNNh-XjmngQpU/view?usp=sharing
