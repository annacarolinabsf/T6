package br.ufscar.dc.compiladores.pascal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Tabela de símbolos com suporte a escopos aninhados.
 *
 * Implementada como uma pilha de escopos (List de mapas nome → entrada).
 * Cada vez que um subprograma é visitado, um novo escopo é empilhado;
 * ao sair do subprograma, o escopo é destruído.
 *
 * Isso permite que variáveis locais de funções/procedimentos não conflitem
 * com variáveis de mesmo nome em escopos externos.
 *
 * Exemplo de pilha durante a visita de uma função:
 *   [escopo global] → [escopo da função]
 *
 * A busca por um identificador percorre da pilha do topo para a base,
 * retornando o primeiro encontrado (escopo mais interno tem prioridade).
 */
public class TabelaDeSimbolos {

    /** Um escopo é um mapeamento de nome (em minúsculas) para entrada. */
    private static class Escopo {
        final LinkedHashMap<String, EntradaTabelaDeSimbolos> simbolos = new LinkedHashMap<>();
    }

    /** Pilha de escopos: o último elemento é o escopo atual (mais interno). */
    private final List<Escopo> pilha = new ArrayList<>();

    public TabelaDeSimbolos() {
        criarEscopo(); // escopo global criado no início da compilação
    }

    /**
     * Cria um novo escopo e o empilha.
     * Chamado ao entrar em um procedimento ou função.
     */
    public void criarEscopo() {
        pilha.add(new Escopo());
    }

    /**
     * Remove o escopo mais interno da pilha.
     * Chamado ao sair de um procedimento ou função.
     * O escopo global nunca é removido.
     */
    public void destruirEscopo() {
        if (pilha.size() > 1) {
            pilha.remove(pilha.size() - 1);
        }
    }

    /**
     * Adiciona uma entrada no escopo atual (mais interno).
     *
     * @param entrada a entrada a ser registrada
     */
    public void adicionar(EntradaTabelaDeSimbolos entrada) {
        escopoAtual().simbolos.put(entrada.nome.toLowerCase(), entrada);
    }

    /**
     * Verifica se o nome já existe no escopo atual.
     * Usado para detectar redeclaração de identificadores.
     *
     * @param nome o nome a ser verificado
     * @return true se já declarado no escopo atual
     */
    public boolean existeNoEscopoAtual(String nome) {
        return escopoAtual().simbolos.containsKey(nome.toLowerCase());
    }

    /**
     * Busca um identificador em todos os escopos, do mais interno ao mais externo.
     * Retorna null se não encontrado (identificador não declarado).
     *
     * @param nome o nome a ser buscado
     * @return a entrada correspondente, ou null se não encontrada
     */
    public EntradaTabelaDeSimbolos buscar(String nome) {
        String key = nome.toLowerCase();
        for (int i = pilha.size() - 1; i >= 0; i--) {
            EntradaTabelaDeSimbolos e = pilha.get(i).simbolos.get(key);
            if (e != null) return e;
        }
        return null;
    }

    /** Retorna o escopo mais interno (topo da pilha). */
    private Escopo escopoAtual() {
        return pilha.get(pilha.size() - 1);
    }
}
