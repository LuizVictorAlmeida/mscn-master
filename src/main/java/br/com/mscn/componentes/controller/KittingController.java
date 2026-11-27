package br.com.mscn.componentes.controller;

import br.com.mscn.componentes.model.Usuario;
import br.com.mscn.componentes.repository.UsuarioRepository;
import br.com.mscn.componentes.service.EstoqueService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/**
 * Controlador do Kitting Inteligente ("/kitting"):
 * gera planos de separação para Ordens de Produção (OP) priorizando carretéis fracionados
 * (menor saldo) e FIFO por data de entrada, e efetiva a baixa para a linha SMT.
 */
@Controller
@RequestMapping("/kitting")
public class KittingController {

    private final EstoqueService estoqueService;
    private final UsuarioRepository usuarioRepository;

    public KittingController(EstoqueService estoqueService, UsuarioRepository usuarioRepository) {
        this.estoqueService = estoqueService;
        this.usuarioRepository = usuarioRepository;
    }

    @GetMapping
    public String index(@RequestParam(required = false) String partNumber,
                        @RequestParam(required = false) String ordemProducao,
                        @RequestParam(required = false) Integer quantidade,
                        Model model) {
        model.addAttribute("paginaAtiva", "kitting");
        model.addAttribute("partNumbers", estoqueService.listarPartNumbersDisponiveis());
        model.addAttribute("partNumberSelecionado", partNumber != null ? partNumber.trim().toUpperCase() : "");
        model.addAttribute("ordemProducao", ordemProducao != null ? ordemProducao.trim().toUpperCase() : "");
        model.addAttribute("quantidade", quantidade);

        if (partNumber != null && !partNumber.isBlank() && quantidade != null) {
            String opEfetiva = (ordemProducao != null && !ordemProducao.isBlank())
                    ? ordemProducao
                    : "OP-SIMULACAO";
            try {
                EstoqueService.PlanoKitting plano = estoqueService.simularPlanoKitting(
                        partNumber, opEfetiva, quantidade);
                model.addAttribute("plano", plano);
            } catch (IllegalArgumentException ex) {
                model.addAttribute("erro", ex.getMessage());
            }
        }
        return "kitting/index";
    }

    @PostMapping("/confirmar")
    public String confirmar(@RequestParam(required = false) String partNumber,
                            @RequestParam(required = false) String ordemProducao,
                            @RequestParam(required = false) Integer quantidade,
                            Principal principal,
                            RedirectAttributes redirect) {
        String responsavel = principal != null
                ? usuarioRepository.findByUsername(principal.getName())
                        .map(Usuario::getNome)
                        .orElse(principal.getName())
                : "Operador Kitting";

        try {
            EstoqueService.ResultadoBaixaKitting resultado = estoqueService.confirmarBaixaKitting(
                    partNumber, ordemProducao, quantidade, responsavel);

            redirect.addFlashAttribute("resultadoBaixa", resultado);
            redirect.addFlashAttribute("sucesso",
                    "Baixa confirmada para " + resultado.ordemProducao()
                    + ": " + resultado.totalRetirado() + " un. de " + resultado.partNumber()
                    + " separadas em " + resultado.itensRetirados().size() + " carretel(éis).");
            return "redirect:/kitting";
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
            if (partNumber != null && !partNumber.isBlank()) {
                redirect.addAttribute("partNumber", partNumber);
            }
            if (ordemProducao != null && !ordemProducao.isBlank()) {
                redirect.addAttribute("ordemProducao", ordemProducao);
            }
            if (quantidade != null) {
                redirect.addAttribute("quantidade", quantidade);
            }
            return "redirect:/kitting";
        }
    }
}
