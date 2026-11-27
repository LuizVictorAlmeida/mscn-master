package br.com.mscn.componentes.model;

/**
 * Tipos de movimentação possíveis no almoxarifado (entrada de lote/NF ou saída para produção).
 */
public enum TipoMovimentacao {
    ENTRADA("Entrada"),
    SAIDA("Saída"),
    CONFERENCIA("Conferência RX");

    private final String descricao;

    TipoMovimentacao(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
