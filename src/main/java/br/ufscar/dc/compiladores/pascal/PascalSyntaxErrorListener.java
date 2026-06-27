package br.ufscar.dc.compiladores.pascal;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;

/**
 * Listener de erros sintáticos do compilador Pascal.
 *
 * Substitui o listener padrão do ANTLR4 (que imprime no stderr) por um
 * listener que acumula as mensagens de erro formatadas com número de linha,
 * permitindo que o compilador as escreva no arquivo de saída.
 *
 * Formato das mensagens: "Linha N: <descrição do erro>"
 *
 * Erros sintáticos ocorrem quando a sequência de tokens não corresponde
 * à gramática — por exemplo, um "begin" sem "end", ou um ";" faltando.
 */
public class PascalSyntaxErrorListener extends BaseErrorListener {

    /** Indica se ao menos um erro sintático foi encontrado. */
    private boolean hasError = false;

    /** Acumula todas as mensagens de erro formatadas. */
    private final StringBuilder erros = new StringBuilder();

    /**
     * Chamado pelo ANTLR4 quando um erro sintático é detectado.
     *
     * @param recognizer          o reconhecedor que gerou o erro
     * @param offendingSymbol     o token que causou o erro
     * @param line                número da linha no arquivo de entrada
     * @param charPositionInLine  posição na linha
     * @param msg                 descrição do erro gerada pelo ANTLR4
     * @param e                   exceção associada (pode ser null)
     */
    @Override
    public void syntaxError(Recognizer<?, ?> recognizer,
                            Object offendingSymbol,
                            int line,
                            int charPositionInLine,
                            String msg,
                            RecognitionException e) {
        hasError = true;
        erros.append("Linha ").append(line).append(": ").append(msg).append("\n");
    }

    /** @return true se ao menos um erro sintático foi detectado */
    public boolean hasError() {
        return hasError;
    }

    /** @return todas as mensagens de erro acumuladas */
    public String getErros() {
        return erros.toString();
    }
}
