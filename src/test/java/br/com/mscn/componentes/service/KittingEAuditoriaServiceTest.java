package br.com.mscn.componentes.service;

import br.com.mscn.componentes.model.CategoriaComponente;
import br.com.mscn.componentes.model.Componente;
import br.com.mscn.componentes.model.MovimentacaoEstoque;
import br.com.mscn.componentes.model.TipoMovimentacao;
import br.com.mscn.componentes.repository.ComponenteRepository;
import br.com.mscn.componentes.repository.MovimentacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KittingEAuditoriaServiceTest {

    @Mock
    private ComponenteRepository componenteRepository;

    @Mock
    private MovimentacaoRepository movimentacaoRepository;

    private EstoqueService estoqueService;

    @BeforeEach
    void setUp() {
        estoqueService = new EstoqueService(componenteRepository, movimentacaoRepository);
    }

    @Test
    void devePriorizarFracionadosMenorSaldoEDepoisLacradosPorFifo() {
        LocalDateTime base = LocalDateTime.now();

        Componente lacradoNovo = criarComponente(1L, "MSCN-LAC2", "GRM188R61A106KE69D", false, 4000, base.minusDays(5));
        Componente fracionadoMaior = criarComponente(2L, "MSCN-FRA2", "GRM188R61A106KE69D", true, 1800, base.minusDays(20));
        Componente lacradoAntigo = criarComponente(3L, "MSCN-LAC1", "GRM188R61A106KE69D", false, 4000, base.minusDays(30));
        Componente fracionadoMenor = criarComponente(4L, "MSCN-FRA1", "GRM188R61A106KE69D", true, 600, base.minusDays(10));

        when(componenteRepository.findByPartNumberIgnoreCaseAndQuantidadeGreaterThan("GRM188R61A106KE69D", 0))
                .thenReturn(List.of(lacradoNovo, fracionadoMaior, lacradoAntigo, fracionadoMenor));

        EstoqueService.PlanoKitting plano = estoqueService.simularPlanoKitting(
                "GRM188R61A106KE69D", "OP-2026-084", 3000);

        assertTrue(plano.estoqueSuficiente());
        assertEquals(3000, plano.quantidadeAtendida());
        assertEquals(3, plano.itens().size());

        assertEquals("MSCN-FRA1", plano.itens().get(0).uid());
        assertEquals(600, plano.itens().get(0).quantidadeRetirar());

        assertEquals("MSCN-FRA2", plano.itens().get(1).uid());
        assertEquals(1800, plano.itens().get(1).quantidadeRetirar());

        assertEquals("MSCN-LAC1", plano.itens().get(2).uid());
        assertEquals(600, plano.itens().get(2).quantidadeRetirar());
        assertEquals(3400, plano.itens().get(2).saldoPosRetirada());
    }

    @Test
    void deveConfirmarBaixaKittingMarcandoCarretelAbertoEVinculandoOp() {
        LocalDateTime base = LocalDateTime.now();
        Componente lacradoAntigo = criarComponente(10L, "MSCN-LAC1", "RC0603FR-0710KL", false, 5000, base.minusDays(25));

        when(componenteRepository.findByPartNumberIgnoreCaseAndQuantidadeGreaterThan("RC0603FR-0710KL", 0))
                .thenReturn(List.of(lacradoAntigo));
        when(componenteRepository.findById(10L)).thenReturn(Optional.of(lacradoAntigo));
        when(componenteRepository.save(any(Componente.class))).thenAnswer(inv -> inv.getArgument(0));
        when(movimentacaoRepository.save(any(MovimentacaoEstoque.class))).thenAnswer(inv -> inv.getArgument(0));

        EstoqueService.ResultadoBaixaKitting resultado = estoqueService.confirmarBaixaKitting(
                "RC0603FR-0710KL", "OP-2026-090", 1200, "Mariana Costa");

        assertEquals("OP-2026-090", resultado.ordemProducao());
        assertEquals(1200, resultado.totalRetirado());
        assertTrue(lacradoAntigo.isCarretelAberto());
        assertEquals(3800, lacradoAntigo.getQuantidade());
    }

    @Test
    void deveCalcularDivergenciaBomEDispararAlertaApenasAcimaDeMeioPorCento() {
        Componente c1 = criarComponente(20L, "MSCN-AUD1", "GRM188R61A106KE69D", true, 2000, LocalDateTime.now().minusDays(10));
        when(componenteRepository.findByUidIgnoreCase("MSCN-AUD1")).thenReturn(Optional.of(c1));
        when(componenteRepository.save(any(Componente.class))).thenAnswer(inv -> inv.getArgument(0));
        when(movimentacaoRepository.save(any(MovimentacaoEstoque.class))).thenAnswer(inv -> inv.getArgument(0));

        // 0.2% (consumo real 1002 vs BOM 1000) -> sem alerta
        MovimentacaoEstoque mOk = estoqueService.registrarDevolucaoAuditoria(
                "MSCN-AUD1", "OP-2026-101", 1000, 998, "Feeder 1", "Mariana");
        assertEquals(0.2, mOk.getPercentualDivergencia());
        assertFalse(mOk.isAlertaRefugo());
        assertEquals(TipoMovimentacao.CONFERENCIA, mOk.getTipo());

        // Agora saldo é 998. Teste limite exato 0.5% (consumo real 201 vs BOM 200) -> sem alerta (> 0.5%)
        MovimentacaoEstoque mLimite = estoqueService.registrarDevolucaoAuditoria(
                "MSCN-AUD1", "OP-2026-102", 200, 797, "Feeder 2", "Mariana");
        assertEquals(0.5, mLimite.getPercentualDivergencia());
        assertFalse(mLimite.isAlertaRefugo());

        // Agora saldo é 797. Consumo real 509 vs BOM 500 -> 1.8% -> ALERTA REFUGO TRUE
        MovimentacaoEstoque mAlerta = estoqueService.registrarDevolucaoAuditoria(
                "MSCN-AUD1", "OP-2026-103", 500, 288, "Feeder 4", "Mariana");
        assertEquals(1.8, mAlerta.getPercentualDivergencia());
        assertTrue(mAlerta.isAlertaRefugo());
        assertEquals(288, c1.getQuantidade());
    }

    private Componente criarComponente(Long id, String uid, String partNumber,
                                       boolean aberto, int qtd, LocalDateTime dataEntrada) {
        Componente c = new Componente();
        c.setId(id);
        c.setUid(uid);
        c.setCodigo("SMT-" + id);
        c.setPartNumber(partNumber);
        c.setNome("Componente " + partNumber);
        c.setCategoria(CategoriaComponente.SMD);
        c.setFabricante("Murata");
        c.setLote("L2601");
        c.setLocalizacao("RUA-A-PRAT-01-NV-0" + id);
        c.setEnderecoEstoque("RUA-A-PRAT-01-NV-0" + id);
        c.setCarretelAberto(aberto);
        c.setQuantidade(qtd);
        c.setEstoqueMinimo(100);
        c.setEstoqueMaximo(5000);
        c.setDataEntrada(dataEntrada);
        return c;
    }
}
