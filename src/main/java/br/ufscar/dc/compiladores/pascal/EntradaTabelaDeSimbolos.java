package br.ufscar.dc.compiladores.pascal;

import java.util.List;

/**
 * Representa uma entrada na tabela de símbolos do compilador Pascal.
 *
 * Cada identificador declarado no programa (variável, constante, parâmetro,
 * procedimento ou função) é armazenado como uma EntradaTabelaDeSimbolos,
 * contendo seu nome, categoria, tipo e, para subprogramas, a lista de tipos
 * dos parâmetros formais.
 */
public class EntradaTabelaDeSimbolos {

    /**
     * Categoria do identificador, usada nas verificações semânticas.
     */
    public enum Categoria {
        VARIAVEL,      // variável local ou global
        CONSTANTE,     // constante declarada na seção const
        PARAMETRO,     // parâmetro formal de procedimento ou função
        PROCEDIMENTO,  // subprograma que não retorna valor
        FUNCAO         // subprograma que retorna um valor
    }

    /** Nome do identificador como aparece no código-fonte. */
    public final String nome;

    /** Categoria semântica do identificador. */
    public final Categoria categoria;

    /**
     * Tipo do identificador em Pascal (ex: "integer", "real", "boolean").
     * Para procedimentos, o tipo é "void".
     * Para funções, é o tipo do valor de retorno.
     */
    public final String tipo;

    /**
     * Lista dos tipos dos parâmetros formais, na ordem de declaração.
     * Usado para verificar a aridade e tipos em chamadas de função/procedimento.
     * Null para variáveis, constantes e parâmetros.
     */
    public final List<String> parametros;

    public EntradaTabelaDeSimbolos(String nome, Categoria categoria, String tipo, List<String> parametros) {
        this.nome       = nome;
        this.categoria  = categoria;
        this.tipo       = tipo;
        this.parametros = parametros;
    }

    /** Construtor sem parâmetros (para variáveis, constantes e parâmetros). */
    public EntradaTabelaDeSimbolos(String nome, Categoria categoria, String tipo) {
        this(nome, categoria, tipo, null);
    }
}
