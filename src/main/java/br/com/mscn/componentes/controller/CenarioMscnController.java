package br.com.mscn.componentes.controller;

import br.com.mscn.componentes.service.CenarioMscnService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Set;

/**
 * Controlador responsável por carregar ou limpar sob demanda o cenário de demonstração MSCN.
 */
@Controller
@RequestMapping("/cenario-mscn")
public class CenarioMscnController {

    private static final Set<String> ROTAS_PERMITIDAS = Set.of(
            "/", "/componentes", "/estacao-operacao", "/kitting", "/movimentacoes", "/reposicao"
    );

    private final CenarioMscnService cenarioMscnService;

    public CenarioMscnController(CenarioMscnService cenarioMscnService) {
        this.cenarioMscnService = cenarioMscnService;
    }

    @PostMapping("/carregar")
    public String carregar(@RequestParam(required = false) String origem, RedirectAttributes redirect) {
        CenarioMscnService.ResumoCenario resumo = cenarioMscnService.carregarCenarioMscn();
        redirect.addFlashAttribute("sucesso",
                "Cenário MSCN carregado: " + resumo.totalCarreteis() + " carretéis SMT, "
                + resumo.totalMovimentacoes() + " movimentações e "
                + resumo.totalAlertasRefugo() + " alerta crítico de auditoria (>0,5%).");
        return "redirect:" + resolverDestinoSeguro(origem);
    }

    @PostMapping("/limpar")
    public String limpar(@RequestParam(required = false) String origem, RedirectAttributes redirect) {
        cenarioMscnService.limparDadosOperacionais();
        redirect.addFlashAttribute("sucesso",
                "Base operacional limpa. Clique em \"Cenário MSCN\" quando desejar carregar os dados de demonstração.");
        return "redirect:" + resolverDestinoSeguro(origem);
    }

    private String resolverDestinoSeguro(String origem) {
        if (origem != null && ROTAS_PERMITIDAS.contains(origem.trim())) {
            return origem.trim();
        }
        return "/";
    }
}
