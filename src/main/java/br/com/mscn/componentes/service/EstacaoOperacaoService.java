package br.com.mscn.componentes.service;

import br.com.mscn.componentes.model.CategoriaComponente;
import br.com.mscn.componentes.model.Componente;
import br.com.mscn.componentes.model.MovimentacaoEstoque;
import br.com.mscn.componentes.model.TipoMovimentacao;
import br.com.mscn.componentes.repository.ComponenteRepository;
import br.com.mscn.componentes.repository.MovimentacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.security.SecureRandom;
import java.time.LocalDateTime;

/**
 * Orquestra os dois fluxos operacionais da Estação Raio-X / IA:
 * Opção A (conferência/retorno de carretel já identificado por UID) e
 * Opção B (cadastro on-demand via leitura OCR com geração automática de UID e endereço).
 */
@Service
public class EstacaoOperacaoService {

    public record ResultadoConferenciaUid(
            Long componenteId,
            String uid,
            String partNumber,
            String nome,
            String fabricante,
            String lote,
            String enderecoEstoque,
            int saldoAnterior,
            int saldoNovo,
            int variacao,
            boolean carretelAberto
    ) {}

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String COD_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private final ComponenteRepository componenteRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final OcrEtiquetaService ocrEtiquetaService;

    public EstacaoOperacaoService(ComponenteRepository componenteRepository,
                                  MovimentacaoRepository movimentacaoRepository,
                                  OcrEtiquetaService ocrEtiquetaService) {
        this.componenteRepository = componenteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.ocrEtiquetaService = ocrEtiquetaService;
    }

    /**
     * Opção A: localiza carretel existente pelo UID, atualiza o saldo exato aferido no Raio-X,
     * marca carretelAberto=true em caso de redução e registra movimentação de conferência.
     */
    @Transactional
    public ResultadoConferenciaUid processarCarretelExistente(String uid,
                                                             Integer quantidadeRaioX,
                                                             String observacao,
                                                             String usuarioResponsavel) {
        if (uid == null || uid.isBlank()) {
            throw new IllegalArgumentException("Informe ou bipe o UID do carretel.");
        }
        if (quantidadeRaioX == null || quantidadeRaioX < 0) {
            throw new IllegalArgumentException("Informe uma contagem Raio-X válida (>= 0).");
        }

        String uidNormalizado = uid.trim().toUpperCase();
        Componente componente = componenteRepository.findByUidIgnoreCase(uidNormalizado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Nenhum carretel encontrado com o UID " + uidNormalizado + "."));

        int saldoAnterior = componente.getQuantidade() != null ? componente.getQuantidade() : 0;
        int variacao = quantidadeRaioX - saldoAnterior;

        componente.setQuantidade(quantidadeRaioX);
        if (quantidadeRaioX < saldoAnterior) {
            componente.setCarretelAberto(true);
        }

        Componente salvo = componenteRepository.save(componente);

        String sinal = variacao > 0 ? "+" : "";
        String obsBase = "Conferência Raio-X / Retorno de Linha — UID " + salvo.getUid()
                + " (variação: " + sinal + variacao + " un.)";
        if (observacao != null && !observacao.isBlank()) {
            obsBase = obsBase + " | " + observacao.trim();
        }
        if (obsBase.length() > 200) {
            obsBase = obsBase.substring(0, 200);
        }

        MovimentacaoEstoque mov = new MovimentacaoEstoque();
        mov.setComponente(salvo);
        mov.setTipo(TipoMovimentacao.CONFERENCIA);
        mov.setQuantidade(Math.abs(variacao));
        mov.setSaldoAnterior(saldoAnterior);
        mov.setSaldoResultante(quantidadeRaioX);
        mov.setObservacao(obsBase);
        mov.setUsuarioResponsavel(usuarioResponsavel);
        movimentacaoRepository.save(mov);

        return new ResultadoConferenciaUid(
                salvo.getId(),
                salvo.getUid(),
                salvo.getPartNumber(),
                salvo.getNome(),
                salvo.getFabricante(),
                salvo.getLote(),
                salvo.getEnderecoEstoque() != null ? salvo.getEnderecoEstoque() : salvo.getLocalizacao(),
                saldoAnterior,
                quantidadeRaioX,
                variacao,
                salvo.isCarretelAberto()
        );
    }

    /**
     * Opção B: cadastra novo carretel (Recebimento Novo ou Migração On-Demand de estoque legado),
     * gera UID único, sugere/aplica endereço físico e registra entrada auditável.
     */
    @Transactional
    public Componente cadastrarCarretelOnDemand(Integer quantidadeRaioX,
                                                String partNumber,
                                                String lote,
                                                String fabricante,
                                                String nome,
                                                CategoriaComponente categoria,
                                                String enderecoEstoque,
                                                String origemMigracao,
                                                boolean carretelAberto,
                                                String textoEtiquetaFallback,
                                                MultipartFile imagemEtiqueta,
                                                String usuarioResponsavel) {
        if (quantidadeRaioX == null || quantidadeRaioX < 0) {
            throw new IllegalArgumentException("Informe a contagem aferida no Raio-X (Passo 1) antes de cadastrar.");
        }

        String pnFinal = partNumber != null ? partNumber.trim().toUpperCase() : "";
        String loteFinal = lote != null ? lote.trim().toUpperCase() : "";
        String fabFinal = fabricante != null ? fabricante.trim() : "";
        String nomeFinal = nome != null ? nome.trim() : "";

        boolean precisaFallbackOcr = (pnFinal.isBlank() || loteFinal.isBlank() || fabFinal.isBlank())
                && ((textoEtiquetaFallback != null && !textoEtiquetaFallback.isBlank())
                || (imagemEtiqueta != null && !imagemEtiqueta.isEmpty()));

        if (precisaFallbackOcr) {
            OcrEtiquetaService.DadosEtiquetaOcr ocr = ocrEtiquetaService.extrairDados(textoEtiquetaFallback, imagemEtiqueta);
            if (pnFinal.isBlank()) pnFinal = ocr.partNumber();
            if (loteFinal.isBlank()) loteFinal = ocr.lote();
            if (fabFinal.isBlank()) fabFinal = ocr.fabricante();
            if (nomeFinal.isBlank()) nomeFinal = ocr.nomeSugerido();
        }

        if (pnFinal.isBlank() || loteFinal.isBlank() || fabFinal.isBlank()) {
            throw new IllegalArgumentException(
                    "Part Number, Lote e Fabricante são obrigatórios. Execute a leitura OCR ou preencha os campos.");
        }

        String origemFinal = "RECEBIMENTO_NOVO".equalsIgnoreCase(origemMigracao)
                ? "RECEBIMENTO_NOVO"
                : "MIGRACAO_ON_DEMAND";

        String enderecoFinal = (enderecoEstoque != null && !enderecoEstoque.isBlank())
                ? enderecoEstoque.trim().toUpperCase()
                : ocrEtiquetaService.sugerirProximoEnderecoLivre();

        if (nomeFinal.isBlank()) {
            nomeFinal = "Componente SMT " + pnFinal;
        }

        String uidUnico = gerarUidUnico();
        String codigoUnico = gerarCodigoUnico();

        int minSugerido = Math.max(100, quantidadeRaioX / 4);
        int maxSugerido = Math.max(Math.max(quantidadeRaioX, minSugerido), 5000);

        Componente novo = new Componente();
        novo.setUid(uidUnico);
        novo.setCodigo(codigoUnico);
        novo.setPartNumber(pnFinal);
        novo.setNome(nomeFinal);
        novo.setCategoria(categoria != null ? categoria : CategoriaComponente.SMD);
        novo.setFabricante(fabFinal);
        novo.setLote(loteFinal);
        novo.setDescricao("Carretel identificado na Estação Raio-X / IA (" + origemFinal + ")");
        novo.setLocalizacao(enderecoFinal);
        novo.setEnderecoEstoque(enderecoFinal);
        novo.setCarretelAberto(carretelAberto);
        novo.setOrigemMigracao(origemFinal);
        novo.setQuantidade(quantidadeRaioX);
        novo.setEstoqueMinimo(minSugerido);
        novo.setEstoqueMaximo(maxSugerido);
        novo.setDataEntrada(LocalDateTime.now());

        Componente salvo = componenteRepository.save(novo);

        String obs = "Cadastro Estação Raio-X/OCR (" + origemFinal + ") — UID " + salvo.getUid()
                + " | End.: " + enderecoFinal;
        if (obs.length() > 200) {
            obs = obs.substring(0, 200);
        }

        MovimentacaoEstoque mov = new MovimentacaoEstoque();
        mov.setComponente(salvo);
        mov.setTipo(TipoMovimentacao.ENTRADA);
        mov.setQuantidade(quantidadeRaioX);
        mov.setSaldoAnterior(0);
        mov.setSaldoResultante(quantidadeRaioX);
        mov.setObservacao(obs);
        mov.setUsuarioResponsavel(usuarioResponsavel);
        movimentacaoRepository.save(mov);

        return salvo;
    }

    private String gerarUidUnico() {
        for (int i = 0; i < 12; i++) {
            String candidato = Componente.gerarNovoUid();
            if (!componenteRepository.existsByUidIgnoreCase(candidato)) {
                return candidato;
            }
        }
        throw new IllegalStateException("Não foi possível gerar um UID único.");
    }

    private String gerarCodigoUnico() {
        for (int i = 0; i < 12; i++) {
            StringBuilder sb = new StringBuilder("SMT-");
            for (int j = 0; j < 5; j++) {
                sb.append(COD_CHARS.charAt(RANDOM.nextInt(COD_CHARS.length())));
            }
            String candidato = sb.toString();
            if (!componenteRepository.existsByCodigo(candidato)) {
                return candidato;
            }
        }
        throw new IllegalStateException("Não foi possível gerar um código interno único.");
    }
}
