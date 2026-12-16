package cl.duoc.teqgastos.rendiciones.repository;

import cl.duoc.teqgastos.rendiciones.entity.CatalogoOpcionJpaEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogoOpcionRepository extends JpaRepository<CatalogoOpcionJpaEntity, Integer> {
    List<CatalogoOpcionJpaEntity> findByActivoTrueOrderByOrdenAscIdAsc();
}
