package br.ufscar.dc.compiladores.pascal;

import br.ufscar.dc.compiladores.pascal.PascalParser.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Visitor de geração de código C a partir da AST do subconjunto de Pascal.
 *
 * Percorre a AST produzida pelo parser e emite código C equivalente,
 * seguindo o mapeamento de tipos e construções descrito abaixo.
 *
 * Mapeamento de tipos Pascal → C:
 *   integer          → int
 *   real             → double
 *   boolean          → int  (false = 0, true = 1)
 *   char             → char
 *   string           → char[256]
 *   array[a..b] of T → T nome[b-a+1]  (acesso ajustado: v[i] → v[i-a])
 *
 * Estratégia para funções:
 *   O retorno em Pascal é feito por atribuição ao nome da função (ex: fatorial := x).
 *   Em C, isso é traduzido para uma variável local "_ret_nome" que é retornada no final.
 *
 * Estratégia para printf/scanf:
 *   O tipo de cada expressão é inferido via pilha de tipos, e o formato correto
 *   (%d, %lf, %c, %s) é selecionado automaticamente.
 */
public class PascalGeradorVisitor extends PascalBaseVisitor<String> {

    /** Código C sendo construído incrementalmente. */
    private int indentacao = 0;
    private final StringBuilder saida = new StringBuilder();

    /**
     * Nome da função sendo gerada no momento.
     * Usado para detectar a atribuição de retorno (ex: fatorial := x)
     * e traduzi-la para "_ret_fatorial = x".
     */
    private String funcaoAtual = null;

    /**
     * Pilha de escopos de tipos: cada escopo mapeia nome de variável → tipo Pascal.
     * Usada para inferir o formato correto em printf/scanf sem repetir
     * a lógica da tabela de símbolos semântica.
     */
    private final List<Map<String, String>> pilhaTipos = new ArrayList<>();

    /**
     * Mapa de limite inferior de arrays: nome → índice inicial.
     * Ex: "array[1..5] of integer" → arrayLo["v"] = 1
     * Usado para ajustar acessos: v[i] em Pascal → v[i-1] em C.
     */
    private final Map<String, Integer> arrayLo = new LinkedHashMap<>();

    public PascalGeradorVisitor() {
        pilhaTipos.add(new LinkedHashMap<>()); // escopo global
    }

    /** @return o código C gerado após a visita completa da AST */
    public String getCodigo() {
        return saida.toString();
    }

    // ── Gerenciamento de escopos de tipo ─────────────────────────────────────

    /** Empilha um novo escopo de tipos (ao entrar em procedimento/função). */
    private void pushScope() {
        pilhaTipos.add(new LinkedHashMap<>());
    }

    /** Remove o escopo mais interno (ao sair de procedimento/função). */
    private void popScope() {
        if (pilhaTipos.size() > 1) pilhaTipos.remove(pilhaTipos.size() - 1);
    }

    /** Registra o tipo de uma variável no escopo atual. */
    private void registrarTipo(String nome, String tipo) {
        pilhaTipos.get(pilhaTipos.size() - 1).put(nome.toLowerCase(), tipo.toLowerCase());
    }

    /**
     * Busca o tipo de uma variável do escopo mais interno ao mais externo.
     * Retorna "integer" como padrão se não encontrado.
     */
    private String buscarTipo(String nome) {
        String key = nome.toLowerCase();
        for (int i = pilhaTipos.size() - 1; i >= 0; i--) {
            String t = pilhaTipos.get(i).get(key);
            if (t != null) return t;
        }
        return "integer";
    }

    // ── Mapeamento Pascal tipo → formato printf/scanf ─────────────────────────

    /**
     * Retorna o especificador de formato C para um tipo Pascal.
     * Usado em printf e scanf para selecionar o formato correto.
     */
    private String formatoParaTipo(String tipo) {
        switch (tipo.toLowerCase()) {
            case "real":    return "%lf";
            case "char":    return "%c";
            case "string":  return "%s";
            default:        return "%d"; // integer, boolean
        }
    }

    // ── Inferência de tipo de expressão ──────────────────────────────────────
    // Percorre a expressão para determinar seu tipo Pascal resultante.
    // Regra de promoção: se qualquer operando for real, o resultado é real.

    /** Infere o tipo de uma expressão completa (com ou sem operador relacional). */
    private String inferirTipoExpr(ExprContext ctx) {
        if (ctx.opRelacional() != null) return "boolean"; // comparação → boolean
        return inferirTipoExprSimples(ctx.exprSimples(0));
    }

    /** Infere o tipo de uma expressão simples (adição/subtração/or). */
    private String inferirTipoExprSimples(ExprSimplesContext ctx) {
        for (TermoContext t : ctx.termo()) {
            if (inferirTipoTermo(t).equals("real")) return "real";
        }
        return inferirTipoTermo(ctx.termo(0));
    }

    /** Infere o tipo de um termo (multiplicação/divisão/and). */
    private String inferirTipoTermo(TermoContext ctx) {
        for (FatorContext f : ctx.fator()) {
            if (inferirTipoFator(f).equals("real")) return "real";
        }
        return inferirTipoFator(ctx.fator(0));
    }

    /** Infere o tipo de um fator (unidade atômica da expressão). */
    private String inferirTipoFator(FatorContext ctx) {
        if (ctx.NUM_INT()        != null) return "integer";
        if (ctx.NUM_REAL()       != null) return "real";
        if (ctx.STRING_LITERAL() != null) return "string";
        if (ctx.TRUE_KW()  != null || ctx.FALSE_KW() != null) return "boolean";
        if (ctx.NOT_KW()         != null) return "boolean";
        if (ctx.varOuChamada()   != null) return buscarTipo(ctx.varOuChamada().IDENT().getText());
        if (ctx.expr()           != null) return inferirTipoExpr(ctx.expr());
        return "integer";
    }

    // ── Programa ─────────────────────────────────────────────────────────────

    /**
     * Gera o programa C completo:
     *   1. includes padrão
     *   2. constantes (#define) e variáveis globais
     *   3. protótipos dos subprogramas (forward declarations para C)
     *   4. corpos dos subprogramas
     *   5. função main() com o bloco principal do programa Pascal
     */
    @Override
    public String visitPrograma(ProgramaContext ctx) {
        saida.append("#include <stdio.h>\n");
        saida.append("#include <stdlib.h>\n");
        saida.append("#include <string.h>\n\n");

        if (ctx.secaoConst() != null) visit(ctx.secaoConst());
        if (ctx.secaoVar()   != null) visit(ctx.secaoVar());

        // protótipos necessários em C porque funções podem ser chamadas antes de definidas
        for (SubprogramaContext sub : ctx.subprograma()) {
            saida.append(gerarPrototipo(sub)).append(";\n");
        }
        if (!ctx.subprograma().isEmpty()) saida.append("\n");

        for (SubprogramaContext sub : ctx.subprograma()) {
            visit(sub);
            saida.append("\n");
        }

        saida.append("int main() {\n");
        indentacao++;
        visitChildren(ctx.blocoComandos());
        saida.append(indent()).append("return 0;\n");
        indentacao--;
        saida.append("}\n");
        return null;
    }

    // ── Constantes ───────────────────────────────────────────────────────────

    /** Gera todas as declarações de constantes como #define. */
    @Override
    public String visitSecaoConst(SecaoConstContext ctx) {
        for (DeclaracaoConstContext d : ctx.declaracaoConst()) visit(d);
        saida.append("\n");
        return null;
    }

    /**
     * Gera uma constante como #define em C.
     * O nome é convertido para maiúsculas (convenção C).
     * Ex: MAX = 100 → #define MAX 100
     */
    @Override
    public String visitDeclaracaoConst(DeclaracaoConstContext ctx) {
        String nome = ctx.IDENT().getText();
        String val  = visit(ctx.literal());
        saida.append("#define ").append(nome.toUpperCase()).append(" ").append(val).append("\n");
        return null;
    }

    // ── Variáveis ────────────────────────────────────────────────────────────

    /** Gera todas as declarações de variáveis e registra seus tipos. */
    @Override
    public String visitSecaoVar(SecaoVarContext ctx) {
        for (DeclaracaoVarContext d : ctx.declaracaoVar()) visit(d);
        saida.append("\n");
        return null;
    }

    /**
     * Gera a declaração de variáveis em C e registra os tipos na pilha.
     * Para arrays, calcula o tamanho (hi - lo + 1) e armazena o índice
     * inicial para ajuste de acesso posterior.
     * Ex: v: array[1..5] of integer → int v[5];  (acesso: v[i-1])
     */
    @Override
    public String visitDeclaracaoVar(DeclaracaoVarContext ctx) {
        TipoContext tipo = ctx.tipo();
        List<String> nomes = new ArrayList<>();
        for (var id : ctx.listaIdents().IDENT()) nomes.add(id.getText());

        if (tipo.ARRAY() == null) {
            // tipo simples: int x, y;  ou  char nome[256];
            String tipoPascal = tipo.tipoSimples().getText().toLowerCase();
            String cTipo = mapTipo(tipoPascal);
            for (String n : nomes) registrarTipo(n, tipoPascal);

            if (cTipo.equals("char[256]")) {
                // string: cada variável precisa ser declarada individualmente
                for (String n : nomes) {
                    saida.append(indent()).append("char ").append(n).append("[256];\n");
                }
            } else {
                saida.append(indent()).append(cTipo).append(" ")
                        .append(String.join(", ", nomes)).append(";\n");
            }
        } else {
            // array: int v[5];  (tamanho = hi - lo + 1)
            int lo = Integer.parseInt(tipo.NUM_INT(0).getText());
            int hi = Integer.parseInt(tipo.NUM_INT(1).getText());
            int sz = hi - lo + 1;
            String tipoPascal = tipo.tipoSimples().getText().toLowerCase();
            String cTipo = mapTipo(tipoPascal);
            for (String n : nomes) {
                registrarTipo(n, tipoPascal);
                arrayLo.put(n.toLowerCase(), lo); // guarda o offset para ajuste de acesso
                saida.append(indent()).append(cTipo).append(" ")
                        .append(n).append("[").append(sz).append("];\n");
            }
        }
        return null;
    }

    // ── Subprogramas ─────────────────────────────────────────────────────────

    /** Delega para procedimento ou função conforme o tipo do subprograma. */
    @Override
    public String visitSubprograma(SubprogramaContext ctx) {
        if (ctx.procedimento() != null) return visit(ctx.procedimento());
        return visit(ctx.funcao());
    }

    /**
     * Gera um procedimento Pascal como função void em C.
     * Cria novo escopo de tipos para parâmetros e variáveis locais.
     * Parâmetros por referência (var) são traduzidos para ponteiros em C.
     */
    @Override
    public String visitProcedimento(ProcedimentoContext ctx) {
        String nome = ctx.IDENT().getText();
        saida.append("void ").append(nome).append("(");
        saida.append(gerarListaParamC(ctx.listaParametros()));
        saida.append(") {\n");
        indentacao++;
        pushScope();
        if (ctx.listaParametros() != null) registrarParametros(ctx.listaParametros());
        if (ctx.secaoVar() != null) {
            for (DeclaracaoVarContext d : ctx.secaoVar().declaracaoVar()) visit(d);
        }
        visitChildren(ctx.blocoComandos());
        popScope();
        indentacao--;
        saida.append("}\n");
        return null;
    }

    /**
     * Gera uma função Pascal como função C com retorno.
     * Em Pascal, o retorno é feito por "NomeFuncao := valor".
     * Em C, isso é traduzido para "_ret_NomeFuncao = valor", e no final
     * da função é gerado "return _ret_NomeFuncao;".
     */
    @Override
    public String visitFuncao(FuncaoContext ctx) {
        String nome      = ctx.IDENT().getText();
        String cTipo     = mapTipo(ctx.tipoSimples().getText());
        String tipoPascal = ctx.tipoSimples().getText().toLowerCase();
        saida.append(cTipo).append(" ").append(nome).append("(");
        saida.append(gerarListaParamC(ctx.listaParametros()));
        saida.append(") {\n");
        indentacao++;
        pushScope();
        // variável local que acumula o valor de retorno
        saida.append(indent()).append(cTipo).append(" _ret_").append(nome).append(";\n");
        registrarTipo("_ret_" + nome, tipoPascal);
        if (ctx.listaParametros() != null) registrarParametros(ctx.listaParametros());
        if (ctx.secaoVar() != null) {
            for (DeclaracaoVarContext d : ctx.secaoVar().declaracaoVar()) visit(d);
        }
        String anterior = funcaoAtual;
        funcaoAtual = nome; // sinaliza que estamos dentro desta função
        visitChildren(ctx.blocoComandos());
        saida.append(indent()).append("return _ret_").append(nome).append(";\n");
        funcaoAtual = anterior;
        popScope();
        indentacao--;
        saida.append("}\n");
        return null;
    }

    // ── Bloco de comandos ─────────────────────────────────────────────────────

    /** Visita cada comando do bloco (begin...end). */
    @Override
    public String visitBlocoComandos(BlocoComandosContext ctx) {
        for (ComandoContext cmd : ctx.comando()) visit(cmd);
        return null;
    }

    // ── Comandos ─────────────────────────────────────────────────────────────

    /**
     * Gera uma atribuição em C.
     * Caso especial: se o lado esquerdo é o nome da função atual,
     * gera "_ret_nome = valor" (atribuição de retorno da função).
     */
    @Override
    public String visitAtribuicao(AtribuicaoContext ctx) {
        String lhs = gerarVariavelEsq(ctx.variavelEsq());
        String rhs = visit(ctx.expr());

        if (funcaoAtual != null
                && ctx.variavelEsq().IDENT().getText().equalsIgnoreCase(funcaoAtual)) {
            saida.append(indent()).append("_ret_").append(funcaoAtual)
                    .append(" = ").append(rhs).append(";\n");
        } else {
            saida.append(indent()).append(lhs).append(" = ").append(rhs).append(";\n");
        }
        return null;
    }

    /** Gera uma chamada de procedimento em C como statement (com ";"). */
    @Override
    public String visitChamadaProc(ChamadaProcContext ctx) {
        String nome = ctx.IDENT().getText();
        saida.append(indent()).append(nome).append("(");
        if (ctx.listaExpr() != null) {
            List<String> args = new ArrayList<>();
            for (ExprContext e : ctx.listaExpr().expr()) args.add(visit(e));
            saida.append(String.join(", ", args));
        }
        saida.append(");\n");
        return null;
    }

    /** Gera um if/else em C. O else é opcional. */
    @Override
    public String visitCondicional(CondicionalContext ctx) {
        saida.append(indent()).append("if (").append(visit(ctx.expr())).append(") {\n");
        indentacao++;
        visit(ctx.comando(0));
        indentacao--;
        saida.append(indent()).append("}");
        if (ctx.ELSE() != null) {
            saida.append(" else {\n");
            indentacao++;
            visit(ctx.comando(1));
            indentacao--;
            saida.append(indent()).append("}");
        }
        saida.append("\n");
        return null;
    }

    /** Gera um while em C. */
    @Override
    public String visitRepeticaoWhile(RepeticaoWhileContext ctx) {
        saida.append(indent()).append("while (").append(visit(ctx.expr())).append(") {\n");
        indentacao++;
        visit(ctx.comando());
        indentacao--;
        saida.append(indent()).append("}\n");
        return null;
    }

    /**
     * Gera um for em C com incremento fixo de 1.
     * Pascal: for i := a to b do cmd
     * C:      for (i = a; i <= b; i++) { cmd }
     */
    @Override
    public String visitRepeticaoFor(RepeticaoForContext ctx) {
        String var = ctx.IDENT().getText();
        String ini = visit(ctx.expr(0));
        String fim = visit(ctx.expr(1));
        saida.append(indent())
                .append("for (").append(var).append(" = ").append(ini)
                .append("; ").append(var).append(" <= ").append(fim)
                .append("; ").append(var).append("++) {\n");
        indentacao++;
        visit(ctx.comando());
        indentacao--;
        saida.append(indent()).append("}\n");
        return null;
    }

    /**
     * Gera um printf em C a partir de writeln/write.
     * O formato de cada argumento é inferido automaticamente pelo tipo da expressão.
     * writeln adiciona "\n" ao final; write não adiciona.
     */
    @Override
    public String visitWriteln(WritelnContext ctx) {
        StringBuilder fmt = new StringBuilder();
        for (ExprContext e : ctx.listaExpr().expr()) {
            fmt.append(formatoParaTipo(inferirTipoExpr(e)));
        }
        if (ctx.WRITELN() != null) fmt.append("\\n");

        saida.append(indent()).append("printf(\"").append(fmt).append("\"");
        for (ExprContext e : ctx.listaExpr().expr()) {
            saida.append(", ").append(visit(e));
        }
        saida.append(");\n");
        return null;
    }

    /**
     * Gera um scanf em C a partir de readln/read.
     * O formato e o endereço (&) são inferidos pelo tipo da variável.
     * Strings (char[]) não precisam de & pois já são ponteiros.
     */
    @Override
    public String visitReadln(ReadlnContext ctx) {
        for (VariavelEsqContext v : ctx.listaIdentsRead().variavelEsq()) {
            String nome = v.IDENT().getText();
            String tipo = buscarTipo(nome);
            String fmt  = formatoParaTipo(tipo);
            String addr = tipo.equals("string") ? nome : "&" + nome;
            saida.append(indent()).append("scanf(\"").append(fmt)
                    .append("\", ").append(addr).append(");\n");
        }
        return null;
    }

    // ── Expressões ───────────────────────────────────────────────────────────

    /**
     * Gera uma expressão relacional em C.
     * Operadores Pascal → C: = → ==, <> → !=, demais inalterados.
     * Envolve em parênteses para garantir precedência correta.
     */
    @Override
    public String visitExpr(ExprContext ctx) {
        String esq = visit(ctx.exprSimples(0));
        if (ctx.opRelacional() != null) {
            String op  = traduzirOpRel(ctx.opRelacional().getText());
            String dir = visit(ctx.exprSimples(1));
            return "(" + esq + " " + op + " " + dir + ")";
        }
        return esq;
    }

    /**
     * Gera uma expressão simples em C (adição, subtração, or).
     * Traduz "or" para "||". Preserva sinal unário (+/-) se presente.
     */
    @Override
    public String visitExprSimples(ExprSimplesContext ctx) {
        StringBuilder sb = new StringBuilder();
        int idx = 0;
        if (ctx.getChild(0).getText().equals("+") || ctx.getChild(0).getText().equals("-")) {
            sb.append(ctx.getChild(0).getText());
            idx = 1;
        }
        sb.append(visit(ctx.termo(0)));
        for (int i = 1; i < ctx.termo().size(); i++) {
            String op = ctx.getChild(idx + 2 * i - 1).getText().toLowerCase();
            String cOp = op.equals("or") ? "||" : op;
            sb.append(" ").append(cOp).append(" ").append(visit(ctx.termo(i)));
        }
        return sb.toString();
    }

    /**
     * Gera um termo em C (multiplicação, divisão, and).
     * Traduz: div → /, mod → %, and → &&.
     */
    @Override
    public String visitTermo(TermoContext ctx) {
        StringBuilder sb = new StringBuilder(visit(ctx.fator(0)));
        for (int i = 1; i < ctx.fator().size(); i++) {
            String op = ctx.getChild(2 * i - 1).getText().toLowerCase();
            String cOp;
            switch (op) {
                case "div":  cOp = "/";  break;
                case "mod":  cOp = "%";  break;
                case "and":  cOp = "&&"; break;
                default:     cOp = op;
            }
            sb.append(" ").append(cOp).append(" ").append(visit(ctx.fator(i)));
        }
        return sb.toString();
    }

    /**
     * Gera um fator em C (unidade atômica da expressão).
     * Strings Pascal ('texto') são convertidas para strings C ("texto").
     * true/false Pascal são convertidos para 1/0 em C.
     */
    @Override
    public String visitFator(FatorContext ctx) {
        if (ctx.varOuChamada()   != null) return visit(ctx.varOuChamada());
        if (ctx.NUM_INT()        != null) return ctx.NUM_INT().getText();
        if (ctx.NUM_REAL()       != null) return ctx.NUM_REAL().getText();
        if (ctx.STRING_LITERAL() != null) {
            // converte aspas simples Pascal para aspas duplas C
            String s = ctx.STRING_LITERAL().getText();
            s = s.substring(1, s.length() - 1);
            s = s.replace("\\", "\\\\").replace("\"", "\\\"");
            return "\"" + s + "\"";
        }
        if (ctx.TRUE_KW()  != null) return "1";
        if (ctx.FALSE_KW() != null) return "0";
        if (ctx.NOT_KW()   != null) return "!(" + visit(ctx.fator()) + ")";
        return "(" + visit(ctx.expr()) + ")";
    }

    /**
     * Gera acesso a variável ou chamada de função em C.
     * Para arrays, ajusta o índice subtraindo o limite inferior:
     *   v[i] (Pascal, array[1..5]) → v[(i) - 1] (C, base 0)
     */
    @Override
    public String visitVarOuChamada(VarOuChamadaContext ctx) {
        String nome = ctx.IDENT().getText();
        if (ctx.LBRACKET() != null) {
            String idx = visit(ctx.expr());
            int lo = arrayLo.getOrDefault(nome.toLowerCase(), 0);
            String idxAjustado = lo != 0 ? "(" + idx + ") - " + lo : idx;
            return nome + "[" + idxAjustado + "]";
        }
        if (ctx.LPAREN() != null) {
            // chamada de função em expressão
            List<String> args = new ArrayList<>();
            for (ExprContext e : ctx.listaExpr().expr()) args.add(visit(e));
            return nome + "(" + String.join(", ", args) + ")";
        }
        return nome;
    }

    /** Gera um literal como valor C (converte aspas simples para duplas em strings). */
    @Override
    public String visitLiteral(LiteralContext ctx) {
        if (ctx.NUM_INT()        != null) return ctx.NUM_INT().getText();
        if (ctx.NUM_REAL()       != null) return ctx.NUM_REAL().getText();
        if (ctx.TRUE_KW()        != null) return "1";
        if (ctx.FALSE_KW()       != null) return "0";
        if (ctx.STRING_LITERAL() != null) {
            String s = ctx.STRING_LITERAL().getText();
            s = s.substring(1, s.length() - 1);
            return "\"" + s + "\"";
        }
        return "";
    }

    // ── Auxiliares ───────────────────────────────────────────────────────────

    /**
     * Gera o lado esquerdo de uma atribuição em C.
     * Para arrays, ajusta o índice pelo offset do limite inferior.
     */
    private String gerarVariavelEsq(VariavelEsqContext ctx) {
        String nome = ctx.IDENT().getText();
        if (ctx.LBRACKET() != null) {
            String idx = visit(ctx.expr());
            int lo = arrayLo.getOrDefault(nome.toLowerCase(), 0);
            String idxAjustado = lo != 0 ? "(" + idx + ") - " + lo : idx;
            return nome + "[" + idxAjustado + "]";
        }
        return nome;
    }

    /** Registra os tipos dos parâmetros formais no escopo atual. */
    private void registrarParametros(ListaParametrosContext ctx) {
        for (GrupoParametroContext g : ctx.grupoParametro()) {
            String tipo = g.tipoSimples().getText().toLowerCase();
            for (var id : g.listaIdents().IDENT()) {
                registrarTipo(id.getText(), tipo);
            }
        }
    }

    /**
     * Converte um tipo Pascal para o tipo C equivalente.
     * string → char[256] (tamanho fixo conservador)
     */
    private String mapTipo(String pascal) {
        switch (pascal.toLowerCase()) {
            case "integer":  return "int";
            case "real":     return "double";
            case "boolean":  return "int";
            case "char":     return "char";
            case "string":   return "char[256]";
            default:         return pascal;
        }
    }

    /**
     * Gera a lista de parâmetros formais no formato C.
     * Parâmetros por referência (var em Pascal) → ponteiros em C.
     * Ex: (var x: integer; y: real) → (int *x, double y)
     */
    private String gerarListaParamC(ListaParametrosContext ctx) {
        if (ctx == null) return "";
        List<String> parts = new ArrayList<>();
        for (GrupoParametroContext g : ctx.grupoParametro()) {
            String cTipo = mapTipo(g.tipoSimples().getText());
            boolean porRef = g.VAR() != null;
            for (var id : g.listaIdents().IDENT()) {
                parts.add(porRef ? cTipo + " *" + id.getText() : cTipo + " " + id.getText());
            }
        }
        return String.join(", ", parts);
    }

    /** Gera o protótipo (forward declaration) de um subprograma para C. */
    private String gerarPrototipo(SubprogramaContext ctx) {
        if (ctx.procedimento() != null) {
            ProcedimentoContext p = ctx.procedimento();
            return "void " + p.IDENT().getText() + "(" + gerarListaParamC(p.listaParametros()) + ")";
        }
        FuncaoContext f = ctx.funcao();
        return mapTipo(f.tipoSimples().getText()) + " " + f.IDENT().getText()
                + "(" + gerarListaParamC(f.listaParametros()) + ")";
    }

    /**
     * Converte operadores relacionais Pascal para C.
     * = → ==, <> → !=, demais (< <= > >=) permanecem iguais.
     */
    private String traduzirOpRel(String op) {
        switch (op) {
            case "<>": return "!=";
            case "=":  return "==";
            default:   return op;
        }
    }

    /** Retorna a string de indentação atual (4 espaços por nível). */
    private String indent() {
        return "    ".repeat(indentacao);
    }
}
