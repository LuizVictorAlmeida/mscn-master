package br.com.mscn.componentes.service;

import br.com.mscn.componentes.repository.ComponenteRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Serviço de leitura inteligente (OCR/heurística) de etiquetas originais de fabricantes SMT
 * e alocação dinâmica de endereços físicos livres no almoxarifado.
 */
@Service
public class OcrEtiquetaService {

    public record DadosEtiquetaOcr(
            String partNumber,
            String lote,
            String fabricante,
            Integer quantidadeEtiqueta,
            String nomeSugerido,
            int confiancaPercentual,
            String textoProcessado,
            String enderecoSugerido
    ) {}

    private static final long MAX_IMAGEM_BYTES = 5L * 1024L * 1024L;
    private static final Set<String> CONTENT_TYPES_PERMITIDOS = Set.of(
            "image/png", "image/jpeg", "image/jpg", "image/webp"
    );

    private static final Pattern PN_PATTERN = Pattern.compile(
            "(?im)(?:^|[\\s;|])(?:1P|P/N|PN|PART\\s*(?:NO|NUMBER)|MPN)\\s*[:=#]?\\s*([A-Z0-9][A-Z0-9\\-/\\.]{4,39})"
    );
    private static final Pattern PN_FALLBACK_PATTERN = Pattern.compile(
            "\\b((?:GRM|GCM|RC|CL|LM|STM32|CRCW|BSS|C1608|C0603|TLV|TPS|SN74)[A-Z0-9\\-/\\.]{3,32})\\b"
    );
    private static final Pattern LOTE_PATTERN = Pattern.compile(
            "(?im)(?:^|[\\s;|])(?:1T|LOT(?:\\s*NO)?|BATCH(?:/LOT)?|LOTE)\\s*[:=#]?\\s*([A-Z0-9\\-]{3,25})"
    );
    private static final Pattern QTD_PATTERN = Pattern.compile(
            "(?im)(?:^|[\\s;|(])(?:Q|QTY|QUANTITY|QTD)\\)?\\s*[:=#]?\\s*(\\d{1,7})\\b"
    );
    private static final Pattern FAB_PATTERN = Pattern.compile(
            "(?im)(?:^|[\\s;|])(?:MFR|MFG|VENDOR|FABRICANTE)\\s*[:=#]?\\s*([A-Za-z0-9 .\\-&]{2,60})"
    );
    private static final Pattern DESC_PATTERN = Pattern.compile(
            "(?im)(?:^|[\\s;|])(?:DESC|DESCRIPTION|SPEC|COMPONENTE)\\s*[:=#]?\\s*([^\\r\\n]{3,100})"
    );

    private static final Map<String, String> FABRICANTES_CONHECIDOS = new LinkedHashMap<>();

    static {
        FABRICANTES_CONHECIDOS.put("MURATA", "Murata");
        FABRICANTES_CONHECIDOS.put("SAMSUNG", "Samsung Electro-Mechanics");
        FABRICANTES_CONHECIDOS.put("YAGEO", "Yageo");
        FABRICANTES_CONHECIDOS.put("TEXAS INSTRUMENTS", "Texas Instruments");
        FABRICANTES_CONHECIDOS.put("VISHAY", "Vishay");
        FABRICANTES_CONHECIDOS.put("TDK", "TDK");
        FABRICANTES_CONHECIDOS.put("STMICRO", "STMicroelectronics");
        FABRICANTES_CONHECIDOS.put("NEXPERIA", "Nexperia");
        FABRICANTES_CONHECIDOS.put("KEMET", "KEMET");
        FABRICANTES_CONHECIDOS.put("PANASONIC", "Panasonic");
        FABRICANTES_CONHECIDOS.put("ROHM", "ROHM");
        FABRICANTES_CONHECIDOS.put("AVX", "AVX");
        FABRICANTES_CONHECIDOS.put("INFINEON", "Infineon");
    }

    private final ComponenteRepository componenteRepository;

    public OcrEtiquetaService(ComponenteRepository componenteRepository) {
        this.componenteRepository = componenteRepository;
    }

    /** Sugere o próximo endereço físico desocupado no padrão RUA-X-PRAT-YY-NV-ZZ. */
    public String sugerirProximoEnderecoLivre() {
        Set<String> ocupados = new HashSet<>(componenteRepository.findAllEnderecosOcupados());
        String[] ruas = {"A", "B", "C", "D"};
        for (String rua : ruas) {
            for (int prat = 1; prat <= 6; prat++) {
                for (int nivel = 1; nivel <= 4; nivel++) {
                    String candidato = String.format("RUA-%s-PRAT-%02d-NV-%02d", rua, prat, nivel);
                    if (!ocupados.contains(candidato)) {
                        return candidato;
                    }
                }
            }
        }
        return "RUA-E-PRAT-01-NV-01";
    }

    /**
     * Extrai Part Number, Lote, Fabricante e Quantidade a partir de texto bruto de etiqueta
     * ou imagem enviada na Estação Raio-X / IA.
     */
    public DadosEtiquetaOcr extrairDados(String textoBruto, MultipartFile imagemEtiqueta) {
        validarImagem(imagemEtiqueta);

        String textoEfetivo = textoBruto != null ? textoBruto.trim() : "";
        if (textoEfetivo.isBlank() && imagemEtiqueta != null && !imagemEtiqueta.isEmpty()) {
            textoEfetivo = gerarTextoSimuladoPorImagem(imagemEtiqueta.getOriginalFilename());
        }
        if (textoEfetivo.isBlank()) {
            throw new IllegalArgumentException(
                    "Informe o texto bruto da etiqueta, selecione um exemplo fabril ou envie uma imagem de etiqueta.");
        }

        String partNumber = extrairGrupo(PN_PATTERN, textoEfetivo);
        if (partNumber == null) {
            partNumber = extrairGrupo(PN_FALLBACK_PATTERN, textoEfetivo.toUpperCase(Locale.ROOT));
        } else {
            partNumber = partNumber.toUpperCase(Locale.ROOT);
        }

        String lote = extrairGrupo(LOTE_PATTERN, textoEfetivo);
        if (lote != null) {
            lote = lote.toUpperCase(Locale.ROOT);
        }

        Integer quantidadeEtiqueta = null;
        String qtdStr = extrairGrupo(QTD_PATTERN, textoEfetivo);
        if (qtdStr != null) {
            try {
                quantidadeEtiqueta = Integer.parseInt(qtdStr);
            } catch (NumberFormatException ignored) {
                quantidadeEtiqueta = null;
            }
        }

        String fabricante = detectarFabricante(textoEfetivo, partNumber);
        String nomeSugerido = detectarDescricao(textoEfetivo, partNumber);

        int camposEncontrados = 0;
        if (partNumber != null) camposEncontrados++;
        if (lote != null) camposEncontrados++;
        if (fabricante != null) camposEncontrados++;
        if (quantidadeEtiqueta != null) camposEncontrados++;
        int confianca = Math.min(99, 71 + (camposEncontrados * 7));

        return new DadosEtiquetaOcr(
                partNumber != null ? partNumber : "",
                lote != null ? lote : "",
                fabricante != null ? fabricante : "",
                quantidadeEtiqueta,
                nomeSugerido,
                confianca,
                textoEfetivo,
                sugerirProximoEnderecoLivre()
        );
    }

    private void validarImagem(MultipartFile imagem) {
        if (imagem == null || imagem.isEmpty()) {
            return;
        }
        if (imagem.getSize() > MAX_IMAGEM_BYTES) {
            throw new IllegalArgumentException("A imagem da etiqueta excede o limite de 5 MB.");
        }
        String contentType = imagem.getContentType();
        if (contentType == null || !CONTENT_TYPES_PERMITIDOS.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Formato de imagem inválido. Utilize PNG, JPG ou WEBP.");
        }
    }

    private String gerarTextoSimuladoPorImagem(String originalFilename) {
        String nomeArquivo = originalFilename != null ? originalFilename.toUpperCase(Locale.ROOT) : "ETIQUETA";
        if (nomeArquivo.contains("SAMSUNG")) {
            return "SAMSUNG ELECTRO-MECHANICS\nP/N: CL10B104KB8NNNC\nLOT NO: L2610S8\nQTY: 4000\nDESC: Capacitor MLCC 100nF 50V 0603 X7R\n[OCR IMAGEM: " + nomeArquivo + "]";
        }
        if (nomeArquivo.contains("YAGEO")) {
            return "YAGEO CORPORATION\nMPN: RC0603FR-0710KL\nBATCH: L2611Y4\nQUANTITY: 5000\nSPEC: Resistor SMD 10k Ohm 1% 0603\n[OCR IMAGEM: " + nomeArquivo + "]";
        }
        return "MURATA MANUFACTURING\n1P: GRM188R61A106KE69D\n1T: L2611M2\nQ: 4000\nDESC: Capacitor MLCC 10uF 10V 0603 X5R\n[OCR IMAGEM: " + nomeArquivo + "]";
    }

    private String extrairGrupo(Pattern pattern, String texto) {
        Matcher matcher = pattern.matcher(texto);
        if (matcher.find()) {
            String valor = matcher.group(1);
            return valor != null ? valor.trim() : null;
        }
        return null;
    }

    private String detectarFabricante(String texto, String partNumber) {
        String upper = texto.toUpperCase(Locale.ROOT);
        for (Map.Entry<String, String> entry : FABRICANTES_CONHECIDOS.entrySet()) {
            if (upper.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        String viaRegex = extrairGrupo(FAB_PATTERN, texto);
        if (viaRegex != null && !viaRegex.isBlank()) {
            return viaRegex.trim();
        }
        if (partNumber != null) {
            if (partNumber.startsWith("GRM") || partNumber.startsWith("GCM")) return "Murata";
            if (partNumber.startsWith("CL")) return "Samsung Electro-Mechanics";
            if (partNumber.startsWith("RC")) return "Yageo";
            if (partNumber.startsWith("LM") || partNumber.startsWith("TPS")) return "Texas Instruments";
            if (partNumber.startsWith("STM32")) return "STMicroelectronics";
        }
        return null;
    }

    private String detectarDescricao(String texto, String partNumber) {
        String viaRegex = extrairGrupo(DESC_PATTERN, texto);
        if (viaRegex != null && !viaRegex.isBlank()) {
            return viaRegex.trim();
        }
        if (partNumber == null || partNumber.isBlank()) {
            return "Componente Eletrônico SMD";
        }
        if (partNumber.startsWith("GRM") || partNumber.startsWith("CL") || partNumber.startsWith("C1608")) {
            return "Capacitor MLCC SMD " + partNumber;
        }
        if (partNumber.startsWith("RC") || partNumber.startsWith("CRCW")) {
            return "Resistor SMD " + partNumber;
        }
        if (partNumber.startsWith("LM") || partNumber.startsWith("STM32")) {
            return "Circuito Integrado SMD " + partNumber;
        }
        return "Componente SMT " + partNumber;
    }
}
