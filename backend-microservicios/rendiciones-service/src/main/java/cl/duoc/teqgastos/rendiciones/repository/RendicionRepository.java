package cl.duoc.teqgastos.rendiciones.repository;

import cl.duoc.teqgastos.rendiciones.entity.RendicionJpaEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RendicionRepository extends JpaRepository<RendicionJpaEntity, Integer> {
    List<RendicionJpaEntity> findAllByOrderByFechaCreacionDesc();
}
