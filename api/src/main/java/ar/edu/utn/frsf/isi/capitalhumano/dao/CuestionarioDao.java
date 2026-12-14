package ar.edu.utn.frsf.isi.capitalhumano.dao;

import ar.edu.utn.frsf.isi.capitalhumano.model.Cuestionario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface CuestionarioDao extends JpaRepository<Cuestionario, Long> {
    List<Cuestionario> findByCandidatoIdAndEstadoIn(Long candidatoId, List<String> estados);
    Optional<Cuestionario> findFirstByCandidatoIdAndEstadoInOrderByIdDesc(Long candidatoId, List<String> estados);

    /** Cuestionarios de todas las evaluaciones del puesto. */
    @Query("select c from Cuestionario c where c.evaluacion.puesto.id = :puestoId order by c.id")
    List<Cuestionario> findByPuestoIdOrderByIdAsc(@Param("puestoId") Long puestoId);

    /** Indica si el puesto tiene cuestionarios. */
    @Query("select count(c) > 0 from Cuestionario c where c.evaluacion.puesto.id = :puestoId")
    boolean existsByPuestoId(@Param("puestoId") Long puestoId);
}
