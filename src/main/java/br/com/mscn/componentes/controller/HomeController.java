package br.com.mscn.componentes.controller;

import br.com.mscn.componentes.repository.ComponenteRepository;
import br.com.mscn.componentes.repository.MovimentacaoRepository;
import br.com.mscn.componentes.service.EstoqueService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controlador da página inicial ("/"), exibindo o painel operacional (Visão Geral).
 */
@Controller
public class HomeController {
    private final EstoqueService estoqueService;
    private final ComponenteRepository componenteRepository;
    private final MovimentacaoRepository movimentacaoRepository;

    public HomeController(EstoqueService estoqueService,
                          ComponenteRepository componenteRepository,
                          MovimentacaoRepository movimentacaoRepository) {
        this.estoqueService = estoqueService;
        this.componenteRepository = componenteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
    }

    @GetMapping("/")
    public String inicio(Model model) {
        long totalComponentes = componenteRepository.count();
        long totalCarreteisUid = componenteRepository.countRastreadosUid();
        long totalMigradosOnDemand = componenteRepository.countByOrigemMigracao("MIGRACAO_ON_DEMAND");
        double taxaMigracaoPercentual = totalComponentes == 0
                ? 0.0
                : Math.round((totalCarreteisUid * 1000.0) / totalComponentes) / 10.0;

        model.addAttribute("resumo", estoqueService.calcularResumo());
        model.addAttribute("totalCarreteisUid", totalCarreteisUid);
        model.addAttribute("totalComponentes", totalComponentes);
        model.addAttribute("totalMigradosOnDemand", totalMigradosOnDemand);
        model.addAttribute("taxaMigracaoPercentual", taxaMigracaoPercentual);
        model.addAttribute("carreteisFracionadosAtivos", componenteRepository.countFracionadosAtivos());
        model.addAttribute("alertasDivergencia", movimentacaoRepository.countByAlertaRefugoTrue());
        model.addAttribute("ultimasAuditorias", movimentacaoRepository.findTop10ByOrdemProducaoIsNotNullOrderByDataHoraDesc());
        model.addAttribute("criticos", componenteRepository.findCriticos().stream().limit(6).toList());
        model.addAttribute("ultimasMovimentacoes", movimentacaoRepository.findTop8ByOrderByDataHoraDesc());
        model.addAttribute("paginaAtiva", "dashboard");
        return "dashboard";
    }
}
