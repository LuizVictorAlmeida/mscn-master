package br.com.mscn.componentes.model;

/**
 * Perfis de acesso dos funcionários no sistema (define quais módulos e ações cada um pode executar).
 */
public enum PerfilUsuario {
    ADMIN("Gestor / Almoxarife"),
    OPERADOR("Operador de Produção"),
    COMPRAS("Compras / Turn-key");

    private final String descricao;

    PerfilUsuario(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
