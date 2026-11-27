package br.com.mscn.componentes.service;

import br.com.mscn.componentes.model.Componente;
import br.com.mscn.componentes.model.MovimentacaoEstoque;
import br.com.mscn.componentes.repository.ComponenteRepository;
import br.com.mscn.componentes.repository.MovimentacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CenarioMscnServiceTest {

    @Mock
    private ComponenteRepository componenteRepository;

    @Mock
    private MovimentacaoRepository movimentacaoRepository;

    private CenarioMscnService service;

    @BeforeEach
    void setUp() {
        service = new CenarioMscnService(componenteRepository, movimentacaoRepository);
    }

    @Test
    void deveLimparMovimentacoesAntesDeComponentesParaEvitarViolacaoDeFk() {
        service.limparDadosOperacionais();

        InOrder order = inOrder(movimentacaoRepository, componenteRepository);
        order.verify(movimentacaoRepository).deleteAllInBatch();
        order.verify(componenteRepository).deleteAllInBatch();
    }

    @Test
    void deveCarregarCenarioMscnCom13CarreteisE5Movimentacoes() {
        when(componenteRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<Componente> lista = inv.getArgument(0);
            assertEquals(13, lista.size());
            return lista;
        });
        when(movimentacaoRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<MovimentacaoEstoque> movs = inv.getArgument(0);
            assertEquals(5, movs.size());
            long alertas = movs.stream().filter(MovimentacaoEstoque::isAlertaRefugo).count();
            assertEquals(1, alertas);
            return movs;
        });

        CenarioMscnService.ResumoCenario resumo = service.carregarCenarioMscn();

        assertEquals(13, resumo.totalCarreteis());
        assertEquals(5, resumo.totalMovimentacoes());
        assertEquals(1, resumo.totalAlertasRefugo());
    }
}
