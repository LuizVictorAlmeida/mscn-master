package br.com.mscn.componentes.repository;

import br.com.mscn.componentes.model.CategoriaComponente;
import br.com.mscn.componentes.model.Componente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para consultas e persistência da tabela "componentes".
 */
public interface ComponenteRepository extends JpaRepository<Componente, Long> {
    List<Componente> findByNomeContainingIgnoreCaseOrCodigoContainingIgnoreCase(String nome, String codigo);
    List<Componente> findAllByOrderByNomeAsc();
    List<Componente> findTop10ByOrderByUltimaAtualizacaoDesc();
    Optional<Componente> findByUidIgnoreCase(String uid);
    boolean existsByCodigo(String codigo);
    boolean existsByCodigoAndIdNot(String codigo, Long id);
    boolean existsByUidIgnoreCase(String uid);
    boolean existsByUidIgnoreCaseAndIdNot(String uid, Long id);
    long countByCarretelAbertoTrue();
    long countByOrigemMigracao(String origemMigracao);

    @Query("SELECT DISTINCT UPPER(c.enderecoEstoque) FROM Componente c WHERE c.enderecoEstoque IS NOT NULL AND c.enderecoEstoque <> ''")
    List<String> findAllEnderecosOcupados();

    @Query("SELECT DISTINCT c.partNumber FROM Componente c WHERE c.partNumber IS NOT NULL AND c.partNumber <> '' AND c.quantidade > 0 ORDER BY c.partNumber ASC")
    List<String> findPartNumbersDisponiveis();

    List<Componente> findByPartNumberIgnoreCaseAndQuantidadeGreaterThan(String partNumber, Integer quantidade);

    @Query("SELECT COUNT(c) FROM Componente c WHERE c.uid IS NOT NULL AND c.uid <> ''")
    long countRastreadosUid();

    @Query("SELECT COUNT(c) FROM Componente c WHERE c.carretelAberto = true AND c.quantidade > 0")
    long countFracionadosAtivos();

    /** Busca por UID, Part Number, lote, código, nome, fabricante ou endereço físico, com filtro opcional de categoria. */
    @Query("""
            SELECT c FROM Componente c
            WHERE (:busca IS NULL OR :busca = ''
                   OR LOWER(COALESCE(c.uid, '')) LIKE LOWER(CONCAT('%', :busca, '%'))
                   OR LOWER(COALESCE(c.partNumber, '')) LIKE LOWER(CONCAT('%', :busca, '%'))
                   OR LOWER(COALESCE(c.lote, '')) LIKE LOWER(CONCAT('%', :busca, '%'))
                   OR LOWER(COALESCE(c.enderecoEstoque, '')) LIKE LOWER(CONCAT('%', :busca, '%'))
                   OR LOWER(c.codigo) LIKE LOWER(CONCAT('%', :busca, '%'))
                   OR LOWER(c.nome) LIKE LOWER(CONCAT('%', :busca, '%'))
                   OR LOWER(COALESCE(c.fabricante, '')) LIKE LOWER(CONCAT('%', :busca, '%'))
                   OR LOWER(c.localizacao) LIKE LOWER(CONCAT('%', :busca, '%')))
              AND (:categoria IS NULL OR c.categoria = :categoria)
            ORDER BY c.dataEntrada ASC, c.codigo ASC
            """)
    List<Componente> buscarComFiltros(@Param("busca") String busca,
                                      @Param("categoria") CategoriaComponente categoria);

    /** Lista apenas componentes abaixo do estoque mínimo, ordenados pelo maior déficit. */
    @Query("""
            SELECT c FROM Componente c
            WHERE c.quantidade < c.estoqueMinimo
            ORDER BY (c.estoqueMinimo - c.quantidade) DESC, c.nome ASC
            """)
    List<Componente> findCriticos();
}
