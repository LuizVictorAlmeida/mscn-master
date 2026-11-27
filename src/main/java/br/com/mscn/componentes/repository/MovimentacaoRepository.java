package br.com.mscn.componentes.repository;

import br.com.mscn.componentes.model.MovimentacaoEstoque;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/**
 * Repositório Spring Data JPA para histórico de movimentações.
 * Usa @EntityGraph para carregar o componente vinculado na mesma consulta.
 */
public interface MovimentacaoRepository extends JpaRepository<MovimentacaoEstoque, Long> {
    @EntityGraph(attributePaths = "componente")
    List<MovimentacaoEstoque> findTop20ByOrderByDataHoraDesc();

    @EntityGraph(attributePaths = "componente")
    List<MovimentacaoEstoque> findTop8ByOrderByDataHoraDesc();

    @EntityGraph(attributePaths = "componente")
    List<MovimentacaoEstoque> findTop10ByOrdemProducaoIsNotNullOrderByDataHoraDesc();

    @EntityGraph(attributePaths = "componente")
    List<MovimentacaoEstoque> findTop20ByAlertaRefugoTrueOrderByDataHoraDesc();

    long countByAlertaRefugoTrue();

    long countByOrdemProducaoIsNotNull();

    void deleteByComponenteId(Long componenteId);
}
