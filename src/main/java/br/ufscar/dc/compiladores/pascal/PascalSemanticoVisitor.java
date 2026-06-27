package br.ufscar.dc.compiladores.pascal;

import br.ufscar.dc.compiladores.pascal.PascalParser.*;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Visitor de análise semântica do compilador Pascal.
 *
 * Percorre a AST gerada pelo parser e realiza quatro verificações semânticas
 * que vão além do que a gramática consegue detectar:
 *
 *   1. Identificador não declarado:
 *      Uso de variável, função ou procedimento sem declaração prévia.
 *      Mensagem: "Linha N: identificador 'X' não declarado."
 *
 *   2. Redeclaração de identificador:
 *      Declaração de um nome já existente no mesmo escopo.
 *      Mensagem: "Linha N: identificador 'X' já declarado."
 *
 *   3. Aridade incorreta em chamadas:
 *      Chamada de função ou procedimento com número errado de argumentos.
 *      Mensagem: "Linha N: 'X' esperava N argumento(s), mas recebeu M."
 *
 *   4. Parâmetro formal duplicado:
 *      Dois parâmetros com o mesmo nome na assinatura de um subprograma.
 *      Mensagem: "Linha N: parâmetro 'X' já declarado."
 *
 * Os erros são acumulados e não interrompem a análise — todos são reportados
 * antes de encerrar a compilação.
 */
public class PascalSemanticoVisitor extends PascalBaseVisitor<Void> {

    /** Tabela de símbolos com suporte a escopos aninhados. */
    private final TabelaDeSimbolos tabela = new TabelaDeSimbolos();

    /** Lista de erros semânticos encontrados. */
    private final List<String> erros = new ArrayList<>();

    /**
     * Nome da função atualmente sendo visitada.
     * Usado para reconhecer a atribuição de retorno (ex: fatorial := valor).
     */
    private String funcaoAtual = null;

    public List<String> getErros() { return erros; }
    public boolean hasErros()      { return !erros.isEmpty(); }

    // ── Constantes ───────────────────────────────────────────────────────────

    /**
     * Verifica redeclaração e registra a constante na tabela de símbolos.
     * O tipo é inferido a partir do literal (integer, real, string ou boolean).
     */
    @Override
    public Void visitDeclaracaoConst(DeclaracaoConstContext ctx) {
        String nome = ctx.IDENT().getText();
        if (tabela.existeNoEscopoAtual(nome)) {
            erros.add("Linha " + ctx.IDENT().getSymbol().getLine()
                    + ": identificador '" + nome + "' já declarado.");
        } else {
            String tipo = inferirTipoLiteral(ctx.literal());
            tabela.adicionar(new EntradaTabelaDeSimbolos(nome,
                    EntradaTabelaDeSimbolos.Categoria.CONSTANTE, tipo));
        }
        return null;
    }

    // ── Variáveis ────────────────────────────────────────────────────────────

    /**
     * Verifica redeclaração e registra cada variável da lista na tabela de símbolos.
     * Ex: "a, b, c: integer" registra três entradas com tipo "integer".
     */
    @Override
    public Void visitDeclaracaoVar(DeclaracaoVarContext ctx) {
        String tipo = ctx.tipo().getText().toLowerCase();
        for (TerminalNode id : ctx.listaIdents().IDENT()) {
            String nome = id.getText();
            if (tabela.existeNoEscopoAtual(nome)) {
                erros.add("Linha " + id.getSymbol().getLine()
                        + ": identificador '" + nome + "' já declarado.");
            } else {
                tabela.adicionar(new EntradaTabelaDeSimbolos(nome,
                        EntradaTabelaDeSimbolos.Categoria.VARIAVEL, tipo));
            }
        }
        return null;
    }

    // ── Procedimento ─────────────────────────────────────────────────────────

    /**
     * Registra o procedimento no escopo externo (para permitir chamadas),
     * cria um escopo interno para seus parâmetros e variáveis locais,
     * e visita o corpo do procedimento.
     */
    @Override
    public Void visitProcedimento(ProcedimentoContext ctx) {
        String nome = ctx.IDENT().getText();
        if (tabela.existeNoEscopoAtual(nome)) {
            erros.add("Linha " + ctx.IDENT().getSymbol().getLine()
                    + ": identificador '" + nome + "' já declarado.");
        }

        // coleta os tipos dos parâmetros para verificação de aridade nas chamadas
        List<String> tiposParam = coletarTiposParametros(ctx.listaParametros());
        tabela.adicionar(new EntradaTabelaDeSimbolos(nome,
                EntradaTabelaDeSimbolos.Categoria.PROCEDIMENTO, "void", tiposParam));

        // escopo interno: parâmetros e variáveis locais
        tabela.criarEscopo();
        if (ctx.listaParametros() != null) declararParametros(ctx.listaParametros());
        if (ctx.secaoVar()        != null) visit(ctx.secaoVar());
        visit(ctx.blocoComandos());
        tabela.destruirEscopo();
        return null;
    }

    // ── Função ───────────────────────────────────────────────────────────────

    /**
     * Registra a função no escopo externo, cria escopo interno com parâmetros,
     * variáveis locais e a variável de retorno (mesmo nome da função).
     * Visita o corpo da função rastreando o nome para detectar a atribuição de retorno.
     */
    @Override
    public Void visitFuncao(FuncaoContext ctx) {
        String nome    = ctx.IDENT().getText();
        String tipoRet = ctx.tipoSimples().getText().toLowerCase();

        if (tabela.existeNoEscopoAtual(nome)) {
            erros.add("Linha " + ctx.IDENT().getSymbol().getLine()
                    + ": identificador '" + nome + "' já declarado.");
        }

        List<String> tiposParam = coletarTiposParametros(ctx.listaParametros());
        tabela.adicionar(new EntradaTabelaDeSimbolos(nome,
                EntradaTabelaDeSimbolos.Categoria.FUNCAO, tipoRet, tiposParam));

        tabela.criarEscopo();
        // a variável de retorno da função tem o mesmo nome que a função
        tabela.adicionar(new EntradaTabelaDeSimbolos(nome,
                EntradaTabelaDeSimbolos.Categoria.VARIAVEL, tipoRet));

        if (ctx.listaParametros() != null) declararParametros(ctx.listaParametros());
        if (ctx.secaoVar()        != null) visit(ctx.secaoVar());

        String anterior = funcaoAtual;
        funcaoAtual = nome;
        visit(ctx.blocoComandos());
        funcaoAtual = anterior;

        tabela.destruirEscopo();
        return null;
    }

    // ── Atribuição ───────────────────────────────────────────────────────────

    /**
     * Verifica se a variável do lado esquerdo foi declarada.
     */
    @Override
    public Void visitAtribuicao(AtribuicaoContext ctx) {
        String nome = ctx.variavelEsq().IDENT().getText();
        if (tabela.buscar(nome) == null) {
            erros.add("Linha " + ctx.variavelEsq().IDENT().getSymbol().getLine()
                    + ": identificador '" + nome + "' não declarado.");
        }
        visit(ctx.expr());
        return null;
    }

    // ── Chamada de procedimento ───────────────────────────────────────────────

    /**
     * Verifica se o procedimento/função foi declarado e se o número de
     * argumentos na chamada corresponde ao número de parâmetros formais.
     */
    @Override
    public Void visitChamadaProc(ChamadaProcContext ctx) {
        String nome = ctx.IDENT().getText();
        EntradaTabelaDeSimbolos entrada = tabela.buscar(nome);
        if (entrada == null) {
            erros.add("Linha " + ctx.IDENT().getSymbol().getLine()
                    + ": identificador '" + nome + "' não declarado.");
            return null;
        }
        // verificação de aridade (número de argumentos)
        if (ctx.listaExpr() != null && entrada.parametros != null) {
            int esperado = entrada.parametros.size();
            int recebido = ctx.listaExpr().expr().size();
            if (esperado != recebido) {
                erros.add("Linha " + ctx.IDENT().getSymbol().getLine()
                        + ": '" + nome + "' esperava " + esperado
                        + " argumento(s), mas recebeu " + recebido + ".");
            }
        }
        if (ctx.listaExpr() != null) visit(ctx.listaExpr());
        return null;
    }

    // ── Uso de variável ou chamada de função em expressão ────────────────────

    /**
     * Verifica se o identificador foi declarado.
     * Para chamadas de função em expressões, também verifica a aridade.
     */
    @Override
    public Void visitVarOuChamada(VarOuChamadaContext ctx) {
        String nome = ctx.IDENT().getText();
        EntradaTabelaDeSimbolos entrada = tabela.buscar(nome);
        if (entrada == null) {
            erros.add("Linha " + ctx.IDENT().getSymbol().getLine()
                    + ": identificador '" + nome + "' não declarado.");
            return null;
        }
        // verificação de aridade para chamadas de função em expressões
        if (ctx.listaExpr() != null && entrada.parametros != null) {
            int esperado = entrada.parametros.size();
            int recebido = ctx.listaExpr().expr().size();
            if (esperado != recebido) {
                erros.add("Linha " + ctx.IDENT().getSymbol().getLine()
                        + ": '" + nome + "' esperava " + esperado
                        + " argumento(s), mas recebeu " + recebido + ".");
            }
        }
        if (ctx.listaExpr() != null) visit(ctx.listaExpr());
        return null;
    }

    // ── Auxiliares ───────────────────────────────────────────────────────────

    /**
     * Declara os parâmetros formais de um subprograma no escopo atual.
     * Verifica redeclaração entre parâmetros do mesmo subprograma.
     */
    private void declararParametros(ListaParametrosContext ctx) {
        for (GrupoParametroContext g : ctx.grupoParametro()) {
            String tipo = g.tipoSimples().getText().toLowerCase();
            for (TerminalNode id : g.listaIdents().IDENT()) {
                String nome = id.getText();
                if (tabela.existeNoEscopoAtual(nome)) {
                    erros.add("Linha " + id.getSymbol().getLine()
                            + ": parâmetro '" + nome + "' já declarado.");
                } else {
                    tabela.adicionar(new EntradaTabelaDeSimbolos(nome,
                            EntradaTabelaDeSimbolos.Categoria.PARAMETRO, tipo));
                }
            }
        }
    }

    /**
     * Coleta os tipos dos parâmetros formais de uma lista de parâmetros,
     * na ordem de declaração. Retorna lista vazia se não há parâmetros.
     */
    private List<String> coletarTiposParametros(ListaParametrosContext ctx) {
        List<String> tipos = new ArrayList<>();
        if (ctx == null) return tipos;
        for (GrupoParametroContext g : ctx.grupoParametro()) {
            String tp = g.tipoSimples().getText().toLowerCase();
            for (TerminalNode ignored : g.listaIdents().IDENT()) {
                tipos.add(tp);
            }
        }
        return tipos;
    }

    /**
     * Infere o tipo Pascal de um literal.
     * Usado para registrar o tipo de constantes.
     */
    private String inferirTipoLiteral(LiteralContext ctx) {
        if (ctx.NUM_INT()        != null) return "integer";
        if (ctx.NUM_REAL()       != null) return "real";
        if (ctx.STRING_LITERAL() != null) return "string";
        if (ctx.TRUE_KW()  != null || ctx.FALSE_KW() != null) return "boolean";
        return "unknown";
    }
}
