package br.com.mscn.componentes.controller;

import br.com.mscn.componentes.model.TipoMovimentacao;
import br.com.mscn.componentes.model.Usuario;
import br.com.mscn.componentes.repository.ComponenteRepository;
import br.com.mscn.componentes.repository.MovimentacaoRepository;
import br.com.mscn.componentes.repository.UsuarioRepository;
import br.com.mscn.componentes.service.EstoqueService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/**
 * Controlador da tela de movimentações ("/movimentacoes"):
 * registra entradas/baixas e exibe o histórico recente com o usuário responsável.
 */
@Controller
@RequestMapping("/movimentacoes")
public class MovimentacaoController {
    private final ComponenteRepository componenteRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final EstoqueService estoqueService;

    public MovimentacaoController(ComponenteRepository componenteRepository,
                                  MovimentacaoRepository movimentacaoRepository,
                                  UsuarioRepository usuarioRepository,
                                  EstoqueService estoqueService) {
        this.componenteRepository = componenteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.estoqueService = estoqueService;
    }

    @GetMapping
    public String listar(@RequestParam(required = false) Long componenteId,
                         @RequestParam(required = false) String filtro,
                         @RequestParam(required = false) String aba,
                         Model model) {
        boolean somenteAlertas = "alertas".equalsIgnoreCase(filtro);
        var movimentacoes = somenteAlertas
                ? movimentacaoRepository.findTop20ByAlertaRefugoTrueOrderByDataHoraDesc()
                : movimentacaoRepository.findTop20ByOrderByDataHoraDesc();

        model.addAttribute("componentes", componenteRepository.findAllByOrderByNomeAsc());
        model.addAttribute("carreteisUid", componenteRepository.findAllByOrderByNomeAsc());
        model.addAttribute("movimentacoes", movimentacoes);
        model.addAttribute("tipos", new TipoMovimentacao[]{TipoMovimentacao.ENTRADA, TipoMovimentacao.SAIDA});
        model.addAttribute("componenteSelecionadoId", componenteId);
        model.addAttribute("filtro", somenteAlertas ? "alertas" : "todos");
        model.addAttribute("abaAtiva", "auditoria".equalsIgnoreCase(aba) ? "auditoria" : "padrao");
        model.addAttribute("totalAlertasRefugo", movimentacaoRepository.countByAlertaRefugoTrue());
        model.addAttribute("paginaAtiva", "movimentacoes");
        return "movimentacoes/lista";
    }

    @PostMapping("/devolucao-auditoria")
    public String registrarDevolucaoAuditoria(@RequestParam(required = false) String uid,
                                              @RequestParam(required = false) String ordemProducao,
                                              @RequestParam(required = false) Integer consumoTeoricoBom,
                                              @RequestParam(required = false) Integer saldoRealRaioX,
                                              @RequestParam(required = false) String observacao,
                                              Principal principal,
                                              RedirectAttributes redirect) {
        String responsavel = principal != null
                ? usuarioRepository.findByUsername(principal.getName())
                        .map(Usuario::getNome)
                        .orElse(principal.getName())
                : "Operador Linha SMT";

        try {
            var mov = estoqueService.registrarDevolucaoAuditoria(
                    uid, ordemProducao, consumoTeoricoBom, saldoRealRaioX, observacao, responsavel);

            String pct = String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.2f%%",
                    mov.getPercentualDivergencia() != null ? mov.getPercentualDivergencia() : 0.0);

            if (mov.isAlertaRefugo()) {
                redirect.addFlashAttribute("alertaCritico",
                        "ALERTA FEEDER / REFUGO (>0,5%): " + mov.getOrdemProducao()
                        + " — Carretel " + mov.getComponente().getUid()
                        + " apresentou divergência de " + pct
                        + " (Teórico BOM: " + mov.getConsumoTeoricoBom()
                        + " un. | Real Raio-X: " + mov.getConsumoRealRaioX()
                        + " un.). Saldo atualizado para " + mov.getSaldoResultante() + " un.");
            } else {
                redirect.addFlashAttribute("sucesso",
                        "Devolução e auditoria BOM registradas para " + mov.getComponente().getUid()
                        + " (" + mov.getOrdemProducao() + "): divergência de " + pct
                        + " dentro da tolerância (<= 0,5%). Saldo real: " + mov.getSaldoResultante() + " un.");
            }
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return "redirect:/movimentacoes?aba=auditoria";
    }

    @PostMapping("/registrar")
    public String registrar(@RequestParam(required = false) Long componenteId,
                            @RequestParam(required = false) TipoMovimentacao tipo,
                            @RequestParam(required = false) Integer quantidade,
                            @RequestParam(required = false) String observacao,
                            Principal principal,
                            RedirectAttributes redirect) {
        String responsavel = principal != null
                ? usuarioRepository.findByUsername(principal.getName())
                        .map(Usuario::getNome)
                        .orElse(principal.getName())
                : "Sistema";

        try {
            var mov = estoqueService.registrarMovimentacao(
                    componenteId, tipo, quantidade, observacao, responsavel);
            redirect.addFlashAttribute("sucesso",
                    mov.getTipo().getDescricao() + " de " + mov.getQuantidade()
                    + " un. registrada para " + mov.getComponente().getCodigo()
                    + " (saldo atual: " + mov.getSaldoResultante() + ").");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
            if (componenteId != null) {
                return "redirect:/movimentacoes?componenteId=" + componenteId;
            }
        }
        return "redirect:/movimentacoes";
    }
}
