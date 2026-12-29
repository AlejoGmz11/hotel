package ar.posada.listing;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface PropertyRepository extends JpaRepository<Property, Long> {

    List<Property> findByHostIdOrderByIdDesc(Long hostId);

    /** Buscar siempre por dueño: lo ajeno se comporta como si no existiera. */
    Optional<Property> findByIdAndHostId(Long id, Long hostId);
}
