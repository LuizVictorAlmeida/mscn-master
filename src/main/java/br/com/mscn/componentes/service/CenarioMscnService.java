package br.com.mscn.componentes.service;

import br.com.mscn.componentes.model.CategoriaComponente;
import br.com.mscn.componentes.model.Componente;
import br.com.mscn.componentes.model.MovimentacaoEstoque;
import br.com.mscn.componentes.model.TipoMovimentacao;
import br.com.mscn.componentes.repository.ComponenteRepository;
import br.com.mscn.componentes.repository.MovimentacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Serviço responsável por carregar o cenário de demonstração completo da MSCN
 * (13 carretéis SMT, movimentações e auditorias BOM) e limpar a base operacional.
 */
@Service
public class CenarioMscnService {

    public record ResumoCenario(
            int totalCarreteis,
            int totalMovimentacoes,
            int totalAlertasRefugo
    ) {}

    private final ComponenteRepository componenteRepository;
    private final MovimentacaoRepository movimentacaoRepository;

    public CenarioMscnService(ComponenteRepository componenteRepository,
                              MovimentacaoRepository movimentacaoRepository) {
        this.componenteRepository = componenteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
    }

    /** Remove todas as movimentações e carretéis operacionais mantendo os usuários intactos. */
    @Transactional
    public void limparDadosOperacionais() {
        movimentacaoRepository.deleteAllInBatch();
        componenteRepository.deleteAllInBatch();
    }

    /** Restaura de forma idempotente o cenário completo de demonstração MSCN. */
    @Transactional
    public ResumoCenario carregarCenarioMscn() {
        limparDadosOperacionais();

        LocalDateTime agora = LocalDateTime.now();

        Componente c1 = criarCarretel("MSCN-A101M1", "SMT-00101", "GRM188R61A106KE69D",
                "Capacitor MLCC 10uF 10V 0603 X5R", CategoriaComponente.SMD, "Murata",
                "L2511M1", "RUA-A-PRAT-01-NV-01", true, "MIGRACAO_ON_DEMAND",
                1842, 1000, 4000, agora.minusDays(60));

        Componente c2 = criarCarretel("MSCN-A102M2", "SMT-00102", "GRM155R71C104KA88D",
                "Capacitor MLCC 100nF 16V 0402 X7R", CategoriaComponente.SMD, "Murata",
                "L2604M8", "RUA-A-PRAT-01-NV-02", false, "RECEBIMENTO_NOVO",
                10000, 3000, 12000, agora.minusDays(14));

        Componente c3 = criarCarretel("MSCN-B201Y1", "SMT-00201", "RC0603FR-0710KL",
                "Resistor Thick Film 10k Ohm 1% 0603", CategoriaComponente.SMD, "Yageo",
                "L2510Y3", "RUA-A-PRAT-02-NV-01", true, "MIGRACAO_ON_DEMAND",
                2315, 2500, 5000, agora.minusDays(52));

        Componente c4 = criarCarretel("MSCN-B202S1", "SMT-00202", "CL10B104KB8NNNC",
                "Capacitor Cerâmico 100nF 50V 0603 X7R", CategoriaComponente.SMD, "Samsung Electro-Mechanics",
                "L2608S4", "RUA-A-PRAT-02-NV-02", false, "RECEBIMENTO_NOVO",
                4000, 1500, 5000, agora.minusDays(9));

        Componente c5 = criarCarretel("MSCN-C301T1", "SMT-00301", "LM1117IMPX-3.3",
                "Regulador Linear LDO 3.3V 800mA SOT-223", CategoriaComponente.SMD, "Texas Instruments",
                "L2509T9", "RUA-B-PRAT-01-NV-01", true, "MIGRACAO_ON_DEMAND",
                340, 500, 2500, agora.minusDays(45));

        Componente c6 = criarCarretel("MSCN-C302N1", "SMT-00302", "BSS138",
                "MOSFET Canal N 50V 220mA SOT-23", CategoriaComponente.SMD, "Nexperia",
                "L2602N2", "RUA-B-PRAT-01-NV-02", false, "RECEBIMENTO_NOVO",
                3000, 1000, 4000, agora.minusDays(19));

        Componente c7 = criarCarretel("MSCN-D401K1", "SMT-00401", "C1608X7R1E105K080AB",
                "Capacitor MLCC 1uF 25V 0603 X7R", CategoriaComponente.SMD, "TDK",
                "L2512K5", "EST-LEGADO-PRAT-04", true, "MIGRACAO_ON_DEMAND",
                615, 1000, 4000, agora.minusDays(38));

        Componente c8 = criarCarretel("MSCN-D402S2", "SMT-00402", "STM32F103C8T6",
                "Microcontrolador ARM Cortex-M3 LQFP-48", CategoriaComponente.SMD, "STMicroelectronics",
                "L2606S7", "RUA-B-PRAT-02-NV-01", false, "RECEBIMENTO_NOVO",
                1250, 400, 2000, agora.minusDays(6));

        Componente c9 = criarCarretel("MSCN-E501V1", "SMT-00501", "CRCW0805100RFKEA",
                "Resistor Automotivo 100 Ohm 1% 0805", CategoriaComponente.SMD, "Vishay",
                "L2508V1", "EST-LEGADO-PRAT-07", true, "MIGRACAO_ON_DEMAND",
                4120, 1500, 5000, agora.minusDays(28));

        Componente c10 = criarCarretel("MSCN-E502S3", "SMT-00502", "CL05A105KA5NQNC",
                "Capacitor MLCC 1uF 25V 0402 X5R", CategoriaComponente.SMD, "Samsung Electro-Mechanics",
                "L2609S1", "RUA-B-PRAT-02-NV-02", false, "RECEBIMENTO_NOVO",
                11200, 2000, 10000, agora.minusDays(2));

        Componente c11 = criarCarretel("MSCN-A103M3", "SMT-00103", "GRM188R61A106KE69D",
                "Capacitor MLCC 10uF 10V 0603 X5R", CategoriaComponente.SMD, "Murata",
                "L2605M3", "RUA-A-PRAT-01-NV-03", false, "RECEBIMENTO_NOVO",
                4000, 1000, 4000, agora.minusDays(22));

        Componente c12 = criarCarretel("MSCN-A104M4", "SMT-00104", "GRM188R61A106KE69D",
                "Capacitor MLCC 10uF 10V 0603 X5R", CategoriaComponente.SMD, "Murata",
                "L2610M9", "RUA-A-PRAT-01-NV-04", false, "RECEBIMENTO_NOVO",
                4000, 1000, 4000, agora.minusDays(5));

        Componente c13 = criarCarretel("MSCN-B203Y2", "SMT-00203", "RC0603FR-0710KL",
                "Resistor Thick Film 10k Ohm 1% 0603", CategoriaComponente.SMD, "Yageo",
                "L2601Y7", "RUA-A-PRAT-02-NV-03", true, "MIGRACAO_ON_DEMAND",
                890, 500, 5000, agora.minusDays(30));

        List<Componente> salvos = componenteRepository.saveAll(
                List.of(c1, c2, c3, c4, c5, c6, c7, c8, c9, c10, c11, c12, c13));

        MovimentacaoEstoque m1 = new MovimentacaoEstoque();
        m1.setComponente(salvos.get(1));
        m1.setTipo(TipoMovimentacao.ENTRADA);
        m1.setQuantidade(10000);
        m1.setSaldoAnterior(0);
        m1.setSaldoResultante(10000);
        m1.setObservacao("Recebimento Doca — NF 48291 | UID " + salvos.get(1).getUid());
        m1.setUsuarioResponsavel("Carlos Silva (Gestor)");
        m1.setDataHora(agora.minusDays(14));

        MovimentacaoEstoque m2 = new MovimentacaoEstoque();
        m2.setComponente(salvos.get(2));
        m2.setTipo(TipoMovimentacao.SAIDA);
        m2.setQuantidade(2685);
        m2.setSaldoAnterior(5000);
        m2.setSaldoResultante(2315);
        m2.setObservacao("Requisição OP-2041 Linha SMT-02");
        m2.setUsuarioResponsavel("Mariana Costa (Linha SMD)");
        m2.setDataHora(agora.minusDays(3));

        MovimentacaoEstoque m3 = new MovimentacaoEstoque();
        m3.setComponente(salvos.get(0));
        m3.setTipo(TipoMovimentacao.CONFERENCIA);
        m3.setQuantidade(158);
        m3.setSaldoAnterior(2000);
        m3.setSaldoResultante(1842);
        m3.setObservacao("Conferência Raio-X / Retorno de Linha — UID " + salvos.get(0).getUid());
        m3.setUsuarioResponsavel("Mariana Costa (Linha SMD)");
        m3.setDataHora(agora.minusHours(5));

        MovimentacaoEstoque audNormal = new MovimentacaoEstoque();
        audNormal.setComponente(salvos.get(3));
        audNormal.setTipo(TipoMovimentacao.CONFERENCIA);
        audNormal.setQuantidade(1002);
        audNormal.setSaldoAnterior(5002);
        audNormal.setSaldoResultante(4000);
        audNormal.setOrdemProducao("OP-2026-079");
        audNormal.setConsumoTeoricoBom(1000);
        audNormal.setConsumoRealRaioX(1002);
        audNormal.setPercentualDivergencia(0.2);
        audNormal.setAlertaRefugo(false);
        audNormal.setObservacao("Auditoria BOM OP-2026-079 — Perda dentro da tolerância (0,2%) | UID " + salvos.get(3).getUid());
        audNormal.setUsuarioResponsavel("Mariana Costa (Linha SMD)");
        audNormal.setDataHora(agora.minusHours(12));

        MovimentacaoEstoque audCritica = new MovimentacaoEstoque();
        audCritica.setComponente(salvos.get(0));
        audCritica.setTipo(TipoMovimentacao.CONFERENCIA);
        audCritica.setQuantidade(1018);
        audCritica.setSaldoAnterior(2860);
        audCritica.setSaldoResultante(1842);
        audCritica.setOrdemProducao("OP-2026-082");
        audCritica.setConsumoTeoricoBom(1000);
        audCritica.setConsumoRealRaioX(1018);
        audCritica.setPercentualDivergencia(1.8);
        audCritica.setAlertaRefugo(true);
        audCritica.setObservacao("Auditoria BOM OP-2026-082 — Divergência crítica Feeder #04 Pick-and-Place (1,8%)");
        audCritica.setUsuarioResponsavel("Mariana Costa (Linha SMD)");
        audCritica.setDataHora(agora.minusHours(2));

        List<MovimentacaoEstoque> movs = movimentacaoRepository.saveAll(
                List.of(m1, m2, m3, audNormal, audCritica));

        return new ResumoCenario(salvos.size(), movs.size(), 1);
    }

    private Componente criarCarretel(String uid, String codigo, String partNumber, String nome,
                                     CategoriaComponente categoria, String fabricante, String lote,
                                     String endereco, boolean carretelAberto, String origemMigracao,
                                     int quantidade, int minimo, int maximo, LocalDateTime dataEntrada) {
        Componente c = new Componente();
        c.setUid(uid);
        c.setCodigo(codigo);
        c.setPartNumber(partNumber);
        c.setNome(nome);
        c.setCategoria(categoria);
        c.setFabricante(fabricante);
        c.setLote(lote);
        c.setDescricao("Carretel SMT padrão EIA-481 (" + partNumber + ")");
        c.setLocalizacao(endereco);
        c.setEnderecoEstoque(endereco);
        c.setCarretelAberto(carretelAberto);
        c.setOrigemMigracao(origemMigracao);
        c.setQuantidade(quantidade);
        c.setEstoqueMinimo(minimo);
        c.setEstoqueMaximo(maximo);
        c.setDataEntrada(dataEntrada);
        return c;
    }
}
