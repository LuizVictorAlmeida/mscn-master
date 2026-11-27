package br.com.mscn.componentes.controller;

import br.com.mscn.componentes.model.Componente;
import br.com.mscn.componentes.repository.ComponenteRepository;
import br.com.mscn.componentes.service.EstoqueService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

/**
 * Controlador da lista de reposição ("/reposicao"):
 * exibe componentes abaixo do estoque mínimo e exporta a lista de compras Turn-key em CSV.
 */
@Controller
@RequestMapping("/reposicao")
public class ReposicaoController {
    private final ComponenteRepository componenteRepository;
    private final EstoqueService estoqueService;

    public ReposicaoController(ComponenteRepository componenteRepository, EstoqueService estoqueService) {
        this.componenteRepository = componenteRepository;
        this.estoqueService = estoqueService;
    }

    @GetMapping
    public String listar(Model model) {
        List<Componente> criticos = componenteRepository.findCriticos();
        long totalSugeridoCompra = criticos.stream()
                .mapToLong(Componente::getQuantidadeSugeridaCompra)
                .sum();

        model.addAttribute("criticos", criticos);
        model.addAttribute("totalCriticos", criticos.size());
        model.addAttribute("totalSugeridoCompra", totalSugeridoCompra);
        model.addAttribute("paginaAtiva", "reposicao");
        return "reposicao/lista";
    }

    @GetMapping("/exportar")
    public ResponseEntity<byte[]> exportarCsv() {
        List<Componente> criticos = componenteRepository.findCriticos();
        byte[] csv = estoqueService.gerarCsv(criticos, true);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"lista-reposicao-mscn.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }
}
