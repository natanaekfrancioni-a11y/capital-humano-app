package ar.edu.utn.frsf.isi.capitalhumano.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ar.edu.utn.frsf.isi.capitalhumano.dao.CuestionarioDao;
import ar.edu.utn.frsf.isi.capitalhumano.dao.EvaluacionDao;
import ar.edu.utn.frsf.isi.capitalhumano.dao.PuestoDao;
import ar.edu.utn.frsf.isi.capitalhumano.dao.RespuestaCuestionarioDao;
import ar.edu.utn.frsf.isi.capitalhumano.exception.BusinessException;
import ar.edu.utn.frsf.isi.capitalhumano.model.Competencia;
import ar.edu.utn.frsf.isi.capitalhumano.model.Cuestionario;
import ar.edu.utn.frsf.isi.capitalhumano.model.Evaluacion;
import ar.edu.utn.frsf.isi.capitalhumano.model.Factor;
import ar.edu.utn.frsf.isi.capitalhumano.model.OpcionRespuesta;
import ar.edu.utn.frsf.isi.capitalhumano.model.Puesto;
import ar.edu.utn.frsf.isi.capitalhumano.model.RespuestaCuestionario;
import ar.edu.utn.frsf.isi.capitalhumano.service.ReporteService.CandidatoEvaluadoDTO;
import ar.edu.utn.frsf.isi.capitalhumano.service.ReporteService.EvaluacionesPuestoDTO;
import ar.edu.utn.frsf.isi.capitalhumano.service.ReporteService.FilaOrdenMeritoDTO;
import ar.edu.utn.frsf.isi.capitalhumano.service.ReporteService.ItemComparativoDTO;
import ar.edu.utn.frsf.isi.capitalhumano.service.ReporteService.PuestoResumenDTO;
import ar.edu.utn.frsf.isi.capitalhumano.service.ReporteService.ReporteComparativoDTO;
import ar.edu.utn.frsf.isi.capitalhumano.service.ReporteService.ReporteOrdenMeritoDTO;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** CU027 (reporte comparativo) y CU028 (orden de mérito). */
@ExtendWith(MockitoExtension.class)
class ReporteServiceTest {

    @Mock
    private PuestoDao puestoDao;

    @Mock
    private CuestionarioDao cuestionarioDao;

    @Mock
    private EvaluacionDao evaluacionDao;

    @Mock
    private RespuestaCuestionarioDao respuestaDao;

    @InjectMocks
    private ReporteService service;

    // ------------------------------------------------------------------ datos de prueba

    private static final LocalDateTime EVALUACION_1 = LocalDateTime.of(2026, 11, 20, 9, 0, 0);
    private static final LocalDateTime EVALUACION_2 = LocalDateTime.of(2026, 11, 22, 15, 30, 0);

    private final Competencia gp = Datos.competencia(1L, "COMP-GP", "GESTION DE PROYECTOS");
    private final Competencia le = Datos.competencia(2L, "COMP-LE", "LEALTAD");
    private final Factor planificacion = Datos.factor(11L, gp, "FAC-GP-01", "PLANIFICACION", 1);
    private final Factor comunicacion = Datos.factor(21L, le, "FAC-LE-01", "COMUNICACION", 1);
    private final OpcionRespuesta escala = Datos.opcion(1L, "ESCALA", "NUNCA", "A VECES", "SIEMPRE");
    private final Puesto pm = Datos.puesto(1L, "PUE-PM-01", "PROJECT MANAGER TIC", "TECNOLOGIA DEL SUR S.A.");
    private final Map<Long, RespuestaCuestionario> respuestas = new HashMap<>();

    ReporteServiceTest() {
        Datos.exige(pm, le, "3");
        Datos.exige(pm, gp, "4");
    }

    /** Evaluación con dos preguntas por competencia. */
    private Evaluacion evaluacion(long id, int nro, LocalDateTime fecha) {
        Evaluacion ev = Datos.evaluacion(id, pm, nro, fecha);
        Datos.copia(Datos.pregunta(id * 1000 + 1, planificacion, escala, "PREGUNTA GP 1"), ev);
        Datos.copia(Datos.pregunta(id * 1000 + 2, planificacion, escala, "PREGUNTA GP 2"), ev);
        Datos.copia(Datos.pregunta(id * 1000 + 3, comunicacion, escala, "PREGUNTA LE 1"), ev);
        Datos.copia(Datos.pregunta(id * 1000 + 4, comunicacion, escala, "PREGUNTA LE 2"), ev);
        return ev;
    }

    /** Cuestionario con las ponderaciones obtenidas: dos de GESTION DE PROYECTOS y dos de LEALTAD. */
    private Cuestionario cuestionario(long id, String apellido, String estado, Evaluacion ev, String... ponderaciones) {
        Cuestionario q = Datos.cuestionarioDe(id, Datos.candidato(id, "CAND-00" + id, apellido, "NOMBRE " + apellido), ev, estado);
        for (int i = 0; i < ponderaciones.length; i++) {
            long pqId = id * 100 + i + 1;
            var pq = Datos.item(pqId, q, ev.getPreguntas().get(i), 1);
            respuestas.put(pqId, Datos.respuesta(pq, ponderaciones[i]));
        }
        return q;
    }

    /** Respuestas "guardadas": el DAO devuelve las que se cargaron al armar cada cuestionario. */
    private void respuestasGuardadas() {
        when(respuestaDao.findByPreguntaCuestionarioId(anyLong()))
                .thenAnswer(inv -> Optional.ofNullable(respuestas.get(inv.getArgument(0))));
    }

    /** EVA-001: SOSA y GUTIERREZ. EVA-002: un cuestionario en cada estado y BENITEZ. */
    private List<Evaluacion> evaluaciones() {
        Evaluacion eva1 = evaluacion(1L, 1, EVALUACION_1);
        // GESTION (10 + 1,5) / 2 = 5,75 ; LEALTAD (5 + 2,5) / 2 = 3,75 -> cumple los mínimos 4 y 3
        Cuestionario sosa = cuestionario(2L, "SOSA", "COMPLETO", eva1, "10", "1.5", "5", "2.5");
        sosa.setPuntajeTotal(new BigDecimal("4.75"));
        sosa.setFechaFin(EVALUACION_1.plusHours(2));
        // GESTION 5,25 ; LEALTAD 1,25.
        Cuestionario gutierrez = cuestionario(3L, "GUTIERREZ", "COMPLETO", eva1, "10", "0.5", "2.5", "0");
        gutierrez.setFechaFin(EVALUACION_1.plusHours(3));

        Evaluacion eva2 = evaluacion(2L, 2, EVALUACION_2);
        cuestionario(4L, "PEREZ", "EN_PROCESO", eva2);
        cuestionario(5L, "DIAZ", "ACTIVO", eva2);
        cuestionario(6L, "ROMERO", "SIN_CONTESTAR", eva2);
        cuestionario(7L, "ACOSTA", "INCOMPLETO", eva2);
        Cuestionario benitez = cuestionario(8L, "BENITEZ", "COMPLETO", eva2, "10", "2", "10", "2");
        benitez.setPuntajeTotal(new BigDecimal("6.00"));
        return List.of(eva1, eva2);
    }

    /** Cuestionarios de las dos evaluaciones. */
    private List<Cuestionario> todos() {
        return evaluaciones().stream().flatMap(ev -> ev.getCuestionarios().stream()).toList();
    }

    private Cuestionario sosa() {
        return evaluaciones().get(0).getCuestionarios().get(0);
    }

    private Cuestionario gutierrez() {
        return evaluaciones().get(0).getCuestionarios().get(1);
    }

    private static List<String> apellidos(List<FilaOrdenMeritoDTO> filas) {
        List<String> r = new ArrayList<>();
        filas.forEach(f -> r.add(f.apellido()));
        return r;
    }

    // ------------------------------------------------------------------ CU028

    @Test
    void buscarPuestos_filtraPorCodigoNombreYEmpresaYCuentaCandidatos() {
        Puesto arquitecto = Datos.puesto(2L, "PUE-SR-02", "ARQUITECTO DE SOFTWARE SR", "FINTECH LITORAL S.R.L.");
        when(puestoDao.findByActivoTrueOrderByNombreAsc()).thenReturn(List.of(arquitecto, pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(evaluaciones());

        List<PuestoResumenDTO> puestos = service.buscarPuestos(" pm ", "project", "sur");

        assertEquals(1, puestos.size());
        assertEquals("PUE-PM-01", puestos.get(0).codigo());
        assertEquals(7, puestos.get(0).candidatos());
        assertEquals(3, puestos.get(0).evaluacionesCompletas());
    }

    @Test
    void buscarPuestos_sinFiltros_devuelveTodosYCuentaCadaCandidatoUnaVez() {
        Puesto arquitecto = Datos.puesto(2L, "PUE-SR-02", "ARQUITECTO DE SOFTWARE SR", "FINTECH LITORAL S.R.L.");
        Evaluacion eva1 = evaluacion(1L, 1, EVALUACION_1);
        Cuestionario primero = cuestionario(2L, "SOSA", "COMPLETO", eva1, "10", "1.5", "5", "2.5");
        // Mismo candidato en otra evaluación.
        Evaluacion eva2 = evaluacion(2L, 2, EVALUACION_2);
        Datos.cuestionarioDe(9L, primero.getCandidato(), eva2, "ACTIVO");
        when(puestoDao.findByActivoTrueOrderByNombreAsc()).thenReturn(List.of(arquitecto, pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(2L)).thenReturn(List.of());
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(List.of(eva1, eva2));

        List<PuestoResumenDTO> puestos = service.buscarPuestos(null, null, null);

        assertEquals(2, puestos.size());
        assertEquals(0, puestos.get(0).candidatos());
        assertEquals(1, puestos.get(1).candidatos());
        assertEquals(1, puestos.get(1).evaluacionesCompletas());
    }

    @Test
    void listarEvaluaciones_devuelveLasEvaluacionesGeneradasEnElCU025() {
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(evaluaciones());

        EvaluacionesPuestoDTO evaluaciones = service.listarEvaluaciones(1L);

        assertEquals("PROJECT MANAGER TIC", evaluaciones.puestoNombre());
        assertEquals(7, evaluaciones.totalCandidatos());
        assertEquals(3, evaluaciones.totalCompletos());
        assertEquals(2, evaluaciones.evaluaciones().size());
        assertEquals("EVA-001", evaluaciones.evaluaciones().get(0).codigo());
        assertEquals(EVALUACION_1, evaluaciones.evaluaciones().get(0).fechaGeneracion());
        assertEquals(2, evaluaciones.evaluaciones().get(0).candidatos());
        assertEquals(2, evaluaciones.evaluaciones().get(0).completos());
        assertEquals("EVA-002", evaluaciones.evaluaciones().get(1).codigo());
        assertEquals(EVALUACION_2, evaluaciones.evaluaciones().get(1).fechaGeneracion());
        assertEquals(5, evaluaciones.evaluaciones().get(1).candidatos());
        assertEquals(1, evaluaciones.evaluaciones().get(1).completos());
    }

    @Test
    void listarEvaluaciones_dosEvaluacionesGeneradasEnElMismoSegundo_noSeMezclan() {
        Evaluacion eva1 = evaluacion(1L, 1, EVALUACION_1);
        cuestionario(2L, "SOSA", "ACTIVO", eva1);
        Evaluacion eva2 = evaluacion(2L, 2, EVALUACION_1);
        cuestionario(3L, "GUTIERREZ", "ACTIVO", eva2);
        cuestionario(4L, "PEREZ", "ACTIVO", eva2);
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(List.of(eva1, eva2));

        EvaluacionesPuestoDTO evaluaciones = service.listarEvaluaciones(1L);

        assertEquals(2, evaluaciones.evaluaciones().size());
        assertEquals(1, evaluaciones.evaluaciones().get(0).candidatos());
        assertEquals("EVA-002", evaluaciones.evaluaciones().get(1).codigo());
        assertEquals(2, evaluaciones.evaluaciones().get(1).candidatos());
    }

    @Test
    void listarEvaluaciones_puestoSinEvaluacionesOInexistente_informa() {
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(List.of());

        assertEquals("El puesto PROJECT MANAGER TIC no posee evaluaciones registradas. No es posible emitir el orden de mérito.",
                assertThrows(BusinessException.class, () -> service.listarEvaluaciones(1L)).getMessage());
        assertEquals("Puesto no encontrado",
                assertThrows(BusinessException.class, () -> service.listarEvaluaciones(5L)).getMessage());
        assertEquals("Debe seleccionar un puesto",
                assertThrows(BusinessException.class, () -> service.listarEvaluaciones(null)).getMessage());
    }

    @Test
    void ordenDeMerito_todasLasEvaluaciones_separaQuienesAlcanzanLosMinimos() {
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(evaluaciones());
        respuestasGuardadas();

        ReporteOrdenMeritoDTO reporte = service.emitirOrdenDeMerito(1L, (String) null, "  MARIANA GOMEZ ");

        assertEquals("TODAS", reporte.evaluacion());
        assertEquals("MARIANA GOMEZ", reporte.emitidoPor());
        assertNotNull(reporte.fechaEmision());
        assertEquals(List.of("BENITEZ", "SOSA"), apellidos(reporte.ordenMerito()));
        assertEquals(1, reporte.ordenMerito().get(0).posicion());
        assertEquals(2, reporte.ordenMerito().get(1).posicion());
        assertEquals(new BigDecimal("4.75"), reporte.ordenMerito().get(1).puntaje());
        // GUTIERREZ completó pero no llegó al mínimo de LEALTAD; su puntaje se calcula: (5,25 + 1,25) / 2.
        assertEquals(List.of("GUTIERREZ"), apellidos(reporte.noAlcanzanMinimo()));
        assertEquals(new BigDecimal("3.25"), reporte.noAlcanzanMinimo().get(0).puntaje());
        // El resto, agrupado por estado: En proceso, Activo, Incompleto, Sin contestar.
        assertEquals(List.of("PEREZ", "DIAZ", "ACOSTA", "ROMERO"), apellidos(reporte.restantes()));
        assertEquals("GESTION DE PROYECTOS", reporte.competencias().get(0).nombre());
        assertEquals(new BigDecimal("3"), reporte.competencias().get(1).ponderacionMinima());
    }

    @Test
    void ordenDeMerito_unaEvaluacion_soloIncluyeSusCuestionarios() {
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(evaluaciones());
        respuestasGuardadas();

        ReporteOrdenMeritoDTO reporte = service.emitirOrdenDeMerito(1L, " eva-001 ", " ");

        assertEquals("EVA-001", reporte.evaluacion());
        assertEquals("-", reporte.emitidoPor());
        assertEquals(List.of("SOSA"), apellidos(reporte.ordenMerito()));
        assertEquals(List.of("GUTIERREZ"), apellidos(reporte.noAlcanzanMinimo()));
        assertTrue(reporte.restantes().isEmpty());
    }

    @Test
    void ordenDeMerito_variasEvaluaciones_juntaSusCuestionariosSinRepetir() {
        // Tercera evaluación: un solo candidato completo, generado después de las otras dos.
        List<Evaluacion> lista = new ArrayList<>(evaluaciones());
        Evaluacion eva3 = evaluacion(3L, 3, EVALUACION_2.plusDays(3));
        cuestionario(10L, "MEDINA", "COMPLETO", eva3, "10", "10", "10", "10");
        lista.add(eva3);
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(lista);
        respuestasGuardadas();

        ReporteOrdenMeritoDTO reporte = service.emitirOrdenDeMerito(1L, " eva-003 , EVA-001,,eva-003", "X");

        assertEquals("EVA-003,EVA-001", reporte.evaluacion());
        assertEquals(List.of("MEDINA", "SOSA"), apellidos(reporte.ordenMerito()));
        assertEquals(List.of("GUTIERREZ"), apellidos(reporte.noAlcanzanMinimo()));
        assertTrue(reporte.restantes().isEmpty());
    }

    @Test
    void ordenDeMerito_todasLasEvaluacionesMarcadasUnaPorUna_seInformaComoTodas() {
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(evaluaciones());
        respuestasGuardadas();

        ReporteOrdenMeritoDTO reporte = service.emitirOrdenDeMerito(1L, List.of("EVA-002", " eva-001"), "X");

        assertEquals("TODAS", reporte.evaluacion());
        assertEquals(List.of("BENITEZ", "SOSA"), apellidos(reporte.ordenMerito()));
        assertEquals(4, reporte.restantes().size());
    }

    @Test
    void ordenDeMerito_listaSinCodigosOConUnoInexistente_informa() {
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(evaluaciones());

        assertEquals("Debe seleccionar al menos una evaluación.",
                assertThrows(BusinessException.class, () -> service.emitirOrdenDeMerito(1L, " , ,", "X")).getMessage());
        assertEquals("La evaluación EVA-009 no existe para el puesto seleccionado",
                assertThrows(BusinessException.class, () -> service.emitirOrdenDeMerito(1L, "EVA-001,EVA-009", "X")).getMessage());
    }

    @Test
    void ordenDeMerito_completoSinRespuestas_quedaConPuntajeCeroYNoAlcanzaLosMinimos() {
        Evaluacion ev = evaluacion(1L, 1, EVALUACION_1);
        cuestionario(9L, "VACIO", "COMPLETO", ev);
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(List.of(ev));

        ReporteOrdenMeritoDTO reporte = service.emitirOrdenDeMerito(1L, "TODAS", null);

        assertTrue(reporte.ordenMerito().isEmpty());
        assertEquals(new BigDecimal("0.00"), reporte.noAlcanzanMinimo().get(0).puntaje());
        verifyNoInteractions(respuestaDao);
    }

    /** Solo se controlan las competencias de la evaluación. */
    @Test
    void ordenDeMerito_competenciaAgregadaAlPuestoDespuesDeLaEvaluacion_noSeExige() {
        List<Evaluacion> evaluaciones = evaluaciones();
        Datos.exige(pm, Datos.competencia(3L, "COMP-AR", "ARQUITECTURA DE SOFTWARE"), "5");
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(evaluaciones);
        respuestasGuardadas();

        ReporteOrdenMeritoDTO reporte = service.emitirOrdenDeMerito(1L, "EVA-001", null);

        assertEquals(List.of("SOSA"), apellidos(reporte.ordenMerito()));
    }

    @Test
    void ordenDeMerito_evaluacionInexistenteOPuestoSinEvaluaciones_informa() {
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(evaluacionDao.findByPuestoIdOrderByNroEvaluacionAsc(1L)).thenReturn(evaluaciones()).thenReturn(List.of());

        assertEquals("La evaluación EVA-009 no existe para el puesto seleccionado",
                assertThrows(BusinessException.class, () -> service.emitirOrdenDeMerito(1L, "EVA-009", "X")).getMessage());
        assertTrue(assertThrows(BusinessException.class, () -> service.emitirOrdenDeMerito(1L, (String) null, "X"))
                .getMessage().contains("no posee evaluaciones registradas"));
    }

    // ------------------------------------------------------------------ CU027

    @Test
    void listarCandidatosEvaluados_soloCompletosOrdenadosPorApellido() {
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(cuestionarioDao.findByPuestoIdOrderByIdAsc(1L)).thenReturn(todos());

        List<CandidatoEvaluadoDTO> evaluados = service.listarCandidatosEvaluados(1L);

        assertEquals(3, evaluados.size());
        assertEquals("BENITEZ", evaluados.get(0).apellido());
        assertEquals("GUTIERREZ", evaluados.get(1).apellido());
        assertEquals("SOSA", evaluados.get(2).apellido());
        assertEquals(2L, evaluados.get(2).cuestionarioId());
        assertEquals(EVALUACION_1.plusHours(2), evaluados.get(2).fechaFin());
    }

    @Test
    void listarCandidatosEvaluados_sinCompletos_informa() {
        when(puestoDao.findById(1L)).thenReturn(Optional.of(pm));
        when(cuestionarioDao.findByPuestoIdOrderByIdAsc(1L))
                .thenReturn(List.of(cuestionario(4L, "PEREZ", "EN_PROCESO", evaluacion(2L, 2, EVALUACION_2))));

        BusinessException e = assertThrows(BusinessException.class, () -> service.listarCandidatosEvaluados(1L));

        assertEquals("No existen candidatos con cuestionarios completos para el puesto: PROJECT MANAGER TIC.", e.getMessage());
    }

    @Test
    void reporteComparativo_requeridoVsObtenidoPorCompetencia() {
        when(cuestionarioDao.findById(2L)).thenReturn(Optional.of(sosa()));
        respuestasGuardadas();

        ReporteComparativoDTO reporte = service.generarReporteComparativo(2L);

        assertEquals("SOSA", reporte.apellido());
        assertEquals("PUE-PM-01", reporte.puestoCodigo());
        assertEquals(new BigDecimal("4.75"), reporte.puntajeTotal());
        ItemComparativoDTO gestion = reporte.competencias().get(0);
        assertEquals("GESTION DE PROYECTOS", gestion.competencia());
        assertEquals(new BigDecimal("4.00"), gestion.requerido());
        assertEquals(new BigDecimal("5.75"), gestion.obtenido());
        assertEquals(new BigDecimal("1.75"), gestion.diferencia());
        assertTrue(gestion.cumple());
        assertEquals(new BigDecimal("0.75"), reporte.competencias().get(1).diferencia());
    }

    @Test
    void reporteComparativo_sinPuntajeGuardado_loCalculaYMarcaLoQueNoCumple() {
        when(cuestionarioDao.findById(3L)).thenReturn(Optional.of(gutierrez()));
        respuestasGuardadas();

        ReporteComparativoDTO reporte = service.generarReporteComparativo(3L);

        assertEquals(new BigDecimal("3.25"), reporte.puntajeTotal());
        ItemComparativoDTO lealtad = reporte.competencias().get(1);
        assertEquals("LEALTAD", lealtad.competencia());
        assertEquals(new BigDecimal("1.25"), lealtad.obtenido());
        assertEquals(new BigDecimal("-1.75"), lealtad.diferencia());
        assertFalse(lealtad.cumple());
    }

    @Test
    void reporteComparativo_competenciaSinRespuestas_obtieneCero() {
        when(cuestionarioDao.findById(2L))
                .thenReturn(Optional.of(cuestionario(2L, "SOSA", "COMPLETO", evaluacion(1L, 1, EVALUACION_1), "10", "10")));
        respuestasGuardadas();

        ReporteComparativoDTO reporte = service.generarReporteComparativo(2L);

        assertEquals(new BigDecimal("0.00"), reporte.competencias().get(1).obtenido());
        assertFalse(reporte.competencias().get(1).cumple());
        assertEquals(new BigDecimal("10.00"), reporte.puntajeTotal(), "promedio de las competencias evaluadas");
    }

    @Test
    void reporteComparativo_cuestionarioInexistenteONoCompleto_informa() {
        when(cuestionarioDao.findById(4L))
                .thenReturn(Optional.of(cuestionario(4L, "PEREZ", "EN_PROCESO", evaluacion(2L, 2, EVALUACION_2))));

        assertEquals("El candidato no tiene un cuestionario completo para el puesto",
                assertThrows(BusinessException.class, () -> service.generarReporteComparativo(4L)).getMessage());
        assertEquals("Cuestionario no encontrado",
                assertThrows(BusinessException.class, () -> service.generarReporteComparativo(99L)).getMessage());
    }

    @Test
    void puntajesPorCompetencia_promedioDeFactoresDividido2() {
        Cuestionario q = evaluaciones().get(0).getCuestionarios().get(0);
        respuestasGuardadas();

        Map<Long, BigDecimal> puntajes = service.puntajesPorCompetencia(q);

        assertEquals(new BigDecimal("5.75"), puntajes.get(1L));
        assertEquals(new BigDecimal("3.75"), puntajes.get(2L));
    }
}
