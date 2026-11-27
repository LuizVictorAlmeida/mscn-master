package br.com.mscn.componentes.controller;

import br.com.mscn.componentes.model.CategoriaComponente;
import br.com.mscn.componentes.model.Componente;
import br.com.mscn.componentes.model.Usuario;
import br.com.mscn.componentes.repository.ComponenteRepository;
import br.com.mscn.componentes.repository.UsuarioRepository;
import br.com.mscn.componentes.service.EstacaoOperacaoService;
import br.com.mscn.componentes.service.OcrEtiquetaService;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Controlador da Estação de Validação Raio-X & OCR On-Demand ("/estacao-operacao").
 * Simula o posto operacional de bancada para conferência por UID e migração on-demand.
 */
@Controller
@RequestMapping("/estacao-operacao")
public class EstacaoController {

    private final ComponenteRepository componenteRepository;
    private final UsuarioRepository usuarioRepository;
    private final OcrEtiquetaService ocrEtiquetaService;
    private final EstacaoOperacaoService estacaoOperacaoService;

    public EstacaoController(ComponenteRepository componenteRepository,
                             UsuarioRepository usuarioRepository,
                             OcrEtiquetaService ocrEtiquetaService,
                             EstacaoOperacaoService estacaoOperacaoService) {
        this.componenteRepository = componenteRepository;
        this.usuarioRepository = usuarioRepository;
        this.ocrEtiquetaService = ocrEtiquetaService;
        this.estacaoOperacaoService = estacaoOperacaoService;
    }

    @GetMapping
    public String operacao(Model model) {
        model.addAttribute("paginaAtiva", "estacao");
        model.addAttribute("enderecoSugerido", ocrEtiquetaService.sugerirProximoEnderecoLivre());
        model.addAttribute("categorias", CategoriaComponente.values());
        model.addAttribute("carreteisRecentes", componenteRepository.findTop10ByOrderByUltimaAtualizacaoDesc());
        model.addAttribute("totalCarreteis", componenteRepository.count());
        model.addAttribute("totalFracionados", componenteRepository.countByCarretelAbertoTrue());
        model.addAttribute("totalMigradosOnDemand", componenteRepository.countByOrigemMigracao("MIGRACAO_ON_DEMAND"));
        return "estacao/operacao";
    }

    @GetMapping("/buscar-uid")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> buscarUid(@RequestParam String uid) {
        String uidLimpo = uid != null ? uid.trim().toUpperCase() : "";
        if (uidLimpo.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "encontrado", false,
                    "erro", "Informe um UID para consulta."
            ));
        }

        return componenteRepository.findByUidIgnoreCase(uidLimpo)
                .map(c -> {
                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("encontrado", true);
                    body.put("id", c.getId());
                    body.put("uid", c.getUid());
                    body.put("codigo", c.getCodigo());
                    body.put("partNumber", c.getPartNumber() != null ? c.getPartNumber() : "—");
                    body.put("nome", c.getNome());
                    body.put("fabricante", c.getFabricante() != null ? c.getFabricante() : "—");
                    body.put("lote", c.getLote() != null ? c.getLote() : "—");
                    body.put("enderecoEstoque", c.getEnderecoEstoque() != null ? c.getEnderecoEstoque() : c.getLocalizacao());
                    body.put("quantidadeAtual", c.getQuantidade() != null ? c.getQuantidade() : 0);
                    body.put("carretelAberto", c.isCarretelAberto());
                    body.put("statusCarretel", c.getStatusCarretel());
                    return ResponseEntity.ok(body);
                })
                .orElseGet(() -> ResponseEntity.status(404).body(Map.of(
                        "encontrado", false,
                        "erro", "UID " + uidLimpo + " não localizado no catálogo."
                )));
    }

    @PostMapping("/ocr-parse")
    @ResponseBody
    public ResponseEntity<?> parseOcr(@RequestParam(required = false) String textoEtiqueta,
                                      @RequestParam(required = false) MultipartFile imagemEtiqueta) {
        try {
            return ResponseEntity.ok(ocrEtiquetaService.extrairDados(textoEtiqueta, imagemEtiqueta));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("erro", ex.getMessage()));
        }
    }

    @PostMapping("/atualizar-uid")
    public String atualizarPorUid(@RequestParam(required = false) String uid,
                                  @RequestParam(required = false) Integer quantidadeRaioX,
                                  @RequestParam(required = false) String observacao,
                                  Principal principal,
                                  RedirectAttributes redirect) {
        try {
            EstacaoOperacaoService.ResultadoConferenciaUid resultado =
                    estacaoOperacaoService.processarCarretelExistente(
                            uid, quantidadeRaioX, observacao, resolverUsuario(principal));

            componenteRepository.findById(resultado.componenteId())
                    .ifPresent(comp -> redirect.addFlashAttribute("componenteEtiqueta", comp));
            redirect.addFlashAttribute("resultadoRetorno", resultado);
            redirect.addFlashAttribute("sucesso",
                    "Conferência Raio-X concluída para " + resultado.uid()
                    + ": saldo atualizado de " + resultado.saldoAnterior()
                    + " para " + resultado.saldoNovo() + " un.");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return "redirect:/estacao-operacao";
    }

    @PostMapping("/cadastrar-on-demand")
    public String cadastrarOnDemand(@RequestParam(required = false) Integer quantidadeRaioX,
                                    @RequestParam(required = false) String partNumber,
                                    @RequestParam(required = false) String lote,
                                    @RequestParam(required = false) String fabricante,
                                    @RequestParam(required = false) String nome,
                                    @RequestParam(required = false) CategoriaComponente categoria,
                                    @RequestParam(required = false) String enderecoEstoque,
                                    @RequestParam(required = false) String origemMigracao,
                                    @RequestParam(defaultValue = "false") boolean carretelAberto,
                                    @RequestParam(required = false) String textoEtiqueta,
                                    @RequestParam(required = false) MultipartFile imagemEtiqueta,
                                    Principal principal,
                                    RedirectAttributes redirect) {
        try {
            Componente salvo = estacaoOperacaoService.cadastrarCarretelOnDemand(
                    quantidadeRaioX, partNumber, lote, fabricante, nome, categoria,
                    enderecoEstoque, origemMigracao, carretelAberto,
                    textoEtiqueta, imagemEtiqueta, resolverUsuario(principal));

            redirect.addFlashAttribute("componenteEtiqueta", salvo);
            redirect.addFlashAttribute("abrirModalEtiqueta", true);
            redirect.addFlashAttribute("sucesso",
                    "Carretel cadastrado com UID " + salvo.getUid()
                    + " no endereço " + salvo.getEnderecoEstoque()
                    + " (" + salvo.getQuantidade() + " un.). Etiqueta DataMatrix 2D pronta para impressão.");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return "redirect:/estacao-operacao";
    }

    private String resolverUsuario(Principal principal) {
        if (principal == null) {
            return "Operador Estação";
        }
        return usuarioRepository.findByUsername(principal.getName())
                .map(Usuario::getNome)
                .orElse(principal.getName());
    }
}
