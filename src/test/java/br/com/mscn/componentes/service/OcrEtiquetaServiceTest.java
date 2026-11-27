package br.com.mscn.componentes.service;

import br.com.mscn.componentes.model.Componente;
import br.com.mscn.componentes.repository.ComponenteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OcrEtiquetaServiceTest {

    @Mock
    private ComponenteRepository componenteRepository;

    private OcrEtiquetaService service;

    @BeforeEach
    void setUp() {
        service = new OcrEtiquetaService(componenteRepository);
    }

    @Test
    void deveExtrairDadosEtiquetaMurata() {
        when(componenteRepository.findAllEnderecosOcupados()).thenReturn(List.of());
        String raw = """
                MURATA MANUFACTURING CO., LTD.
                1P: GRM188R61A106KE69D
                1T: L2611M2
                Q: 4000
                DESC: Capacitor MLCC 10uF 10V 0603 X5R
                """;

        OcrEtiquetaService.DadosEtiquetaOcr dados = service.extrairDados(raw, null);

        assertEquals("GRM188R61A106KE69D", dados.partNumber());
        assertEquals("L2611M2", dados.lote());
        assertEquals("Murata", dados.fabricante());
        assertEquals(4000, dados.quantidadeEtiqueta());
        assertEquals("RUA-A-PRAT-01-NV-01", dados.enderecoSugerido());
        assertTrue(dados.confiancaPercentual() >= 90);
    }

    @Test
    void deveExtrairDadosEtiquetaSamsung() {
        when(componenteRepository.findAllEnderecosOcupados()).thenReturn(List.of("RUA-A-PRAT-01-NV-01"));
        String raw = """
                SAMSUNG ELECTRO-MECHANICS
                P/N: CL10B104KB8NNNC
                LOT NO: L2610S8
                QTY: 4000
                """;

        OcrEtiquetaService.DadosEtiquetaOcr dados = service.extrairDados(raw, null);

        assertEquals("CL10B104KB8NNNC", dados.partNumber());
        assertEquals("L2610S8", dados.lote());
        assertEquals("Samsung Electro-Mechanics", dados.fabricante());
        assertEquals(4000, dados.quantidadeEtiqueta());
        assertEquals("RUA-A-PRAT-01-NV-02", dados.enderecoSugerido());
    }

    @Test
    void deveExtrairDadosEtiquetaYageo() {
        when(componenteRepository.findAllEnderecosOcupados()).thenReturn(List.of());
        String raw = """
                YAGEO CORPORATION
                MPN: RC0603FR-0710KL
                BATCH: L2611Y4
                QUANTITY: 5000
                """;

        OcrEtiquetaService.DadosEtiquetaOcr dados = service.extrairDados(raw, null);

        assertEquals("RC0603FR-0710KL", dados.partNumber());
        assertEquals("L2611Y4", dados.lote());
        assertEquals("Yageo", dados.fabricante());
        assertEquals(5000, dados.quantidadeEtiqueta());
    }

    @Test
    void devePularEnderecosOcupadosAoSugerirEnderecoLivre() {
        when(componenteRepository.findAllEnderecosOcupados()).thenReturn(List.of(
                "RUA-A-PRAT-01-NV-01",
                "RUA-A-PRAT-01-NV-02",
                "RUA-A-PRAT-01-NV-03",
                "RUA-A-PRAT-01-NV-04"
        ));

        String endereco = service.sugerirProximoEnderecoLivre();
        assertEquals("RUA-A-PRAT-02-NV-01", endereco);
    }

    @Test
    void deveGerarUidNoPadraoMscnSeisCaracteresAlfanumericos() {
        String uid = Componente.gerarNovoUid();
        assertNotNull(uid);
        assertTrue(uid.matches("^MSCN-[A-Z0-9]{6}$"), "UID inválido: " + uid);
    }
}
