package br.com.mscn.componentes.controller;

import br.com.mscn.componentes.model.CategoriaComponente;
import br.com.mscn.componentes.model.Componente;
import br.com.mscn.componentes.repository.ComponenteRepository;
import br.com.mscn.componentes.service.EstoqueService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Controlador do catálogo de componentes: listagem com filtros, exportação CSV,
 * cadastro, edição e exclusão de itens.
 */
@Controller
@RequestMapping("/componentes")
public class ComponenteController {
    private final ComponenteRepository repository;
    private final EstoqueService estoqueService;

    public ComponenteController(ComponenteRepository repository, EstoqueService estoqueService) {
        this.repository = repository;
        this.estoqueService = estoqueService;
    }

    @GetMapping
    public String listar(@RequestParam(required = false) String busca,
                         @RequestParam(required = false, defaultValue = "todos") String status,
                         @RequestParam(required = false) CategoriaComponente categoria,
                         Model model) {
        List<Componente> componentes = estoqueService.buscarComponentes(busca, categoria, status);

        model.addAttribute("componentes", componentes);
        model.addAttribute("resumo", estoqueService.calcularResumo());
        model.addAttribute("categorias", CategoriaComponente.values());
        model.addAttribute("busca", busca != null ? busca : "");
        model.addAttribute("status", status);
        model.addAttribute("categoriaSelecionada", categoria);
        model.addAttribute("paginaAtiva", "componentes");
        return "componentes/lista";
    }

    @GetMapping("/exportar")
    public ResponseEntity<byte[]> exportarCsv(@RequestParam(required = false) String busca,
                                              @RequestParam(required = false, defaultValue = "todos") String status,
                                              @RequestParam(required = false) CategoriaComponente categoria) {
        List<Componente> componentes = estoqueService.buscarComponentes(busca, categoria, status);
        byte[] csv = estoqueService.gerarCsv(componentes, false);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"componentes-mscn.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        model.addAttribute("componente", new Componente());
        model.addAttribute("categorias", CategoriaComponente.values());
        model.addAttribute("titulo", "Novo componente");
        model.addAttribute("paginaAtiva", "componentes");
        return "componentes/formulario";
    }

    @PostMapping("/salvar")
    public String salvar(@Valid @ModelAttribute Componente componente, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        String codigoNormalizado = componente.getCodigo() != null ? componente.getCodigo().trim().toUpperCase() : "";
        componente.setCodigo(codigoNormalizado);

        if (componente.getPartNumber() != null) {
            componente.setPartNumber(componente.getPartNumber().trim().toUpperCase());
        }
        if (componente.getLote() != null) {
            componente.setLote(componente.getLote().trim().toUpperCase());
        }
        if (componente.getEnderecoEstoque() != null) {
            componente.setEnderecoEstoque(componente.getEnderecoEstoque().trim().toUpperCase());
        }
        if ((componente.getLocalizacao() == null || componente.getLocalizacao().isBlank())
                && componente.getEnderecoEstoque() != null && !componente.getEnderecoEstoque().isBlank()) {
            componente.setLocalizacao(componente.getEnderecoEstoque());
        }

        if (componente.getId() != null) {
            repository.findById(componente.getId()).ifPresent(existente -> {
                if (componente.getUid() == null || componente.getUid().isBlank()) {
                    componente.setUid(existente.getUid());
                }
                if (componente.getDataEntrada() == null) {
                    componente.setDataEntrada(existente.getDataEntrada());
                }
            });
        }

        if (componente.getUid() != null && !componente.getUid().isBlank()) {
            String uidNormalizado = componente.getUid().trim().toUpperCase();
            componente.setUid(uidNormalizado);
            boolean uidDuplicado = componente.getId() == null
                    ? repository.existsByUidIgnoreCase(uidNormalizado)
                    : repository.existsByUidIgnoreCaseAndIdNot(uidNormalizado, componente.getId());
            if (uidDuplicado) {
                result.rejectValue("uid", "uid.duplicado", "Este UID já está vinculado a outro carretel.");
            }
        }

        if (componente.getEstoqueMinimo() != null && componente.getEstoqueMaximo() != null
                && componente.getEstoqueMinimo() > componente.getEstoqueMaximo()) {
            result.rejectValue("estoqueMinimo", "faixa.invalida", "O mínimo não pode ser maior que o máximo.");
        }

        boolean codigoDuplicado = componente.getId() == null
                ? repository.existsByCodigo(codigoNormalizado)
                : repository.existsByCodigoAndIdNot(codigoNormalizado, componente.getId());
        if (codigoDuplicado) {
            result.rejectValue("codigo", "codigo.duplicado", "Este código já está cadastrado.");
        }

        if (result.hasErrors()) {
            model.addAttribute("categorias", CategoriaComponente.values());
            model.addAttribute("titulo", componente.getId() == null ? "Novo componente" : "Editar componente");
            model.addAttribute("paginaAtiva", "componentes");
            return "componentes/formulario";
        }

        repository.save(componente);
        redirect.addFlashAttribute("sucesso", "Componente salvo com sucesso.");
        return "redirect:/componentes";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(componente -> {
            model.addAttribute("componente", componente);
            model.addAttribute("categorias", CategoriaComponente.values());
            model.addAttribute("titulo", "Editar componente");
            model.addAttribute("paginaAtiva", "componentes");
            return "componentes/formulario";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Componente não encontrado.");
            return "redirect:/componentes";
        });
    }

    @PostMapping("/excluir/{id}")
    public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
        if (estoqueService.excluirComponente(id)) {
            redirect.addFlashAttribute("sucesso", "Componente excluído do catálogo.");
        } else {
            redirect.addFlashAttribute("erro", "Componente não encontrado para exclusão.");
        }
        return "redirect:/componentes";
    }
}
