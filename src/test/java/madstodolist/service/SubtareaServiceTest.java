package madstodolist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import madstodolist.dto.EquipoData;
import madstodolist.dto.ProgresoSubtareasData;
import madstodolist.dto.SubtareaData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Subtarea;
import madstodolist.repository.SubtareaRepository;

// Sin @Transactional en los tests: usamos clean-db.sql para limpiar la BD
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class SubtareaServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    SubtareaService subtareaService;

    @Autowired
    SubtareaRepository subtareaRepository;

    @Autowired 
    EquipoService equipoService;

    // Inicializa en la BD un usuario con una tarea personal
    // Devuelve un mapa con los identificadores del usuario y de la tarea
    Map<String, Long> addUsuarioTareaBD() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        UsuarioData usuarioNuevo = usuarioService.registrar(usuario);

        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioNuevo.getId(), "Lavar coche", "Pendiente", "Trivial", "Low", 0);

        Map<String, Long> ids = new HashMap<>();
        ids.put("usuarioId", usuarioNuevo.getId());
        ids.put("tareaId", tarea.getId());
        return ids;
    }

    // Crea un equipo con propietario, coordinador, colaborador asignado a la tarea,
    // otro colaborador sin asignar y un usuario ajeno al equipo, y una tarea de equipo
    Map<String, Long> addEquipoConTareaBD() {
        Map<String, Long> ids = new HashMap<>();
        String[] nombres = {"propietario", "coordinador", "asignado", "colaborador", "ajeno"};
        for (String nombre : nombres) {
            UsuarioData usuario = new UsuarioData();
            usuario.setEmail(nombre + "@ua");
            usuario.setPassword("123");
            ids.put(nombre, usuarioService.registrar(usuario).getId());
        }
        EquipoData equipo = equipoService.crearEquipo("Proyecto", ids.get("propietario"));
        equipoService.añadirUsuarioAEquipo(equipo.getId(), ids.get("coordinador"));
        equipoService.añadirUsuarioAEquipo(equipo.getId(), ids.get("asignado"));
        equipoService.añadirUsuarioAEquipo(equipo.getId(), ids.get("colaborador"));
        equipoService.asignarRolCoordinador(equipo.getId(), ids.get("propietario"), ids.get("coordinador"));

        TareaData tarea = tareaService.nuevaTareaEquipo(equipo.getId(), ids.get("propietario"),
                "Entregar práctica", "Pendiente", "Trivial", "Low", 0);
        tareaService.asignarTareaEquipo(equipo.getId(), ids.get("propietario"), tarea.getId(), ids.get("asignado"));

        ids.put("equipoId", equipo.getId());
        ids.put("tareaId", tarea.getId());
        return ids;
    }

    @Test
    public void crearSubtareaSoloConTituloEnTareaPersonal() {
        // GIVEN: un usuario con una tarea personal
        Map<String, Long> ids = addUsuarioTareaBD();

        // WHEN: crea una subtarea indicando solo el título
        SubtareaData subtarea = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);

        // THEN: se guarda en la BD, pendiente y asociada a la tarea principal
        assertThat(subtarea.getId()).isNotNull();
        assertThat(subtarea.getTitulo()).isEqualTo("Comprar cera");
        assertThat(subtarea.getDescripcion()).isNull();
        assertThat(subtarea.isCompletada()).isFalse();
        assertThat(subtarea.getTareaId()).isEqualTo(ids.get("tareaId"));
        assertThat(subtareaRepository.count()).isEqualTo(1);
    }

    @Test
    public void crearSubtareaConTituloYDescripcionYGuardarAmbos() {
        // GIVEN: un usuario con una tarea personal
        Map<String, Long> ids = addUsuarioTareaBD();

        // WHEN: crea una subtarea con título y descripción
        SubtareaData subtarea = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"),
                "Comprar cera", "Cera líquida para el coche");

        // THEN: ambos datos se guardan correctamente en la BD
        Subtarea guardada = subtareaRepository.findById(subtarea.getId()).orElse(null);
        assertThat(guardada).isNotNull();
        assertThat(guardada.getTitulo()).isEqualTo("Comprar cera");
        assertThat(guardada.getDescripcion()).isEqualTo("Cera líquida para el coche");
    }

    @Test
    public void noSePuedeCrearSubtareaSinTitulo() {
        // GIVEN: un usuario con una tarea personal
        Map<String, Long> ids = addUsuarioTareaBD();

        // WHEN / THEN: crear una subtarea con título nulo, vacío o en blanco lanza excepción
        assertThatThrownBy(() -> subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), null, "Descripción"))
                .isInstanceOf(SubtareaServiceException.class);
        assertThatThrownBy(() -> subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "", "Descripción"))
                .isInstanceOf(SubtareaServiceException.class);
        assertThatThrownBy(() -> subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "   ", "Descripción"))
                .isInstanceOf(SubtareaServiceException.class);

        // y no se guarda nada
        assertThat(subtareaRepository.count()).isEqualTo(0);
    }

    @Test
    public void modificarTituloYDescripcionDeUnaSubtareaYGuardarCambios() {
        // GIVEN: una subtarea creada en una tarea personal
        Map<String, Long> ids = addUsuarioTareaBD();
        SubtareaData subtarea = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"),
                "Comprar cera", "Cera líquida");

        // WHEN: modifica su título y su descripción
        SubtareaData modificada = subtareaService.modificarSubtarea(ids.get("usuarioId"), subtarea.getId(),
                "Comprar cera y esponja", "Cera líquida y esponja suave");

        // THEN: los cambios se devuelven y se guardan en la BD, sin tocar el resto de datos
        assertThat(modificada.getTitulo()).isEqualTo("Comprar cera y esponja");
        assertThat(modificada.getDescripcion()).isEqualTo("Cera líquida y esponja suave");

        Subtarea guardada = subtareaRepository.findById(subtarea.getId()).orElse(null);
        assertThat(guardada).isNotNull();
        assertThat(guardada.getTitulo()).isEqualTo("Comprar cera y esponja");
        assertThat(guardada.getDescripcion()).isEqualTo("Cera líquida y esponja suave");
        assertThat(guardada.isCompletada()).isFalse();
        assertThat(guardada.getTarea().getId()).isEqualTo(ids.get("tareaId"));
    }

    @Test
    public void noSePuedeModificarSubtareaConTituloVacioNiSubtareaInexistente() {
        // GIVEN: una subtarea creada en una tarea personal
        Map<String, Long> ids = addUsuarioTareaBD();
        SubtareaData subtarea = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"),
                "Comprar cera", "Cera líquida");

        // WHEN / THEN: modificar con título nulo, vacío o en blanco lanza excepción
        assertThatThrownBy(() -> subtareaService.modificarSubtarea(ids.get("usuarioId"), subtarea.getId(), null, "Nueva"))
                .isInstanceOf(SubtareaServiceException.class);
        assertThatThrownBy(() -> subtareaService.modificarSubtarea(ids.get("usuarioId"), subtarea.getId(), "", "Nueva"))
                .isInstanceOf(SubtareaServiceException.class);
        assertThatThrownBy(() -> subtareaService.modificarSubtarea(ids.get("usuarioId"), subtarea.getId(), "   ", "Nueva"))
                .isInstanceOf(SubtareaServiceException.class);

        // y modificar una subtarea inexistente también lanza excepción
        assertThatThrownBy(() -> subtareaService.modificarSubtarea(ids.get("usuarioId"), 999999L, "Título", "Nueva"))
                .isInstanceOf(SubtareaServiceException.class);

        // THEN: la subtarea original no cambia
        Subtarea guardada = subtareaRepository.findById(subtarea.getId()).orElse(null);
        assertThat(guardada).isNotNull();
        assertThat(guardada.getTitulo()).isEqualTo("Comprar cera");
        assertThat(guardada.getDescripcion()).isEqualTo("Cera líquida");
    }

    @Test
    public void marcarSubtareaComoCompletadaYVolverAPendiente() {
        // GIVEN: dos subtareas pendientes en una tarea personal
        Map<String, Long> ids = addUsuarioTareaBD();
        SubtareaData subtarea1 = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);
        SubtareaData subtarea2 = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Lavar ruedas", null);

        // WHEN: marca la primera como completada
        SubtareaData completada = subtareaService.cambiarEstadoSubtarea(ids.get("usuarioId"), subtarea1.getId(), true);

        // THEN: su estado se actualiza y se guarda, y la otra sigue pendiente
        assertThat(completada.isCompletada()).isTrue();
        assertThat(subtareaRepository.findById(subtarea1.getId()).get().isCompletada()).isTrue();
        assertThat(subtareaRepository.findById(subtarea2.getId()).get().isCompletada()).isFalse();

        // WHEN: la vuelve a marcar como pendiente
        SubtareaData pendiente = subtareaService.cambiarEstadoSubtarea(ids.get("usuarioId"), subtarea1.getId(), false);

        // THEN: vuelve a su estado anterior
        assertThat(pendiente.isCompletada()).isFalse();
        assertThat(subtareaRepository.findById(subtarea1.getId()).get().isCompletada()).isFalse();
    }

    @Test
    public void eliminarSubtareaSinAfectarALasDemasNiALaTareaPrincipal() {
        // GIVEN: dos subtareas en una tarea personal
        Map<String, Long> ids = addUsuarioTareaBD();
        SubtareaData subtarea1 = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);
        SubtareaData subtarea2 = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Lavar ruedas", null);

        // WHEN: elimina la primera
        subtareaService.eliminarSubtarea(ids.get("usuarioId"), subtarea1.getId());

        // THEN: desaparece de la BD, la otra se conserva y la tarea principal sigue existiendo
        assertThat(subtareaRepository.findById(subtarea1.getId())).isEmpty();
        assertThat(subtareaRepository.findById(subtarea2.getId())).isPresent();
        assertThat(subtareaRepository.count()).isEqualTo(1);
        assertThat(tareaService.findById(ids.get("tareaId"))).isNotNull();
    }

    @Test
    public void eliminarSubtareaInexistenteLanzaExcepcion() {
        // GIVEN: un usuario con una tarea personal
        Map<String, Long> ids = addUsuarioTareaBD();

        // WHEN / THEN: eliminar una subtarea que no existe lanza excepción
        assertThatThrownBy(() -> subtareaService.eliminarSubtarea(ids.get("usuarioId"), 999999L))
                .isInstanceOf(SubtareaServiceException.class);
    }

    @Test
    public void usuarioAjenoNoPuedeGestionarSubtareasDeUnaTareaPersonal() {
        // GIVEN: una tarea personal con una subtarea, y otro usuario sin relación con ella
        Map<String, Long> ids = addUsuarioTareaBD();
        SubtareaData subtarea = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", "Cera líquida");

        UsuarioData ajeno = new UsuarioData();
        ajeno.setEmail("ajeno@ua");
        ajeno.setPassword("123");
        Long idAjeno = usuarioService.registrar(ajeno).getId();

        // WHEN / THEN: el usuario ajeno no puede crear, editar, completar ni eliminar subtareas
        assertThatThrownBy(() -> subtareaService.nuevaSubtarea(idAjeno, ids.get("tareaId"), "Intruso", null))
                .isInstanceOf(SubtareaServiceException.class);
        assertThatThrownBy(() -> subtareaService.modificarSubtarea(idAjeno, subtarea.getId(), "Intruso", "Cambio"))
                .isInstanceOf(SubtareaServiceException.class);
        assertThatThrownBy(() -> subtareaService.cambiarEstadoSubtarea(idAjeno, subtarea.getId(), true))
                .isInstanceOf(SubtareaServiceException.class);
        assertThatThrownBy(() -> subtareaService.eliminarSubtarea(idAjeno, subtarea.getId()))
                .isInstanceOf(SubtareaServiceException.class);

        // THEN: la BD queda como estaba
        assertThat(subtareaRepository.count()).isEqualTo(1);
        Subtarea guardada = subtareaRepository.findById(subtarea.getId()).orElse(null);
        assertThat(guardada).isNotNull();
        assertThat(guardada.getTitulo()).isEqualTo("Comprar cera");
        assertThat(guardada.getDescripcion()).isEqualTo("Cera líquida");
        assertThat(guardada.isCompletada()).isFalse();
    }

    @Test
    public void propietarioCoordinadorYAsignadoPuedenGestionarSubtareasDeTareaDeEquipo() {
        // GIVEN: una tarea de equipo asignada a un colaborador
        Map<String, Long> ids = addEquipoConTareaBD();

        for (String rol : Arrays.asList("propietario", "coordinador", "asignado")) {
            Long idUsuario = ids.get(rol);

            // WHEN: crea, modifica y completa una subtarea
            SubtareaData subtarea = subtareaService.nuevaSubtarea(idUsuario, ids.get("tareaId"), "Subtarea de " + rol, null);
            SubtareaData modificada = subtareaService.modificarSubtarea(idUsuario, subtarea.getId(), "Editada por " + rol, "Detalle");
            SubtareaData completada = subtareaService.cambiarEstadoSubtarea(idUsuario, subtarea.getId(), true);

            // THEN: las operaciones se aplican
            assertThat(modificada.getTitulo()).isEqualTo("Editada por " + rol);
            assertThat(completada.isCompletada()).isTrue();

            // y también puede eliminarla
            subtareaService.eliminarSubtarea(idUsuario, subtarea.getId());
            assertThat(subtareaRepository.findById(subtarea.getId())).isEmpty();
        }
    }

    @Test
    public void colaboradorSinAsignarYUsuarioAjenoNoPuedenGestionarSubtareasDeTareaDeEquipo() {
        // GIVEN: una tarea de equipo con una subtarea
        Map<String, Long> ids = addEquipoConTareaBD();
        SubtareaData subtarea = subtareaService.nuevaSubtarea(ids.get("propietario"), ids.get("tareaId"), "Original", null);

        for (String rol : Arrays.asList("colaborador", "ajeno")) {
            Long idUsuario = ids.get(rol);

            // WHEN / THEN: no puede crear, editar, completar ni eliminar
            assertThatThrownBy(() -> subtareaService.nuevaSubtarea(idUsuario, ids.get("tareaId"), "Intruso", null))
                    .isInstanceOf(SubtareaServiceException.class);
            assertThatThrownBy(() -> subtareaService.modificarSubtarea(idUsuario, subtarea.getId(), "Intruso", null))
                    .isInstanceOf(SubtareaServiceException.class);
            assertThatThrownBy(() -> subtareaService.cambiarEstadoSubtarea(idUsuario, subtarea.getId(), true))
                    .isInstanceOf(SubtareaServiceException.class);
            assertThatThrownBy(() -> subtareaService.eliminarSubtarea(idUsuario, subtarea.getId()))
                    .isInstanceOf(SubtareaServiceException.class);
        }

        // THEN: la subtarea queda como estaba
        assertThat(subtareaRepository.count()).isEqualTo(1);
        Subtarea guardada = subtareaRepository.findById(subtarea.getId()).orElse(null);
        assertThat(guardada.getTitulo()).isEqualTo("Original");
        assertThat(guardada.isCompletada()).isFalse();
    }

    @Test
    public void eliminarTareaPersonalEliminaTodasSusSubtareas() {
        // GIVEN: una tarea personal con dos subtareas
        Map<String, Long> ids = addUsuarioTareaBD();
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Lavar ruedas", null);
        assertThat(subtareaRepository.count()).isEqualTo(2);

        // WHEN: se elimina la tarea principal
        tareaService.borraTarea(ids.get("tareaId"));

        // THEN: también desaparecen todas sus subtareas
        assertThat(tareaService.findById(ids.get("tareaId"))).isNull();
        assertThat(subtareaRepository.count()).isEqualTo(0);
    }

    @Test
    public void eliminarTareaDeEquipoEliminaTodasSusSubtareas() {
        // GIVEN: una tarea de equipo con dos subtareas
        Map<String, Long> ids = addEquipoConTareaBD();
        subtareaService.nuevaSubtarea(ids.get("propietario"), ids.get("tareaId"), "Subtarea 1", null);
        subtareaService.nuevaSubtarea(ids.get("asignado"), ids.get("tareaId"), "Subtarea 2", null);
        assertThat(subtareaRepository.count()).isEqualTo(2);

        // WHEN: el propietario elimina la tarea de equipo
        tareaService.eliminarTareaEquipo(ids.get("equipoId"), ids.get("propietario"), ids.get("tareaId"));

        // THEN: también desaparecen sus subtareas
        assertThat(subtareaRepository.count()).isEqualTo(0);
    }

    @Test
    public void eliminarCuentaConTareasPersonalesEliminaSusSubtareas() {
        // GIVEN: un usuario con una tarea personal con dos subtareas
        Map<String, Long> ids = addUsuarioTareaBD();
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Lavar ruedas", null);

        // WHEN: elimina su cuenta
        usuarioService.eliminarCuenta(ids.get("usuarioId"));

        // THEN: sus subtareas también desaparecen
        assertThat(subtareaRepository.count()).isEqualTo(0);
    }

    @Test
    public void calcularTotalYCompletadasDeLasSubtareasDeUnaTarea() {
        // GIVEN: una tarea con tres subtareas, una de ellas completada
        Map<String, Long> ids = addUsuarioTareaBD();
        SubtareaData subtarea1 = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Lavar ruedas", null);
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Aspirar interior", null);
        subtareaService.cambiarEstadoSubtarea(ids.get("usuarioId"), subtarea1.getId(), true);

        // WHEN: se calcula el progreso de la tarea
        ProgresoSubtareasData progreso = subtareaService.progresoSubtareas(ids.get("tareaId"));

        // THEN: el total es 3 y las completadas 1
        assertThat(progreso.getTotal()).isEqualTo(3);
        assertThat(progreso.getCompletadas()).isEqualTo(1);
    }

    @Test
    public void progresoDeTareaSinSubtareasEsCeroYDeTareaInexistenteLanzaExcepcion() {
        // GIVEN: una tarea sin subtareas
        Map<String, Long> ids = addUsuarioTareaBD();

        // WHEN: se calcula su progreso
        ProgresoSubtareasData progreso = subtareaService.progresoSubtareas(ids.get("tareaId"));

        // THEN: total y completadas son 0
        assertThat(progreso.getTotal()).isEqualTo(0);
        assertThat(progreso.getCompletadas()).isEqualTo(0);

        // y para una tarea inexistente lanza excepción
        assertThatThrownBy(() -> subtareaService.progresoSubtareas(999999L))
                .isInstanceOf(SubtareaServiceException.class);
    }

    @Test
    public void completarTodasLasSubtareasNoCambiaElEstadoDeLaTareaPrincipal() {
        // GIVEN: una tarea pendiente con dos subtareas
        Map<String, Long> ids = addUsuarioTareaBD();
        SubtareaData subtarea1 = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);
        SubtareaData subtarea2 = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Lavar ruedas", null);
        String estadoInicial = tareaService.findById(ids.get("tareaId")).getEstado();

        // WHEN: se completan todas
        subtareaService.cambiarEstadoSubtarea(ids.get("usuarioId"), subtarea1.getId(), true);
        subtareaService.cambiarEstadoSubtarea(ids.get("usuarioId"), subtarea2.getId(), true);

        // THEN: el progreso es 2 de 2 y la tarea principal conserva su estado
        ProgresoSubtareasData progreso = subtareaService.progresoSubtareas(ids.get("tareaId"));
        assertThat(progreso.getTotal()).isEqualTo(2);
        assertThat(progreso.getCompletadas()).isEqualTo(2);
        assertThat(tareaService.findById(ids.get("tareaId")).getEstado()).isEqualTo(estadoInicial);
    }

    @Test
    public void obtenerPorcentajeDeProgresoDeLaTareaPrincipal() {
        // GIVEN: una tarea con tres subtareas, una de ellas completada
        Map<String, Long> ids = addUsuarioTareaBD();
        SubtareaData subtarea1 = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Lavar ruedas", null);
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Aspirar interior", null);
        subtareaService.cambiarEstadoSubtarea(ids.get("usuarioId"), subtarea1.getId(), true);

        // WHEN: se obtiene el progreso de la tarea
        ProgresoSubtareasData progreso = subtareaService.progresoSubtareas(ids.get("tareaId"));

        // THEN: el porcentaje es el 33 % (1 de 3 redondeado)
        assertThat(progreso.getPorcentaje()).isEqualTo(33);
    }

    @Test
    public void porcentajeDeProgresoEnCasosLimite() {
        // GIVEN: una tarea sin subtareas
        Map<String, Long> ids = addUsuarioTareaBD();

        // THEN: el porcentaje es 0 y no hay división entre cero
        assertThat(subtareaService.progresoSubtareas(ids.get("tareaId")).getPorcentaje()).isEqualTo(0);

        // WHEN: se crean dos subtareas y se completa una
        SubtareaData subtarea1 = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);
        SubtareaData subtarea2 = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Lavar ruedas", null);
        subtareaService.cambiarEstadoSubtarea(ids.get("usuarioId"), subtarea1.getId(), true);

        // THEN: el porcentaje es 50
        assertThat(subtareaService.progresoSubtareas(ids.get("tareaId")).getPorcentaje()).isEqualTo(50);

        // WHEN: se completan todas
        subtareaService.cambiarEstadoSubtarea(ids.get("usuarioId"), subtarea2.getId(), true);

        // THEN: el porcentaje es 100
        assertThat(subtareaService.progresoSubtareas(ids.get("tareaId")).getPorcentaje()).isEqualTo(100);
    }

    @Test
    public void elProgresoSeActualizaAlAñadirSubtareas() {
        // GIVEN: una tarea sin subtareas
        Map<String, Long> ids = addUsuarioTareaBD();
        assertThat(subtareaService.progresoSubtareas(ids.get("tareaId")).getTotal()).isEqualTo(0);

        // WHEN: se añade una subtarea
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);

        // THEN: el total aumenta a 1 y las completadas siguen en 0
        ProgresoSubtareasData progreso = subtareaService.progresoSubtareas(ids.get("tareaId"));
        assertThat(progreso.getTotal()).isEqualTo(1);
        assertThat(progreso.getCompletadas()).isEqualTo(0);

        // WHEN: se añade otra
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Lavar ruedas", null);

        // THEN: el total pasa a 2
        assertThat(subtareaService.progresoSubtareas(ids.get("tareaId")).getTotal()).isEqualTo(2);
    }

    @Test
    public void elProgresoSeActualizaAlCompletarYDesmarcarSubtareas() {
        // GIVEN: una tarea con dos subtareas pendientes
        Map<String, Long> ids = addUsuarioTareaBD();
        SubtareaData subtarea = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Lavar ruedas", null);

        // WHEN: se completa una
        subtareaService.cambiarEstadoSubtarea(ids.get("usuarioId"), subtarea.getId(), true);

        // THEN: las completadas suben a 1 (50 %)
        ProgresoSubtareasData progreso = subtareaService.progresoSubtareas(ids.get("tareaId"));
        assertThat(progreso.getCompletadas()).isEqualTo(1);
        assertThat(progreso.getPorcentaje()).isEqualTo(50);

        // WHEN: se vuelve a marcar como pendiente
        subtareaService.cambiarEstadoSubtarea(ids.get("usuarioId"), subtarea.getId(), false);

        // THEN: vuelven a 0 (0 %)
        progreso = subtareaService.progresoSubtareas(ids.get("tareaId"));
        assertThat(progreso.getCompletadas()).isEqualTo(0);
        assertThat(progreso.getPorcentaje()).isEqualTo(0);
    }

    @Test
    public void elProgresoSeActualizaAlEliminarSubtareas() {
        // GIVEN: una tarea con tres subtareas, una de ellas completada
        Map<String, Long> ids = addUsuarioTareaBD();
        SubtareaData completada = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Comprar cera", null);
        SubtareaData pendiente = subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Lavar ruedas", null);
        subtareaService.nuevaSubtarea(ids.get("usuarioId"), ids.get("tareaId"), "Aspirar interior", null);
        subtareaService.cambiarEstadoSubtarea(ids.get("usuarioId"), completada.getId(), true);

        // WHEN: se elimina una subtarea pendiente
        subtareaService.eliminarSubtarea(ids.get("usuarioId"), pendiente.getId());

        // THEN: el total baja a 2 y las completadas se mantienen en 1 (50 %)
        ProgresoSubtareasData progreso = subtareaService.progresoSubtareas(ids.get("tareaId"));
        assertThat(progreso.getTotal()).isEqualTo(2);
        assertThat(progreso.getCompletadas()).isEqualTo(1);
        assertThat(progreso.getPorcentaje()).isEqualTo(50);

        // WHEN: se elimina la completada
        subtareaService.eliminarSubtarea(ids.get("usuarioId"), completada.getId());

        // THEN: el total es 1 y las completadas 0
        progreso = subtareaService.progresoSubtareas(ids.get("tareaId"));
        assertThat(progreso.getTotal()).isEqualTo(1);
        assertThat(progreso.getCompletadas()).isEqualTo(0);
    }
}