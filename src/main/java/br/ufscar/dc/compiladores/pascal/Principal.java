package br.ufscar.dc.compiladores.pascal;

import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.ParseTree;

import java.io.*;
import java.nio.file.*;

/**
 * Ponto de entrada do compilador Pascal → C.
 *
 * Executa as quatro fases de compilação em sequência:
 *   1. Análise léxica   — tokeniza o arquivo de entrada
 *   2. Análise sintática — constrói a AST a partir dos tokens
 *   3. Análise semântica — verifica consistência do programa
 *   4. Geração de código — produz código C equivalente
 *
 * Comportamento da saída:
 *   - Erro léxico ou sintático: mensagem(ns) de erro + "Fim da compilacao"
 *   - Erro semântico:           mensagem(ns) de erro + "Fim da compilacao"
 *   - Programa válido:          código C compilável (sem mensagens extras)
 *
 * Uso:
 *   java -jar compilador-pascal.jar <arquivo_entrada.pas> <arquivo_saida>
 */
public class Principal {

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Uso: compilador-pascal <arquivo_entrada> <arquivo_saida>");
            System.exit(1);
        }

        String entradaPath = args[0];
        String saidaPath   = args[1];

        // ── Fase 1: análise léxica ────────────────────────────────────────────
        // Lê o arquivo de entrada e tokeniza usando o lexer gerado pelo ANTLR4.
        // Erros léxicos (símbolos não reconhecidos) são capturados pelo listener.
        CharStream input = CharStreams.fromFileName(entradaPath);

        PascalLexicalErrorListener lexErrListener = new PascalLexicalErrorListener();
        PascalLexer lexer = new PascalLexer(input);
        lexer.removeErrorListeners();           // remove o listener padrão (imprime no stderr)
        lexer.addErrorListener(lexErrListener); // usa nosso listener customizado

        CommonTokenStream tokens = new CommonTokenStream(lexer);
        tokens.fill(); // força a tokenização completa antes de prosseguir

        if (lexErrListener.hasError()) {
            try (PrintWriter pw = new PrintWriter(new FileWriter(saidaPath))) {
                pw.print(lexErrListener.getErros());
                pw.print("Fim da compilacao\n");
            }
            return; // interrompe após erro léxico
        }

        // ── Fase 2: análise sintática ─────────────────────────────────────────
        // Constrói a AST (árvore sintática abstrata) a partir dos tokens.
        // Erros sintáticos (estrutura inválida) são capturados pelo listener.
        PascalSyntaxErrorListener synErrListener = new PascalSyntaxErrorListener();
        PascalParser parser = new PascalParser(tokens);
        parser.removeErrorListeners();
        parser.addErrorListener(synErrListener);

        ParseTree tree = parser.programa(); // regra inicial da gramática

        if (synErrListener.hasError()) {
            try (PrintWriter pw = new PrintWriter(new FileWriter(saidaPath))) {
                pw.print(synErrListener.getErros());
                pw.print("Fim da compilacao\n");
            }
            return; // interrompe após erro sintático
        }

        // ── Fase 3: análise semântica ─────────────────────────────────────────
        // Percorre a AST verificando:
        //   - Uso de identificadores não declarados
        //   - Redeclaração de identificadores no mesmo escopo
        //   - Número incorreto de argumentos em chamadas
        //   - Parâmetros duplicados em subprogramas
        PascalSemanticoVisitor semantico = new PascalSemanticoVisitor();
        semantico.visit(tree);

        if (semantico.hasErros()) {
            try (PrintWriter pw = new PrintWriter(new FileWriter(saidaPath))) {
                for (String erro : semantico.getErros()) {
                    pw.println(erro);
                }
                pw.print("Fim da compilacao\n");
            }
            return; // interrompe após erro semântico
        }

        // ── Fase 4: geração de código ─────────────────────────────────────────
        // Percorre a AST e gera código C equivalente ao programa Pascal.
        // Só é executada se as três fases anteriores não encontraram erros.
        // Não escreve "Fim da compilacao" em caso de sucesso.
        PascalGeradorVisitor gerador = new PascalGeradorVisitor();
        gerador.visit(tree);

        try (PrintWriter pw = new PrintWriter(new FileWriter(saidaPath))) {
            pw.print(gerador.getCodigo());
        }
    }
}
