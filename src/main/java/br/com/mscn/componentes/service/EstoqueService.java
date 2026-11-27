package br.com.mscn.componentes.service;

import br.com.mscn.componentes.model.CategoriaComponente;
import br.com.mscn.componentes.model.Componente;
import br.com.mscn.componentes.model.MovimentacaoEstoque;
import br.com.mscn.componentes.model.TipoMovimentacao;
import br.com.mscn.componentes.repository.ComponenteRepository;
import br.com.mscn.componentes.repository.MovimentacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Camada de serviço que concentra as regras de negócio do almoxarifado:
 * cálculo de KPIs, filtros de busca, movimentação transacional, kitting FIFO,
 * auditoria de divergência BOM (>0,5%) e exportação CSV.
 */
@Service
public class EstoqueService {

    public record ResumoEstoque(
            long totalSkus,
            long totalUnidades,
            long abaixoMinimo,
            long acimaMaximo,
            long adequados
    ) {}

    public record ItemPlanoKitting(
            Long componenteId,
            String uid,
            String codigo,
            String partNumber,
            String nome,
            String fabricante,
            String lote,
            String enderecoEstoque,
            boolean carretelAberto,
            LocalDateTime dataEntrada,
            int saldoDisponivel,
            int quantidadeRetirar,
            int saldoPosRetirada,
            int prioridadeOrdem,
            String motivoPrioridade
    ) {}

    public record PlanoKitting(
            String partNumber,
            String ordemProducao,
            int quantidadeSolicitada,
            int quantidadeAtendida,
            int saldoTotalDisponivel,
            boolean estoqueSuficiente,
            List<ItemPlanoKitting> itens
    ) {}

    public record ResultadoBaixaKitting(
            String ordemProducao,
            String partNumber,
            int totalRetirado,
            List<ItemPlanoKitting> itensRetirados
    ) {}

    /**
     * Regra de priorização do Kitting SMT:
     * 1º Fracionados/abertos primeiro (menor saldo primeiro para zerar pontas);
     * 2º Lacrados por FIFO (dataEntrada mais antiga primeiro).
     */
    private static final Comparator<Componente> KITTING_COMPARATOR = Comparator
            .comparing(Componente::isCarretelAberto, Comparator.reverseOrder())
            .thenComparingInt(c -> c.isCarretelAberto()
                    ? (c.getQuantidade() != null ? c.getQuantidade() : 0)
                    : Integer.MAX_VALUE)
            .thenComparing(Componente::getDataEntrada, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Componente::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final ComponenteRepository componenteRepository;
    private final MovimentacaoRepository movimentacaoRepository;

    public EstoqueService(ComponenteRepository componenteRepository,
                          MovimentacaoRepository movimentacaoRepository) {
        this.componenteRepository = componenteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
    }

    /** Calcula os totais exibidos nos cards do painel (SKUs, unidades, críticos e excessos). */
    public ResumoEstoque calcularResumo() {
        List<Componente> todos = componenteRepository.findAll();
        long totalSkus = todos.size();
        long totalUnidades = 0;
        long abaixoMinimo = 0;
        long acimaMaximo = 0;
        long adequados = 0;

        for (Componente c : todos) {
            totalUnidades += c.getQuantidade() != null ? c.getQuantidade() : 0;
            switch (c.getStatusEstoque()) {
                case "Abaixo do mínimo" -> abaixoMinimo++;
                case "Acima do máximo" -> acimaMaximo++;
                case "Adequado" -> adequados++;
                default -> { }
            }
        }
        return new ResumoEstoque(totalSkus, totalUnidades, abaixoMinimo, acimaMaximo, adequados);
    }

    public List<Componente> buscarComponentes(String busca, CategoriaComponente categoria, String status) {
        String buscaLimpa = (busca != null && !busca.isBlank()) ? busca.trim() : null;
        List<Componente> filtrados = componenteRepository.buscarComFiltros(buscaLimpa, categoria);

        if (status == null || status.isBlank() || "todos".equalsIgnoreCase(status)) {
            return filtrados;
        }

        return filtrados.stream()
                .filter(c -> switch (status.toLowerCase()) {
                    case "baixo" -> "Abaixo do mínimo".equals(c.getStatusEstoque());
                    case "alto" -> "Acima do máximo".equals(c.getStatusEstoque());
                    case "adequado" -> "Adequado".equals(c.getStatusEstoque());
                    default -> true;
                })
                .toList();
    }

    /**
     * Registra entrada ou saída de estoque de forma transacional (se algo falhar, desfaz tudo).
     * Impede que uma saída deixe o saldo negativo e grava o usuário responsável pela operação.
     */
    @Transactional
    public MovimentacaoEstoque registrarMovimentacao(Long componenteId,
                                                     TipoMovimentacao tipo,
                                                     Integer quantidade,
                                                     String observacao,
                                                     String usuarioResponsavel) {
        if (componenteId == null) {
            throw new IllegalArgumentException("Selecione um componente.");
        }
        if (tipo == null) {
            throw new IllegalArgumentException("Selecione o tipo de movimentação.");
        }
        if (quantidade == null || quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade movimentada deve ser maior que zero.");
        }

        Componente componente = componenteRepository.findById(componenteId)
                .orElseThrow(() -> new IllegalArgumentException("Componente não encontrado."));

        int saldoAnterior = componente.getQuantidade() != null ? componente.getQuantidade() : 0;
        int saldoResultante = tipo == TipoMovimentacao.ENTRADA
                ? saldoAnterior + quantidade
                : saldoAnterior - quantidade;

        if (saldoResultante < 0) {
            throw new IllegalArgumentException(
                    "Saldo insuficiente para baixa. Disponível em estoque: " + saldoAnterior + " un.");
        }

        componente.setQuantidade(saldoResultante);
        componenteRepository.save(componente);

        MovimentacaoEstoque movimentacao = new MovimentacaoEstoque();
        movimentacao.setComponente(componente);
        movimentacao.setTipo(tipo);
        movimentacao.setQuantidade(quantidade);
        movimentacao.setSaldoAnterior(saldoAnterior);
        movimentacao.setSaldoResultante(saldoResultante);
        movimentacao.setObservacao(observacao != null ? observacao.trim() : null);
        movimentacao.setUsuarioResponsavel(usuarioResponsavel);

        return movimentacaoRepository.save(movimentacao);
    }

    /** Lista Part Numbers com saldo disponível para seleção na tela de Kitting OP. */
    public List<String> listarPartNumbersDisponiveis() {
        return componenteRepository.findPartNumbersDisponiveis();
    }

    /**
     * Simula o plano de separação para Ordem de Produção priorizando:
     * 1) Carretéis fracionados (menor saldo primeiro);
     * 2) Carretéis lacrados mais antigos (FIFO).
     */
    public PlanoKitting simularPlanoKitting(String partNumber, String ordemProducao, Integer quantidadeNecessaria) {
        if (partNumber == null || partNumber.isBlank()) {
            throw new IllegalArgumentException("Selecione um Part Number para gerar o plano de kitting.");
        }
        if (ordemProducao == null || ordemProducao.isBlank()) {
            throw new IllegalArgumentException("Informe o número da Ordem de Produção (ex.: OP-2026-084).");
        }
        if (quantidadeNecessaria == null || quantidadeNecessaria <= 0) {
            throw new IllegalArgumentException("Informe uma quantidade necessária maior que zero.");
        }

        String pnLimpo = partNumber.trim().toUpperCase();
        String opLimpa = ordemProducao.trim().toUpperCase();

        List<Componente> candidatos = componenteRepository
                .findByPartNumberIgnoreCaseAndQuantidadeGreaterThan(pnLimpo, 0)
                .stream()
                .sorted(KITTING_COMPARATOR)
                .toList();

        int saldoTotalDisponivel = candidatos.stream()
                .mapToInt(c -> c.getQuantidade() != null ? c.getQuantidade() : 0)
                .sum();

        int restante = quantidadeNecessaria;
        int atendido = 0;
        int prioridade = 1;
        List<ItemPlanoKitting> itens = new ArrayList<>();

        for (Componente c : candidatos) {
            if (restante <= 0) break;
            int disponivel = c.getQuantidade() != null ? c.getQuantidade() : 0;
            if (disponivel <= 0) continue;

            int retirar = Math.min(disponivel, restante);
            int posRetirada = disponivel - retirar;
            String endereco = (c.getEnderecoEstoque() != null && !c.getEnderecoEstoque().isBlank())
                    ? c.getEnderecoEstoque()
                    : c.getLocalizacao();
            String motivo = c.isCarretelAberto()
                    ? "1ª Prioridade: Fracionado (menor saldo)"
                    : "2ª Prioridade: Lacrado (FIFO por data de entrada)";

            itens.add(new ItemPlanoKitting(
                    c.getId(),
                    c.getUid(),
                    c.getCodigo(),
                    c.getPartNumber(),
                    c.getNome(),
                    c.getFabricante(),
                    c.getLote(),
                    endereco,
                    c.isCarretelAberto(),
                    c.getDataEntrada(),
                    disponivel,
                    retirar,
                    posRetirada,
                    prioridade++,
                    motivo
            ));

            restante -= retirar;
            atendido += retirar;
        }

        return new PlanoKitting(
                pnLimpo,
                opLimpa,
                quantidadeNecessaria,
                atendido,
                saldoTotalDisponivel,
                atendido >= quantidadeNecessaria,
                itens
        );
    }

    /**
     * Efetiva a baixa do plano de Kitting FIFO para a linha SMT, marcando os carretéis
     * retirados como abertos/fracionados e vinculando as movimentações à Ordem de Produção.
     */
    @Transactional
    public ResultadoBaixaKitting confirmarBaixaKitting(String partNumber,
                                                       String ordemProducao,
                                                       Integer quantidadeNecessaria,
                                                       String usuarioResponsavel) {
        PlanoKitting plano = simularPlanoKitting(partNumber, ordemProducao, quantidadeNecessaria);
        if (plano.itens().isEmpty()) {
            throw new IllegalArgumentException("Nenhum carretel com saldo disponível encontrado para " + plano.partNumber() + ".");
        }
        if (!plano.estoqueSuficiente()) {
            throw new IllegalArgumentException(
                    "Saldo insuficiente para a " + plano.ordemProducao()
                    + ". Disponível: " + plano.saldoTotalDisponivel()
                    + " un. / Necessário: " + plano.quantidadeSolicitada() + " un.");
        }

        List<ItemPlanoKitting> efetivados = new ArrayList<>();
        for (ItemPlanoKitting item : plano.itens()) {
            Componente comp = componenteRepository.findById(item.componenteId())
                    .orElseThrow(() -> new IllegalArgumentException("Carretel não encontrado: " + item.uid()));

            int saldoAnterior = comp.getQuantidade() != null ? comp.getQuantidade() : 0;
            if (saldoAnterior < item.quantidadeRetirar()) {
                throw new IllegalArgumentException(
                        "Saldo alterado concorrentemente no carretel " + comp.getUid()
                        + ". Gere o plano novamente.");
            }

            int saldoFinal = saldoAnterior - item.quantidadeRetirar();
            comp.setQuantidade(saldoFinal);
            comp.setCarretelAberto(true);
            componenteRepository.save(comp);

            String obs = "Kitting " + plano.ordemProducao()
                    + " — Retirada Linha SMT | End.: " + item.enderecoEstoque()
                    + " | UID " + comp.getUid();
            if (obs.length() > 200) {
                obs = obs.substring(0, 200);
            }

            MovimentacaoEstoque mov = new MovimentacaoEstoque();
            mov.setComponente(comp);
            mov.setTipo(TipoMovimentacao.SAIDA);
            mov.setQuantidade(item.quantidadeRetirar());
            mov.setSaldoAnterior(saldoAnterior);
            mov.setSaldoResultante(saldoFinal);
            mov.setOrdemProducao(plano.ordemProducao());
            mov.setObservacao(obs);
            mov.setUsuarioResponsavel(usuarioResponsavel);
            movimentacaoRepository.save(mov);

            efetivados.add(item);
        }

        return new ResultadoBaixaKitting(
                plano.ordemProducao(),
                plano.partNumber(),
                plano.quantidadeAtendida(),
                efetivados
        );
    }

    /**
     * Registra devolução de carretel da linha SMT com leitura real no Raio-X e reconciliação
     * contra o consumo teórico da lista BOM. Divergências > 0,5% disparam alertaRefugo = true.
     */
    @Transactional
    public MovimentacaoEstoque registrarDevolucaoAuditoria(String uid,
                                                           String ordemProducao,
                                                           Integer consumoTeoricoBom,
                                                           Integer saldoRealRaioX,
                                                           String observacao,
                                                           String usuarioResponsavel) {
        if (uid == null || uid.isBlank()) {
            throw new IllegalArgumentException("Selecione ou informe o UID do carretel devolvido.");
        }
        if (ordemProducao == null || ordemProducao.isBlank()) {
            throw new IllegalArgumentException("Informe o número da Ordem de Produção (OP).");
        }
        if (consumoTeoricoBom == null || consumoTeoricoBom <= 0) {
            throw new IllegalArgumentException("O consumo teórico (BOM) deve ser maior que zero.");
        }
        if (saldoRealRaioX == null || saldoRealRaioX < 0) {
            throw new IllegalArgumentException("O saldo real aferido no Raio-X não pode ser negativo.");
        }

        String uidLimpo = uid.trim().toUpperCase();
        String opLimpa = ordemProducao.trim().toUpperCase();

        Componente comp = componenteRepository.findByUidIgnoreCase(uidLimpo)
                .orElseThrow(() -> new IllegalArgumentException("Carretel não encontrado para o UID " + uidLimpo + "."));

        int saldoAnterior = comp.getQuantidade() != null ? comp.getQuantidade() : 0;
        if (saldoRealRaioX > saldoAnterior) {
            throw new IllegalArgumentException(
                    "O saldo real no retorno (" + saldoRealRaioX
                    + " un.) não pode ser superior ao saldo anterior do carretel (" + saldoAnterior + " un.).");
        }

        int consumoReal = saldoAnterior - saldoRealRaioX;
        double divergencia = Math.round((Math.abs(consumoReal - consumoTeoricoBom) * 100.0 / consumoTeoricoBom) * 100.0) / 100.0;
        boolean alertaRefugo = divergencia > 0.5;

        comp.setQuantidade(saldoRealRaioX);
        if (saldoRealRaioX < saldoAnterior) {
            comp.setCarretelAberto(true);
        }
        componenteRepository.save(comp);

        String pctFormatado = String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.2f%%", divergencia);
        String obsBase = "Auditoria BOM " + opLimpa + " — Divergência " + pctFormatado
                + (alertaRefugo ? " [ALERTA FEEDER / REFUGO]" : " [CONFORME]");
        if (observacao != null && !observacao.isBlank()) {
            obsBase = obsBase + " | " + observacao.trim();
        }
        if (obsBase.length() > 200) {
            obsBase = obsBase.substring(0, 200);
        }

        MovimentacaoEstoque mov = new MovimentacaoEstoque();
        mov.setComponente(comp);
        mov.setTipo(TipoMovimentacao.CONFERENCIA);
        mov.setQuantidade(consumoReal);
        mov.setSaldoAnterior(saldoAnterior);
        mov.setSaldoResultante(saldoRealRaioX);
        mov.setOrdemProducao(opLimpa);
        mov.setConsumoTeoricoBom(consumoTeoricoBom);
        mov.setConsumoRealRaioX(consumoReal);
        mov.setPercentualDivergencia(divergencia);
        mov.setAlertaRefugo(alertaRefugo);
        mov.setObservacao(obsBase);
        mov.setUsuarioResponsavel(usuarioResponsavel);

        return movimentacaoRepository.save(mov);
    }

    /** Exclui o componente e seu histórico de movimentações para evitar erro de chave estrangeira. */
    @Transactional
    public boolean excluirComponente(Long id) {
        if (!componenteRepository.existsById(id)) {
            return false;
        }
        movimentacaoRepository.deleteByComponenteId(id);
        componenteRepository.deleteById(id);
        return true;
    }

    /** Gera arquivo CSV em UTF-8 com BOM e separador ";" compatível com Excel em português. */
    public byte[] gerarCsv(List<Componente> lista, boolean modoReposicao) {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        if (modoReposicao) {
            sb.append("UID;Código;Part Number;Nome;Categoria;Fabricante;Lote;Endereço;Condição;Qtd. Atual;Mínimo;Máximo;Sugestão de Compra\n");
        } else {
            sb.append("UID;Código;Part Number;Nome;Categoria;Fabricante;Lote;Endereço;Condição;Qtd. Atual;Mínimo;Máximo;Status\n");
        }

        for (Componente c : lista) {
            String endereco = (c.getEnderecoEstoque() != null && !c.getEnderecoEstoque().isBlank())
                    ? c.getEnderecoEstoque()
                    : c.getLocalizacao();

            sb.append(escaparCsv(c.getUid())).append(';')
              .append(escaparCsv(c.getCodigo())).append(';')
              .append(escaparCsv(c.getPartNumber())).append(';')
              .append(escaparCsv(c.getNome())).append(';')
              .append(escaparCsv(c.getCategoria().getDescricao())).append(';')
              .append(escaparCsv(c.getFabricante())).append(';')
              .append(escaparCsv(c.getLote())).append(';')
              .append(escaparCsv(endereco)).append(';')
              .append(escaparCsv(c.getStatusCarretel())).append(';')
              .append(c.getQuantidade()).append(';')
              .append(c.getEstoqueMinimo()).append(';')
              .append(c.getEstoqueMaximo()).append(';');

            if (modoReposicao) {
                sb.append(c.getQuantidadeSugeridaCompra());
            } else {
                sb.append(escaparCsv(c.getStatusEstoque()));
            }
            sb.append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String escaparCsv(String valor) {
        if (valor == null) return "";
        String limpo = valor.replace("\"", "\"\"");
        if (limpo.contains(";") || limpo.contains("\"") || limpo.contains("\n")) {
            return "\"" + limpo + "\"";
        }
        return limpo;
    }
}
