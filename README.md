# Capit@l Humano — Sistema de Gestión de Evaluaciones de Perfiles

Trabajo Práctico Integrador de **Diseño de Sistemas de Información** y **Desarrollo de Software** — **UTN FRSF (2026)**.
URL repositorio GitHub: https://github.com/natanaekfrancioni-a11y/capital-humano-app

## Alcance y Funcionalidades Implementadas

* **Autenticación (CU001):** ingreso como consultor (usuario y contraseña) o para realizar un cuestionario (documento y clave).
* **Catálogo y Estructura:** gestión de puestos/funciones, competencias, factores, preguntas con opciones ponderadas y opciones de respuesta; importación de candidatos desde CSV.
* **Evaluación y Cuestionario:** asistente de evaluación con claves de ingreso y exportación a Excel (.xls); cuestionario por bloques con cronómetro, control de tiempo máximo, vencimiento y cantidad de accesos.
* **Reportes:** **Orden de mérito** por puesto y evaluación (cumple mínimos por competencia, no alcanza mínimos y no completados) y **Reporte comparativo** (tabla y gráfico), ambos imprimibles. **Exportar resultados** (CU007): archivo CSV con el resultado de cada candidato evaluado en una función, competencia por competencia.
* **Generar pregunta con IA (CU033):** propone una pregunta nueva para un factor usando la API de Gemini.

## Estructura del Repositorio

* `/api`: Backend en Java con Spring Boot (API REST, lógica de negocio y persistencia).
* `/frontend`: Aplicación web en Next.js.
* `/bd`: Scripts SQL de estructura (`schema.sql`) y datos iniciales (`seed.sql`).
* `/docs`: Documentación y diagramas UML (Clases, Entidad-Relación, Secuencia, Despliegue).

## Requisitos Previos

* **Java** 21 (el `pom.xml` fija `java.version` 21)
* **Maven** 3.8+ (o el que trae IntelliJ). El proyecto no incluye `mvnw`, así que hace falta tener `mvn` instalado.
* **Node.js** 20.9 o superior y **npm** (lo exige Next.js 16)
* **PostgreSQL** 16 o superior, con el usuario `postgres` (el que crea el instalador oficial)

## Ejecución Local

### 1. Base de Datos (`/bd`)

Creá la base y ejecutá los scripts en orden (desde la raíz del repositorio; adaptá usuario y host si corresponde):

```bash
psql -h localhost -U postgres -c "CREATE DATABASE capital_humano;"
psql -h localhost -U postgres -d capital_humano -f bd/schema.sql
psql -h localhost -U postgres -d capital_humano -f bd/seed.sql
```

Cada comando pide la contraseña del usuario `postgres`. Si `psql` no se encuentra, usá la ruta completa de la instalación (por ejemplo `/Library/PostgreSQL/16/bin/psql` en macOS o `"C:\Program Files\PostgreSQL\16\bin\psql.exe"` en Windows), o creá la base desde pgAdmin y ejecutá los dos archivos con su Query Tool.

`schema.sql` borra y vuelve a crear todas las tablas, así que sirve también para reiniciar los datos de prueba.

### 2. Backend (`/api`)

Copiá `api/src/main/resources/application.properties.example` como `application.properties` y poné tu contraseña de PostgreSQL. Después:

```bash
cd api
mvn spring-boot:run
```

(o ejecutá `CapitalHumanoApplication` desde IntelliJ). La API queda en `http://localhost:8080`.

Para usar **Generar con IA** (CU033) hace falta además una clave de Gemini: ver la sección de abajo.

Para correr las pruebas unitarias y ver la cobertura, ver [Pruebas unitarias y cobertura](#pruebas-unitarias-y-cobertura).

### 3. Frontend (`/frontend`)

```bash
cd frontend
npm install
npm run dev
```

La aplicación queda en `http://localhost:3000`. Si la API corre en otra dirección, creá `frontend/.env.local` con `NEXT_PUBLIC_API_URL=http://host:puerto`.

El backend tiene que estar levantado antes de usar la aplicación. El frontend solo acepta pedidos desde `http://localhost:3000` (CORS), así que no lo cambies de puerto.

### Problemas comunes

| Mensaje o síntoma | Causa y solución |
|---|---|
| `FATAL: role "postgres" does not exist` | El backend se conectó a otro PostgreSQL (por ejemplo uno instalado con Homebrew, que crea el usuario con tu nombre de usuario y no `postgres`). Usá el PostgreSQL del instalador oficial o cambiá `spring.datasource.username` por tu usuario. |
| `Connection refused` en el puerto 5432 | PostgreSQL no está corriendo. Arrancalo desde los servicios del sistema (Windows), con `sudo launchctl kickstart system/postgresql-16` (macOS, instalador oficial; cambiá el número por tu versión) o con `brew services start postgresql@16` (Homebrew). |
| Hay dos PostgreSQL instalados y anda uno u otro según el día | Los dos usan el puerto 5432 y gana el que arranca primero. Dejá prendido solo el que tiene la base `capital_humano`; por ejemplo, `brew services stop postgresql@16` apaga el de Homebrew y evita que arranque solo. |
| `FATAL: database "capital_humano" does not exist` | Falta el paso 1 (crear la base y correr los scripts). |
| `password authentication failed for user "postgres"` | La contraseña de `application.properties` no es la de tu PostgreSQL. |
| `Schema-validation: missing table ...` al arrancar el backend | La base es de una versión anterior: volvé a correr `schema.sql` y `seed.sql` (borran y recrean los datos de prueba). |
| `Port 8080 was already in use` | Ya hay un backend corriendo: cerralo (Ctrl+C en su terminal) antes de volver a arrancarlo. |
| La pantalla dice que no se pudo conectar con el backend | El backend no está levantado o no terminó de arrancar: esperá a que diga `Started CapitalHumanoApplication`. |
| **Generar con IA** muestra "Falta configurar la clave de la API de Gemini" | Es opcional: agregá `gemini.api.key` (ver [Generar preguntas con IA](#generar-preguntas-con-ia-cu033)). El resto del sistema funciona sin ella. |

## Datos de prueba (seed)

| Para | Datos |
|---|---|
| Ingresar como consultor | Usuario `CONSULTOR1` (o `NFRANCIONI`), cualquier contraseña: la validación contra el LDAP está simulada |
| Realizar un cuestionario | DNI `35111222`, clave `A8K3M9P2` (cuestionario activo de PEREZ para PROJECT MANAGER TIC) |
| Orden de mérito y reporte comparativo | Puesto `PUE-PM-01`, evaluación `EVA-001`: SOSA cumple los mínimos (4,75), GUTIERREZ no alcanza el de LEALTAD (3,25), PEREZ está activo |
| Importar candidatos | `bd/candidatos-prueba.csv` (3 nuevos, 2 actualizados, 1 eliminado) y `bd/candidatos-con-error.csv` (error en la fila 2) |

Las preguntas son las del enunciado más algunas de Arquitectura de Software: 3 por factor, así cada cuestionario sortea 2 distintas. Cada pregunta tiene una opción de respuesta que le corresponde: verdadero o falso, una escala de valoración, una de frecuencia o frases propias de la pregunta, como en el ejemplo de LEALTAD del enunciado.

## Generar preguntas con IA (CU033)

El botón **Generar con IA** del alta de pregunta usa la API de Google Gemini. El backend le envía la competencia, el factor, las preguntas que ya tiene ese factor y las opciones de respuesta cargadas, y la IA propone el nombre, el texto, la descripción, la opción de respuesta y las ponderaciones. No se guarda nada hasta que el consultor revisa los datos y presiona **Aceptar**.

1. Sacá una clave gratuita en [Google AI Studio](https://aistudio.google.com/apikey) con **Create API key**. No actives la facturación: así queda en el plan gratuito.
2. Agregá esta línea a tu `api/src/main/resources/application.properties` (ese archivo no se sube al repositorio):

   ```properties
   gemini.api.key=TU_CLAVE
   ```

3. Reiniciá el backend.

Por defecto se usa el modelo `gemini-3.5-flash-lite`, que en el plan gratuito permite más consultas por día. Para usar otro, agregá `gemini.model=nombre-del-modelo`. Sin clave, o si el servicio falla, la pantalla muestra el mensaje del flujo 4.A ("Ocurrió un error al comunicarse con el servicio de IA...") y debajo la causa: clave inválida, límite de consultas alcanzado, modelo inexistente o sin conexión. En el plan gratuito Google puede usar los pedidos para mejorar sus productos; el sistema solo envía datos del catálogo, nunca datos de candidatos.

## Pantallas del Frontend

| Ruta | Caso de uso |
|---|---|
| `/` | CU001 Autenticar usuario |
| `/inicio` | Menú principal del consultor |
| `/candidatos/importar` | CU006 Importar candidatos |
| `/puestos` | CU008 Gestionar puestos (CU009 alta, CU010 modificar, CU011 baja) |
| `/competencias` | CU012 Gestión de competencias (CU013, CU014, CU015) |
| `/factores` | CU016 Gestión de factores (CU017, CU018, CU019) |
| `/preguntas` | CU020 Gestionar preguntas (CU021, CU022, CU023 y CU033 desde el alta) |
| `/opciones-respuesta` | CU024 Gestionar opciones de respuesta (CU029, CU030, CU031) |
| `/evaluar` | CU025 Evaluar a candidatos |
| `/cuestionario` | CU026 Completar cuestionario (el candidato entra por `/`) |
| `/reportes/comparativo` | CU027 Emitir reporte comparativo |
| `/reportes/orden-merito` | CU028 Emitir orden de mérito |
| `/reportes/exportar` | CU007 Exportar resultados |

## Endpoints por Caso de Uso

Los errores de negocio responden `400` con `{ "error": "...", "detalles": ["..."] }`.

| CU | Método y ruta |
|---|---|
| CU001 | `POST /api/auth/consultor` `{ username, password }` |
| CU001 | `POST /api/auth/candidato` `{ tipoDocumento, nroDocumento, clave }` |
| CU006 | `POST /api/candidatos/importar` `{ nombreArchivo, contenido }` (texto del CSV) |
| CU007 | `GET /api/exportacion/puestos?nombre=&empresa=&desde=&hasta=` (al menos un filtro; fechas `aaaa-mm-dd`) |
| CU007 | `GET /api/exportacion/puestos/{puestoId}/candidatos?desde=&hasta=` |
| CU007 | `GET /api/exportacion/puestos/{puestoId}/csv?desde=&hasta=` (devuelve `{ nombreArchivo, contenido, filas }`; la pantalla guarda el archivo) |
| CU008 | `GET /api/catalogo/puestos?codigo=&nombre=&empresa=` |
| CU009 | `POST /api/catalogo/puestos` |
| CU010 | `PUT /api/catalogo/puestos/{id}` |
| CU011 | `GET /api/catalogo/puestos/{id}/en-uso` y `DELETE /api/catalogo/puestos/{id}?usuario=` |
| CU012 | `GET /api/catalogo/competencias?nombre=` |
| CU013 | `POST /api/catalogo/competencias` |
| CU014 | `PUT /api/catalogo/competencias/{id}` |
| CU015 | `GET /api/catalogo/competencias/{id}/en-uso` y `DELETE /api/catalogo/competencias/{id}?usuario=` |
| CU016 | `GET /api/catalogo/factores?competenciaId=&nombre=` |
| CU017 | `POST /api/catalogo/factores` |
| CU018 | `PUT /api/catalogo/factores/{id}` |
| CU019 | `DELETE /api/catalogo/factores/{id}?usuario=` |
| CU020 | `GET /api/catalogo/preguntas?competenciaId=&factorId=&nombre=` |
| CU021 | `POST /api/catalogo/preguntas` (el código se genera si no se envía) |
| CU022 | `PUT /api/catalogo/preguntas/{id}` |
| CU023 | `DELETE /api/catalogo/preguntas/{id}?usuario=` |
| CU033 | `POST /api/catalogo/preguntas/generar-ia` `{ competenciaId, factorId }` (no guarda: devuelve los datos para el alta) |
| CU024 | `GET /api/catalogo/opciones-respuesta?nombre=` |
| CU029 | `POST /api/catalogo/opciones-respuesta` |
| CU030 | `PUT /api/catalogo/opciones-respuesta/{id}` (cada ítem lleva su `id`: se puede cambiar el orden y la descripción, no agregar ni quitar) |
| CU031 | `DELETE /api/catalogo/opciones-respuesta/{id}?usuario=` |
| CU025 | `GET /api/evaluaciones/candidatos?apellido=&nombre=&nroCandidato=` |
| CU025 | `POST /api/evaluaciones/validar-candidatos` `{ candidatoIds }` (paso 6) |
| CU025 | `GET /api/evaluaciones/puestos/{puestoId}/competencias` (paso 9) |
| CU025 | `POST /api/evaluaciones/claves` `{ candidatoIds, puestoId }` (pasos 10-11, no guarda) |
| CU025 | `POST /api/evaluaciones/generar` `{ candidatoIds, puestoId, claves }` (paso 13) |
| CU026 | `GET /api/evaluaciones/configuracion` |
| CU026 | `POST /api/evaluaciones/cuestionarios/{id}/iniciar` |
| CU026 | `POST /api/evaluaciones/cuestionarios/{id}/bloques/{nroBloque}/responder` `{ respuestas }` |
| CU027 | `GET /api/reportes/comparativo/candidatos?puestoId=` y `GET /api/reportes/comparativo?cuestionarioId=` |
| CU028 | `GET /api/reportes/puestos?codigo=&nombre=&empresa=` |
| CU028 | `GET /api/reportes/puestos/{puestoId}/evaluaciones` |
| CU028 | `GET /api/reportes/orden-merito?puestoId=&evaluacion=TODAS&emitidoPor=` (`evaluacion` acepta también uno o más códigos: `EVA-001,EVA-002`) |

Una **evaluación** es la que genera el CU025 al presionar Finalizar (tabla `evaluacion`): agrupa los cuestionarios creados en ese momento y se numera dentro del puesto (`EVA-001`, `EVA-002`, ...). Al generarse guarda una copia de las preguntas que se pueden sortear, con su texto y la ponderación de cada opción (tablas `pregunta_evaluacion` y `ponderacion_evaluacion`). Todos sus cuestionarios se arman con ese modelo aunque después se modifique el catálogo de preguntas, como pide el requerimiento especial del CU025.

## Patrones de diseño

| Patrón | Dónde está | Para qué se usa |
|---|---|---|
| **DAO** | `api/.../dao/*Dao` | Los servicios leen y guardan solo a través de estas interfaces (Spring Data JPA); no conocen SQL ni la base. |
| **Template Method** | `service/baja/BajaLogica` y sus subclases `BajaPuesto`, `BajaCompetencia`, `BajaFactor`, `BajaPregunta`, `BajaOpcionRespuesta` | Las cinco bajas lógicas (CU011, CU015, CU019, CU023, CU031) siguen los mismos pasos en el mismo orden: buscar, verificar que no esté en uso, dar de baja lo asociado, desactivar, guardar y auditar. `ejecutar` es el método plantilla (final); cada subclase completa solo lo que cambia. |
| **State** | `service/estado/`: `EstadoCuestionario`, `EstadoActivo`, `EstadoEnProceso` y los estados finales | Lo que se puede hacer con un cuestionario (vencer, ingresar, responder, completar) depende de su estado. Cada estado tiene sus reglas y hace sus propias transiciones, sin `if` por estado en los servicios. |
| **Strategy** | `service/ProveedorIA` (estrategia), `ClienteGemini` (estrategia concreta), `GeneradorPreguntaIAService` (contexto) | El CU033 no depende de Gemini: usar otro proveedor de IA es agregar otra clase que implemente `ProveedorIA`. En los tests se usa un proveedor falso. |
| **Builder** | `service/exportacion/ArchivoCsv` | El CSV del CU007 se arma paso a paso (nombre, columnas, una fila por vez) y se valida al construirlo; el formato (separador, comillas, fin de línea) está en un solo lugar. |

**Herencia y polimorfismo:** `BajaLogica<T>` es abstracta y cada baja la extiende; `CatalogoService` las usa como `BajaLogica<Puesto>`, `BajaLogica<Factor>`, etc. `EstadoBase` define el comportamiento de un estado final y `EstadoActivo` y `EstadoEnProceso` redefinen lo que les corresponde; `EvaluacionCuestionarioService` llama a `estado.registrarIngreso(...)` o `estado.completar(...)` sin preguntar en qué estado está el cuestionario.

## Pruebas unitarias y cobertura

Pruebas de la capa de servicio con **JUnit 5 + Mockito** (199 tests). No necesitan PostgreSQL ni la clave de Gemini: los DAOs se reemplazan con mocks y la API de Gemini con un servidor HTTP local.

```bash
cd api
mvn test
```

Al terminar, el informe de cobertura de **JaCoCo** queda en `api/target/site/jacoco/index.html`. Para ver cada archivo, entrá al paquete `ar.edu.utn.frsf.isi.capitalhumano.service` (y a sus subpaquetes `baja`, `estado` y `exportacion`). Desde IntelliJ también se puede: clic derecho en `api/src/test/java` → **More Run/Debug** → **Run 'All Tests' with Coverage**.

| Clase de test | Qué prueba |
|---|---|
| `CatalogoServiceTest` | Altas, modificaciones, búsquedas y bajas de puestos, competencias, factores, preguntas y opciones de respuesta |
| `EvaluacionCuestionarioServiceTest` | CU025 (validaciones, claves y generación de cuestionarios) y CU026 (sorteo de preguntas, bloques y puntaje) |
| `VigenciaCuestionarioServiceTest`, `estado/EstadosCuestionarioTest` | Vencimientos de CU026 y transiciones de estado (State) |
| `ReporteServiceTest` | CU027 Reporte comparativo y CU028 Orden de mérito |
| `ExportacionResultadosServiceTest`, `exportacion/ArchivoCsvTest` | CU007 Exportar resultados y el Builder del CSV |
| `GeneradorPreguntaIAServiceTest`, `ClienteGeminiTest` | CU033 (Strategy): el servicio con un proveedor de IA falso, y el cliente de Gemini contra un servidor local |
| `AuthServiceTest`, `CandidatoImportServiceTest` | CU001 Autenticar y CU006 Importar candidatos |
| `baja/BajaLogicaTest` | El orden fijo de los pasos de una baja (Template Method) |

Los mocks usan el modo estricto de Mockito (`MockitoExtension`): un test falla si prepara una respuesta que el servicio nunca usa, o si el servicio llama a un método preparado pero con otros datos.

## Diseño del Frontend

* Sistema visual "hoja de respuestas": tinta rosada de formulario sobre papel blanco y marcas en grafito. Los colores y la escala tipográfica están en `frontend/src/app/globals.css`.
* Componentes compartidos en `frontend/src/components/ui` (hoja, grilla con círculo de selección, campos, botones, diálogos de los cuatro tipos de mensaje) y llamadas a la API en `frontend/src/lib/api.ts`.
* Tipografía Atkinson Hyperlegible Next (licencia SIL OFL, incluida en `frontend/src/fonts`), servida localmente.
* Requerimientos especiales: el texto se ingresa siempre en mayúsculas, Shift+Tab retrocede un campo, Enter equivale al clic y las altas muestran los errores sin tapar campos ni botones.
