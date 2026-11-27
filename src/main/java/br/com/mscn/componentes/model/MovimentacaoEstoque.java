package br.com.mscn.componentes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

/**
 * Entidade JPA que registra o histórico auditável de entradas e saídas de cada componente.
 * Mapeada para a tabela "movimentacoes_estoque".
 */
@Entity
@Table(name = "movimentacoes_estoque")
public class MovimentacaoEstoque {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "componente_id", nullable = false)
    private Componente componente;

    @Enumerated(EnumType.STRING)
    @NotNull(message = "Selecione o tipo de movimentação.")
    @Column(nullable = false, length = 15)
    private TipoMovimentacao tipo;

    @NotNull(message = "Informe a quantidade.")
    @Min(value = 0, message = "A quantidade não pode ser negativa.")
    @Column(nullable = false)
    private Integer quantidade;

    @Column(nullable = false)
    private Integer saldoAnterior;

    @Column(nullable = false)
    private Integer saldoResultante;

    @Size(max = 50)
    @Column(length = 50)
    private String ordemProducao;

    private Integer consumoTeoricoBom;

    private Integer consumoRealRaioX;

    private Double percentualDivergencia;

    @Column(nullable = false)
    private boolean alertaRefugo = false;

    @Size(max = 200)
    @Column(length = 200)
    private String observacao;

    @Size(max = 100)
    @Column(length = 100)
    private String usuarioResponsavel;

    @Column(nullable = false)
    private LocalDateTime dataHora;

    @PrePersist
    private void registrarData() {
        if (dataHora == null) {
            dataHora = LocalDateTime.now();
        }
    }

    public boolean isAuditoriaBom() {
        return consumoTeoricoBom != null && consumoRealRaioX != null;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Componente getComponente() { return componente; }
    public void setComponente(Componente componente) { this.componente = componente; }
    public TipoMovimentacao getTipo() { return tipo; }
    public void setTipo(TipoMovimentacao tipo) { this.tipo = tipo; }
    public Integer getQuantidade() { return quantidade; }
    public void setQuantidade(Integer quantidade) { this.quantidade = quantidade; }
    public Integer getSaldoAnterior() { return saldoAnterior; }
    public void setSaldoAnterior(Integer saldoAnterior) { this.saldoAnterior = saldoAnterior; }
    public Integer getSaldoResultante() { return saldoResultante; }
    public void setSaldoResultante(Integer saldoResultante) { this.saldoResultante = saldoResultante; }
    public String getOrdemProducao() { return ordemProducao; }
    public void setOrdemProducao(String ordemProducao) { this.ordemProducao = ordemProducao; }
    public Integer getConsumoTeoricoBom() { return consumoTeoricoBom; }
    public void setConsumoTeoricoBom(Integer consumoTeoricoBom) { this.consumoTeoricoBom = consumoTeoricoBom; }
    public Integer getConsumoRealRaioX() { return consumoRealRaioX; }
    public void setConsumoRealRaioX(Integer consumoRealRaioX) { this.consumoRealRaioX = consumoRealRaioX; }
    public Double getPercentualDivergencia() { return percentualDivergencia; }
    public void setPercentualDivergencia(Double percentualDivergencia) { this.percentualDivergencia = percentualDivergencia; }
    public boolean isAlertaRefugo() { return alertaRefugo; }
    public void setAlertaRefugo(boolean alertaRefugo) { this.alertaRefugo = alertaRefugo; }
    public String getObservacao() { return observacao; }
    public void setObservacao(String observacao) { this.observacao = observacao; }
    public String getUsuarioResponsavel() { return usuarioResponsavel; }
    public void setUsuarioResponsavel(String usuarioResponsavel) { this.usuarioResponsavel = usuarioResponsavel; }
    public LocalDateTime getDataHora() { return dataHora; }
    public void setDataHora(LocalDateTime dataHora) { this.dataHora = dataHora; }
}
