package ar.edu.utn.frsf.isi.capitalhumano.dao;

import ar.edu.utn.frsf.isi.capitalhumano.model.Evaluacion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface EvaluacionDao extends JpaRepository<Evaluacion, Long> {
    /** Evaluaciones del puesto ordenadas por número. */
    List<Evaluacion> findByPuestoIdOrderByNroEvaluacionAsc(Long puestoId);

    /** Última evaluación del puesto. */
    Optional<Evaluacion> findFirstByPuestoIdOrderByNroEvaluacionDesc(Long puestoId);
}
