package br.com.mscn.componentes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.security.SecureRandom;
import java.time.LocalDateTime;

/**
 * Entidade JPA que representa a tabela "componentes" no banco MySQL.
 * Armazena identificação técnica, rastreabilidade individual por carretel SMT (UID),
 * localização física e faixas de estoque (mínimo/máximo).
 */
@Entity
@Table(name = "componentes")
public class Componente {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String UID_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Size(max = 20)
    @Column(name = "uid", nullable = false, unique = true, length = 20)
    private String uid;

    @NotBlank(message = "Informe o código do componente.")
    @Size(max = 30)
    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Size(max = 80)
    @Column(length = 80)
    private String partNumber;

    @NotBlank(message = "Informe o nome do componente.")
    @Size(max = 120)
    @Column(nullable = false, length = 120)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CategoriaComponente categoria = CategoriaComponente.SMD;

    @Size(max = 100)
    private String fabricante;

    @Size(max = 50)
    @Column(length = 50)
    private String lote;

    @Size(max = 255)
    private String descricao;

    @NotBlank(message = "Informe a localização do componente.")
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String localizacao;

    @Size(max = 60)
    @Column(length = 60)
    private String enderecoEstoque;

    @Column(nullable = false)
    private boolean carretelAberto = false;

    @Size(max = 30)
    @Column(length = 30)
    private String origemMigracao = "RECEBIMENTO_NOVO";

    @NotNull(message = "Informe a quantidade atual.")
    @Min(value = 0, message = "A quantidade não pode ser negativa.")
    @Column(nullable = false)
    private Integer quantidade = 0;

    @NotNull(message = "Informe o estoque mínimo.")
    @Min(value = 0, message = "O estoque mínimo não pode ser negativo.")
    @Column(nullable = false)
    private Integer estoqueMinimo = 0;

    @NotNull(message = "Informe o estoque máximo.")
    @Min(value = 0, message = "O estoque máximo não pode ser negativo.")
    @Column(nullable = false)
    private Integer estoqueMaximo = 0;

    @Column(updatable = false)
    private LocalDateTime dataEntrada;

    private LocalDateTime ultimaAtualizacao;

    /** Gera um identificador único no padrão MSCN-XXXXXX (6 caracteres alfanuméricos maiúsculos). */
    public static String gerarNovoUid() {
        StringBuilder sb = new StringBuilder("MSCN-");
        for (int i = 0; i < 6; i++) {
            sb.append(UID_CHARS.charAt(RANDOM.nextInt(UID_CHARS.length())));
        }
        return sb.toString();
    }

    /** Retorna a condição operacional do carretel em estoque. */
    public String getStatusCarretel() {
        return carretelAberto ? "FRACIONADO" : "LACRADO";
    }

    /** Calcula o status atual do componente comparando saldo com mínimo e máximo. */
    public String getStatusEstoque() {
        if (quantidade == null || estoqueMinimo == null || estoqueMaximo == null) return "Não definido";
        if (quantidade < estoqueMinimo) return "Abaixo do mínimo";
        if (quantidade > estoqueMaximo) return "Acima do máximo";
        return "Adequado";
    }

    /** Quando o item está abaixo do mínimo, calcula quanto falta para atingir o estoque máximo. */
    public int getQuantidadeSugeridaCompra() {
        if (quantidade == null || estoqueMinimo == null || estoqueMaximo == null) return 0;
        if (quantidade >= estoqueMinimo) return 0;
        return Math.max(0, estoqueMaximo - quantidade);
    }

    /** Retorna a proporção (0 a 100%) do estoque atual em relação ao máximo para a barra visual. */
    public int getPercentualEstoque() {
        if (quantidade == null || estoqueMaximo == null || estoqueMaximo <= 0) return 0;
        return Math.min(100, (int) Math.round((quantidade * 100.0) / estoqueMaximo));
    }

    /** Executado automaticamente pelo JPA antes de inserir: gera UID, dataEntrada e normaliza campos. */
    @PrePersist
    private void aoInserir() {
        if (uid == null || uid.isBlank()) {
            uid = gerarNovoUid();
        }
        if (dataEntrada == null) {
            dataEntrada = LocalDateTime.now();
        }
        if (origemMigracao == null || origemMigracao.isBlank()) {
            origemMigracao = "RECEBIMENTO_NOVO";
        }
        prepararEValidar();
    }

    /** Executado automaticamente pelo JPA antes de atualizar: normaliza campos e valida limites. */
    @PreUpdate
    private void aoAtualizar() {
        prepararEValidar();
    }

    private void prepararEValidar() {
        if (codigo != null) {
            codigo = codigo.trim().toUpperCase();
        }
        if (uid != null) {
            uid = uid.trim().toUpperCase();
        }
        if (partNumber != null) {
            partNumber = partNumber.trim().toUpperCase();
        }
        if (lote != null) {
            lote = lote.trim().toUpperCase();
        }
        if (enderecoEstoque != null) {
            enderecoEstoque = enderecoEstoque.trim().toUpperCase();
        }
        if ((localizacao == null || localizacao.isBlank()) && enderecoEstoque != null && !enderecoEstoque.isBlank()) {
            localizacao = enderecoEstoque;
        }
        if ((enderecoEstoque == null || enderecoEstoque.isBlank()) && localizacao != null && !localizacao.isBlank()) {
            enderecoEstoque = localizacao.trim().toUpperCase();
        }
        if (categoria == null) {
            categoria = CategoriaComponente.OUTRO;
        }
        if (estoqueMinimo != null && estoqueMaximo != null && estoqueMinimo > estoqueMaximo) {
            throw new IllegalArgumentException("O estoque mínimo não pode ser maior que o estoque máximo.");
        }
        ultimaAtualizacao = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getPartNumber() { return partNumber; }
    public void setPartNumber(String partNumber) { this.partNumber = partNumber; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public CategoriaComponente getCategoria() { return categoria != null ? categoria : CategoriaComponente.OUTRO; }
    public void setCategoria(CategoriaComponente categoria) { this.categoria = categoria; }
    public String getFabricante() { return fabricante; }
    public void setFabricante(String fabricante) { this.fabricante = fabricante; }
    public String getLote() { return lote; }
    public void setLote(String lote) { this.lote = lote; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public String getLocalizacao() { return localizacao; }
    public void setLocalizacao(String localizacao) { this.localizacao = localizacao; }
    public String getEnderecoEstoque() { return enderecoEstoque; }
    public void setEnderecoEstoque(String enderecoEstoque) { this.enderecoEstoque = enderecoEstoque; }
    public boolean isCarretelAberto() { return carretelAberto; }
    public void setCarretelAberto(boolean carretelAberto) { this.carretelAberto = carretelAberto; }
    public String getOrigemMigracao() { return origemMigracao; }
    public void setOrigemMigracao(String origemMigracao) { this.origemMigracao = origemMigracao; }
    public Integer getQuantidade() { return quantidade; }
    public void setQuantidade(Integer quantidade) { this.quantidade = quantidade; }
    public Integer getEstoqueMinimo() { return estoqueMinimo; }
    public void setEstoqueMinimo(Integer estoqueMinimo) { this.estoqueMinimo = estoqueMinimo; }
    public Integer getEstoqueMaximo() { return estoqueMaximo; }
    public void setEstoqueMaximo(Integer estoqueMaximo) { this.estoqueMaximo = estoqueMaximo; }
    public LocalDateTime getDataEntrada() { return dataEntrada; }
    public void setDataEntrada(LocalDateTime dataEntrada) { this.dataEntrada = dataEntrada; }
    public LocalDateTime getUltimaAtualizacao() { return ultimaAtualizacao; }
    public void setUltimaAtualizacao(LocalDateTime ultimaAtualizacao) { this.ultimaAtualizacao = ultimaAtualizacao; }
}
