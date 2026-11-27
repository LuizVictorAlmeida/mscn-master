package br.com.mscn.componentes.model;

/**
 * Categorias técnicas de componentes eletrônicos e insumos utilizados na linha produtiva da MSCN.
 */
public enum CategoriaComponente {
    SMD("SMD / SMT"),
    PTH("PTH (Through-Hole)"),
    CHICOTE("Chicote / Cabo"),
    INSUMO("Insumo / Mecânico"),
    OUTRO("Outro");

    private final String descricao;

    CategoriaComponente(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
