package madstodolist.service;

import madstodolist.dto.TareaData;
import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.repository.TareaRepository;
import madstodolist.service.EquipoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

// Hemos eliminado todos los @Transactional de los tests
// y usado un script para limpiar la BD de test después de
// cada test
// https://dev.to/henrykeys/don-t-use-transactional-in-tests-40eb

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    TareaRepository tareaRepository;

    // Método para inicializar los datos de prueba en la BD
    // Devuelve un mapa con los identificadores del usuario y de la primera tarea añadida
    Map<String, Long> addUsuarioTareasBD() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");

        // Añadimos un usuario a la base de datos
        UsuarioData usuarioNuevo = usuarioService.registrar(usuario);

        // Y añadimos dos tareas asociadas a ese usuario
        TareaData tarea1 = tareaService.nuevaTareaUsuario(usuarioNuevo.getId(), "Lavar coche", "Pendiente", "Trivial", "Low", 0);
        tareaService.nuevaTareaUsuario(usuarioNuevo.getId(), "Renovar DNI", "Completada", "Baja", "Low", 0);

        // Devolvemos los ids del usuario y de la primera tarea añadida
        Map<String, Long> ids = new HashMap<>();
        ids.put("usuarioId", usuarioNuevo.getId());
        ids.put("tareaId", tarea1.getId());
        return ids;
    }

    @Test
    public void buscarTareasPorTituloParcial() {
        // GIVEN: un usuario con dos tareas
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN: buscamos una parte del título de una de ellas
        List<TareaData> tareas = tareaService.buscarTareasUsuario(usuarioId, "coche");

        // THEN: solo aparece la tarea que coincide
        assertThat(tareas).extracting(TareaData::getTitulo).containsExactly("Lavar coche");
    }

    @Test
    public void buscarTareasSinDistinguirMayusculas() {
        // GIVEN: un usuario con una tarea titulada "Lavar coche"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN: buscamos con una combinación distinta de mayúsculas
        List<TareaData> tareas = tareaService.buscarTareasUsuario(usuarioId, "COcHe");

        // THEN: encontramos la tarea
        assertThat(tareas).extracting(TareaData::getTitulo).containsExactly("Lavar coche");
    }

    @Test
    public void buscarTareasSinCoincidencias() {
        // GIVEN: un usuario con tareas que no contienen el término
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN: buscamos un título inexistente
        List<TareaData> tareas = tareaService.buscarTareasUsuario(usuarioId, "bicicleta");

        // THEN: no se devuelve ninguna tarea
        assertThat(tareas).isEmpty();
    }

    @Test
    public void buscarTareasSoloDelUsuarioIndicado() {
        // GIVEN: dos usuarios con tareas que coinciden con la búsqueda
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        UsuarioData otroUsuario = new UsuarioData();
        otroUsuario.setEmail("otro@ua");
        otroUsuario.setPassword("123");
        Long otroUsuarioId = usuarioService.registrar(otroUsuario).getId();
        tareaService.nuevaTareaUsuario(otroUsuarioId, "Reparar coche", "Pendiente", "Moderada", "Low", 0);

        // WHEN: buscamos las tareas del primer usuario
        List<TareaData> tareas = tareaService.buscarTareasUsuario(usuarioId, "coche");

        // THEN: no se incluye la tarea del otro usuario
        assertThat(tareas).extracting(TareaData::getTitulo).containsExactly("Lavar coche");
    }

    @Test
    public void buscarTareasConConsultaVacia() {
        // GIVEN: un usuario con dos tareas
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN: buscamos con una consulta vacía
        List<TareaData> tareas = tareaService.buscarTareasUsuario(usuarioId, "");

        // THEN: se recupera el listado habitual, en el mismo orden
        assertThat(tareas).extracting(TareaData::getTitulo)
                .containsExactly("Lavar coche", "Renovar DNI");
        assertThat(tareas).containsExactlyElementsOf(tareaService.allTareasUsuario(usuarioId));
    }

    @Test
    public void buscarTareasDeUsuarioInexistente() {
        // GIVEN: un identificador de usuario que no existe
        Long usuarioId = -1L;

        // WHEN y THEN: la búsqueda informa de que el usuario no existe
        assertThatThrownBy(() -> tareaService.buscarTareasUsuario(usuarioId, "coche"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("Usuario " + usuarioId + " no existe");
    }

    @Test
    public void buscarVariasTareasCoincidentesEnOrden() {
        // GIVEN: varias tareas, dos de ellas con el término buscado
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Reparar coche", "Pendiente", "Moderada", "Low", 0);

        // WHEN: buscamos las tareas que contienen el término
        List<TareaData> tareas = tareaService.buscarTareasUsuario(usuarioId, "coche");

        // THEN: aparecen todas las coincidencias en el orden habitual
        assertThat(tareas).extracting(TareaData::getTitulo)
                .containsExactly("Lavar coche", "Reparar coche");
    }

    @Test
    public void buscarTareasDeUsuarioSinTareas() {
        // GIVEN: un usuario que no tiene tareas
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("sin-tareas@ua");
        usuario.setPassword("123");
        Long usuarioId = usuarioService.registrar(usuario).getId();

        // WHEN: buscamos tareas para ese usuario
        List<TareaData> tareas = tareaService.buscarTareasUsuario(usuarioId, "coche");

        // THEN: el resultado está vacío
        assertThat(tareas).isEmpty();
    }

    @Test
    public void propietarioPuedeCrearTareaAsociadaAlEquipo() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());

        TareaData creada = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Trivial", "Low", 0);
        TareaData recuperada = tareaService.findById(creada.getId());

        assertThat(recuperada.getTitulo()).isEqualTo("Preparar entrega");
        assertThat(recuperada.getUsuarioId()).isEqualTo(propietario.getId());
        assertThat(recuperada.getEquipoId()).isEqualTo(equipo.getId());
    }

    @Test
    public void coordinadorPuedeCrearTareaAsociadaAlEquipo() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinador.getId());
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinador.getId());

        TareaData creada = tareaService.nuevaTareaEquipo(
                equipo.getId(), coordinador.getId(), "Revisar entrega", "Pendiente", "Trivial", "Low", 0);
        TareaData recuperada = tareaService.findById(creada.getId());

        assertThat(recuperada.getUsuarioId()).isEqualTo(coordinador.getId());
        assertThat(recuperada.getEquipoId()).isEqualTo(equipo.getId());
        assertThat(recuperada.getTitulo()).isEqualTo("Revisar entrega");
    }

    @Test
    public void propietarioPuedeAsignarTareaAUnMiembroDelEquipo() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua");
        miembro.setPassword("456");
        miembro = usuarioService.registrar(miembro);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Trivial", "Low", 0);

        tareaService.asignarTareaEquipo(equipo.getId(), propietario.getId(), tarea.getId(), miembro.getId());

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(miembro.getId());
        assertThat(tareaService.usuarioContieneTarea(propietario.getId(), tarea.getId())).isFalse();
        assertThat(tareaService.usuarioContieneTarea(miembro.getId(), tarea.getId())).isTrue();
    }

    @Test
    public void propietarioNoPuedeAsignarTareaAUsuarioAjeno() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        Long propietarioId = propietario.getId();
        UsuarioData ajeno = new UsuarioData();
        ajeno.setEmail("ajeno@ua");
        ajeno.setPassword("456");
        ajeno = usuarioService.registrar(ajeno);
        Long ajenoId = ajeno.getId();
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietarioId);
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietarioId, "Preparar entrega", "Pendiente", "Trivial", "Low", 0);

        assertThatThrownBy(() -> tareaService.asignarTareaEquipo(
                equipo.getId(), propietarioId, tarea.getId(), ajenoId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("El usuario asignado no pertenece al equipo");

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(propietarioId);
    }

    @Test
    public void coordinadorPuedeAsignarTareaACualquierMiembro() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);
        Long coordinadorId = coordinador.getId();
        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua");
        miembro.setPassword("789");
        miembro = usuarioService.registrar(miembro);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinadorId);
        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinadorId);
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Trivial", "Low", 0);

        tareaService.asignarTareaEquipo(equipo.getId(), coordinadorId, tarea.getId(), miembro.getId());

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(miembro.getId());
        assertThat(tareaService.usuarioContieneTarea(miembro.getId(), tarea.getId())).isTrue();
    }

    @Test
    public void coordinadorNoPuedeAsignarTareaAUsuarioAjeno() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        Long propietarioId = propietario.getId();
        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);
        Long coordinadorId = coordinador.getId();
        UsuarioData ajeno = new UsuarioData();
        ajeno.setEmail("ajeno@ua");
        ajeno.setPassword("789");
        ajeno = usuarioService.registrar(ajeno);
        Long ajenoId = ajeno.getId();
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietarioId);
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinadorId);
        equipoService.asignarRolCoordinador(equipo.getId(), propietarioId, coordinadorId);
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietarioId, "Preparar entrega", "Pendiente", "Trivial", "Low", 0);

        assertThatThrownBy(() -> tareaService.asignarTareaEquipo(
                equipo.getId(), coordinadorId, tarea.getId(), ajenoId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("El usuario asignado no pertenece al equipo");

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(propietarioId);
    }

    @Test
    public void coordinadorPuedeDesasignarTareaDeCualquierMiembro() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);
        Long coordinadorId = coordinador.getId();
        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua");
        miembro.setPassword("789");
        miembro = usuarioService.registrar(miembro);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinadorId);
        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinadorId);
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Trivial", "Low", 0);
        tareaService.asignarTareaEquipo(equipo.getId(), propietario.getId(), tarea.getId(), miembro.getId());

        tareaService.asignarTareaEquipo(equipo.getId(), coordinadorId, tarea.getId(), null);

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isNull();
        assertThat(tareaService.usuarioContieneTarea(miembro.getId(), tarea.getId())).isFalse();
    }

    @Test
    public void propietarioPuedeDesasignarTareaDeOtroMiembro() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua");
        miembro.setPassword("456");
        miembro = usuarioService.registrar(miembro);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Trivial", "Low", 0);
        tareaService.asignarTareaEquipo(equipo.getId(), propietario.getId(), tarea.getId(), miembro.getId());

        tareaService.asignarTareaEquipo(equipo.getId(), propietario.getId(), tarea.getId(), null);

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isNull();
        assertThat(tareaService.usuarioContieneTarea(miembro.getId(), tarea.getId())).isFalse();
    }

    @Test
    public void colaboradorPuedeAsignarseUnaTareaSinAsignar() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Trivial", "Low", 0);
        tareaService.asignarTareaEquipo(equipo.getId(), propietario.getId(), tarea.getId(), null);

        tareaService.asignarTareaEquipo(
                equipo.getId(), colaborador.getId(), tarea.getId(), colaborador.getId());

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(colaborador.getId());
        assertThat(tareaService.usuarioContieneTarea(colaborador.getId(), tarea.getId())).isTrue();
    }

    @Test
    public void colaboradorPuedeDesasignarseUnaTareaPropia() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Trivial", "Low", 0);
        tareaService.asignarTareaEquipo(
                equipo.getId(), propietario.getId(), tarea.getId(), colaborador.getId());

        tareaService.asignarTareaEquipo(equipo.getId(), colaborador.getId(), tarea.getId(), null);

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isNull();
        assertThat(tareaService.usuarioContieneTarea(colaborador.getId(), tarea.getId())).isFalse();
    }

    @Test
    public void colaboradorNoPuedeAsignarseTareaAsignadaAOtroMiembro() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);
        Long colaboradorId = colaborador.getId();
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaboradorId);
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Trivial", "Low", 0);

        assertThatThrownBy(() -> tareaService.asignarTareaEquipo(
                equipo.getId(), colaboradorId, tarea.getId(), colaboradorId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("Solo puedes asignarte o desasignar tus propias tareas de equipo");

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(propietario.getId());
        assertThat(tareaService.usuarioContieneTarea(propietario.getId(), tarea.getId())).isTrue();
    }

    @Test
    public void colaboradorNoPuedeDesasignarTareaDeOtroMiembro() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);
        Long colaboradorId = colaborador.getId();
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaboradorId);
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Trivial", "Low", 0);

        assertThatThrownBy(() -> tareaService.asignarTareaEquipo(
                equipo.getId(), colaboradorId, tarea.getId(), null))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("Solo puedes asignarte o desasignar tus propias tareas de equipo");

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(propietario.getId());
        assertThat(tareaService.usuarioContieneTarea(propietario.getId(), tarea.getId())).isTrue();
    }

    @Test
    public void colaboradorNoPuedeCrearTareaDeEquipo() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        Long colaboradorId = colaborador.getId();
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaboradorId);

        assertThatThrownBy(() -> tareaService.nuevaTareaEquipo(
                equipo.getId(), colaboradorId, "Tarea no autorizada", "Pendiente", "Trivial", "Low", 0))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("Solo el propietario o el coordinador puede crear tareas de equipo");

        assertThat(tareaRepository.count()).isZero();
    }

    @Test
    public void soloLosMiembrosPuedenConsultarTareasDeEquipo() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua");
        miembro.setPassword("456");
        miembro = usuarioService.registrar(miembro);
        UsuarioData ajeno = new UsuarioData();
        ajeno.setEmail("ajeno@ua");
        ajeno.setPassword("789");
        ajeno = usuarioService.registrar(ajeno);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "Acta de reunión", "Pendiente", "Trivial", "Low", 0);
        Long ajenoId = ajeno.getId();

        assertThat(tareaService.tareasEquipo(equipo.getId(), miembro.getId()))
                .extracting(TareaData::getTitulo).containsExactly("Acta de reunión");
        assertThatThrownBy(() -> tareaService.tareasEquipo(equipo.getId(), ajenoId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("El usuario no pertenece al equipo");
    }

    @Test
    public void tareasDeUnEquipoNoAparecenEnOtro() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        EquipoData equipoUno = equipoService.crearEquipo("Proyecto uno", propietario.getId());
        EquipoData equipoDos = equipoService.crearEquipo("Proyecto dos", propietario.getId());
        tareaService.nuevaTareaEquipo(equipoUno.getId(), propietario.getId(), "Tarea uno", "Pendiente", "Trivial", "Low", 0);
        tareaService.nuevaTareaEquipo(equipoDos.getId(), propietario.getId(), "Tarea dos", "Pendiente", "Trivial", "Low", 0);

        assertThat(tareaService.tareasEquipo(equipoUno.getId(), propietario.getId()))
                .extracting(TareaData::getTitulo).containsExactly("Tarea uno");
        assertThat(tareaService.tareasEquipo(equipoDos.getId(), propietario.getId()))
                .extracting(TareaData::getTitulo).containsExactly("Tarea dos");
    }

    @Test
    public void propietarioNoPuedeModificarTareaDeOtroEquipo() {
        UsuarioData propietarioUno = new UsuarioData();
        propietarioUno.setEmail("propietario-uno@ua");
        propietarioUno.setPassword("123");
        propietarioUno = usuarioService.registrar(propietarioUno);
        UsuarioData propietarioDos = new UsuarioData();
        propietarioDos.setEmail("propietario-dos@ua");
        propietarioDos.setPassword("456");
        propietarioDos = usuarioService.registrar(propietarioDos);
        EquipoData equipoUno = equipoService.crearEquipo("Proyecto uno", propietarioUno.getId());
        EquipoData equipoDos = equipoService.crearEquipo("Proyecto dos", propietarioDos.getId());
        TareaData tareaDos = tareaService.nuevaTareaEquipo(
                equipoDos.getId(), propietarioDos.getId(), "Tarea de otro equipo", "Pendiente", "Trivial", "Low", 0);
        Long propietarioUnoId = propietarioUno.getId();

        assertThatThrownBy(() -> tareaService.modificarTareaEquipo(
                equipoUno.getId(), propietarioUnoId, tareaDos.getId(), "Cambio no autorizado"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea no pertenece al equipo");

        TareaData recuperada = tareaService.findById(tareaDos.getId());
        assertThat(recuperada.getTitulo()).isEqualTo("Tarea de otro equipo");
        assertThat(recuperada.getEquipoId()).isEqualTo(equipoDos.getId());
    }

    @Test
    public void propietarioNoPuedeEliminarTareaDeOtroEquipo() {
        UsuarioData propietarioUno = new UsuarioData();
        propietarioUno.setEmail("propietario-uno@ua");
        propietarioUno.setPassword("123");
        propietarioUno = usuarioService.registrar(propietarioUno);
        UsuarioData propietarioDos = new UsuarioData();
        propietarioDos.setEmail("propietario-dos@ua");
        propietarioDos.setPassword("456");
        propietarioDos = usuarioService.registrar(propietarioDos);
        EquipoData equipoUno = equipoService.crearEquipo("Proyecto uno", propietarioUno.getId());
        EquipoData equipoDos = equipoService.crearEquipo("Proyecto dos", propietarioDos.getId());
        TareaData tareaDos = tareaService.nuevaTareaEquipo(
                equipoDos.getId(), propietarioDos.getId(), "Tarea de otro equipo", "Pendiente", "Trivial", "Low", 0);
        Long propietarioUnoId = propietarioUno.getId();

        assertThatThrownBy(() -> tareaService.eliminarTareaEquipo(
                equipoUno.getId(), propietarioUnoId, tareaDos.getId()))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea no pertenece al equipo");

        assertThat(tareaService.findById(tareaDos.getId())).isNotNull();
        assertThat(tareaService.tareasEquipo(equipoDos.getId(), propietarioDos.getId()))
                .extracting(TareaData::getId).containsExactly(tareaDos.getId());
    }

    @Test
    public void propietarioPuedeModificarTareaDeEquipo() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Título original", "Pendiente", "Trivial", "Low", 0);

        tareaService.modificarTareaEquipo(equipo.getId(), propietario.getId(), tarea.getId(), "Título actualizado");
        TareaData recuperada = tareaService.findById(tarea.getId());

        assertThat(recuperada.getTitulo()).isEqualTo("Título actualizado");
        assertThat(recuperada.getEquipoId()).isEqualTo(equipo.getId());
        assertThat(recuperada.getUsuarioId()).isEqualTo(propietario.getId());
    }

    @Test
    public void coordinadorPuedeModificarTareaCreadaPorElPropietario() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinador.getId());
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinador.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Título original", "Pendiente", "Trivial", "Low", 0);

        tareaService.modificarTareaEquipo(equipo.getId(), coordinador.getId(), tarea.getId(), "Título coordinado");
        TareaData recuperada = tareaService.findById(tarea.getId());

        assertThat(recuperada.getTitulo()).isEqualTo("Título coordinado");
        assertThat(recuperada.getEquipoId()).isEqualTo(equipo.getId());
        assertThat(recuperada.getUsuarioId()).isEqualTo(propietario.getId());
    }

    @Test
    public void colaboradorNoPuedeModificarTareaDeEquipo() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Título original", "Pendiente", "Trivial", "Low", 0);
        Long colaboradorId = colaborador.getId();

        assertThatThrownBy(() -> tareaService.modificarTareaEquipo(
                equipo.getId(), colaboradorId, tarea.getId(), "Cambio no autorizado"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("Solo el propietario o el coordinador puede modificar tareas de equipo");

        assertThat(tareaService.findById(tarea.getId()).getTitulo()).isEqualTo("Título original");
    }

    @Test
    public void propietarioPuedeEliminarTareaDeEquipo() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Tarea a eliminar", "Pendiente", "Trivial", "Low", 0);

        tareaService.eliminarTareaEquipo(equipo.getId(), propietario.getId(), tarea.getId());

        assertThat(tareaService.findById(tarea.getId())).isNull();
        assertThat(tareaService.tareasEquipo(equipo.getId(), propietario.getId())).isEmpty();
    }

    @Test
    public void coordinadorNoPuedeEliminarTareasDeEquipo() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);
        Long coordinadorId = coordinador.getId();
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinadorId);
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinador.getId());
        TareaData tareaPropietario = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Tarea del propietario", "Pendiente", "Trivial", "Low", 0);
        TareaData tareaCoordinador = tareaService.nuevaTareaEquipo(
                equipo.getId(), coordinadorId, "Tarea del coordinador", "Pendiente", "Trivial", "Low", 0);

        assertThatThrownBy(() -> tareaService.eliminarTareaEquipo(
                equipo.getId(), coordinadorId, tareaPropietario.getId()))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("Solo el propietario puede eliminar tareas de equipo");

        assertThat(tareaService.findById(tareaPropietario.getId())).isNotNull();
        assertThat(tareaService.findById(tareaCoordinador.getId())).isNotNull();
        assertThat(tareaService.tareasEquipo(equipo.getId(), coordinadorId))
                .extracting(TareaData::getId)
                .containsExactly(tareaPropietario.getId(), tareaCoordinador.getId());
    }

    @Test
    public void colaboradorNoPuedeEliminarTareaDeEquipo() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Tarea compartida", "Pendiente", "Trivial", "Low", 0);
        Long colaboradorId = colaborador.getId();

        assertThatThrownBy(() -> tareaService.eliminarTareaEquipo(
                equipo.getId(), colaboradorId, tarea.getId()))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("Solo el propietario puede eliminar tareas de equipo");

        assertThat(tareaService.findById(tarea.getId())).isNotNull();
        assertThat(tareaService.tareasEquipo(equipo.getId(), propietario.getId()))
                .extracting(TareaData::getId).containsExactly(tarea.getId());
    }

    @Test
    public void buscarTareasIgnorandoEspaciosExteriores() {
        // GIVEN: un usuario con una tarea titulada "Lavar coche"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN: buscamos con espacios alrededor del término
        List<TareaData> tareas = tareaService.buscarTareasUsuario(usuarioId, "  coche  ");

        // THEN: encontramos la tarea sin tener en cuenta esos espacios
        assertThat(tareas).extracting(TareaData::getTitulo).containsExactly("Lavar coche");
    }

    @Test
    public void buscarTareasConConsultaNula() {
        // GIVEN: un usuario existente
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN y THEN: una consulta nula se rechaza de forma explícita
        assertThatThrownBy(() -> tareaService.buscarTareasUsuario(usuarioId, null))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("consulta");
    }

    @Test
    public void testNuevaTareaUsuario() {
        // GIVEN
        // Un usuario en la BD

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN
        // creamos una nueva tarea asociada al usuario,
        TareaData nuevaTarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 1 de MADS", "Pendiente", "Alta", "Low", 0);

        // THEN
        // al recuperar la lista de tareas del usuario, la nueva tarea
        // está en la lista de tareas del usuario.

        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);

        assertThat(tareas).hasSize(3);
        assertThat(tareas).contains(nuevaTarea);
    }

    @Test
    public void testBuscarTarea() {
        // GIVEN
        // Una tarea en la BD

        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN
        // recuperamos una tarea de la base de datos a partir de su ID,

        TareaData lavarCoche = tareaService.findById(tareaId);

        // THEN
        // los datos de la tarea recuperada son correctos.

        assertThat(lavarCoche).isNotNull();
        assertThat(lavarCoche.getTitulo()).isEqualTo("Lavar coche");
    }

    @Test
    public void testModificarTarea() {
        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // WHEN
        // modificamos la tarea correspondiente al identificador,

        tareaService.modificaTarea(tareaId, "Limpiar los cristales del coche", "Completada", "Alta", "Low", 0);

        // THEN
        // al buscar por el identificador en la base de datos se devuelve la tarea modificada

        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.getTitulo()).isEqualTo("Limpiar los cristales del coche");
        assertThat(tareaBD.getEstado()).isEqualTo("Completada");
        assertThat(tareaBD.getDificultad()).isEqualTo("Alta");
        assertThat(tareaBD.getPrioridad()).isEqualTo("Low");

        // y el usuario tiene también esa tarea modificada.
        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);
        assertThat(tareas).contains(tareaBD);
    }

    @Test
    public void testModificarTareaSinEstadoQuedaPendiente() {
        // GIVEN
        // Un usuario y una tarea en la BD con estado "Completada"

        Map<String, Long> ids = addUsuarioTareasBD();
        Long tareaId = ids.get("tareaId");
        tareaService.modificaTarea(tareaId, "Lavar la vajilla", "Completada", "Alta", "Low", 0);

        // WHEN
        // modificamos solo el título (estado null),
        tareaService.modificaTarea(tareaId, "Lavar la vajilla", null, "Alta", "Low", 0);

        // THEN
        // el estado vuelve al valor por defecto "Pendiente"
        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.getTitulo()).isEqualTo("Lavar la vajilla");
        assertThat(tareaBD.getEstado()).isEqualTo("Pendiente");
        assertThat(tareaBD.getDificultad()).isEqualTo("Alta");
    }

    @Test
    public void testModificarTareaConDificultadVaciaQuedaTrivial() {
        // GIVEN
        // Un usuario y una tarea en la BD con dificultad "Alta"

        Map<String, Long> ids = addUsuarioTareasBD();
        Long tareaId = ids.get("tareaId");
        tareaService.modificaTarea(tareaId, "Comprar pan", "Pendiente", "Alta", "Low", 0);

        // WHEN
        // modificamos la tarea con la dificultad en blanco,
        tareaService.modificaTarea(tareaId, "Comprar pan", "Pendiente", "   ", "Low", 0);

        // THEN
        // la dificultad vuelve al valor por defecto "Trivial"
        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.getTitulo()).isEqualTo("Comprar pan");
        assertThat(tareaBD.getDificultad()).isEqualTo("Trivial");
    }

    @Test
    public void testBorrarTarea() {
        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // WHEN
        // borramos la tarea correspondiente al identificador,

        tareaService.borraTarea(tareaId);

        // THEN
        // la tarea ya no está en la base de datos ni en las tareas del usuario.

        assertThat(tareaService.findById(tareaId)).isNull();

        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);
        assertThat(tareas).hasSize(1);
    }

    @Test
    public void asignarEtiquetaATarea(){

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        assertThat(tareaService.usuarioContieneTarea(usuarioId,tareaId)).isTrue();
    }

    @Test
    public void tareaSinEstadoQuedaPendiente(){

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN creamos una tarea sin estado (null),
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 2 de MADS", null, "Trivial", "Low", 0);

        // THEN la tarea se guarda con estado "Pendiente"
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getEstado()).isEqualTo("Pendiente");
    }

    @Test
    public void tareaConEstadoVacioQuedaPendiente(){

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 3 de MADS", "   ", "Alta", "Low", 0);

        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getEstado()).isEqualTo("Pendiente");
    }

    @Test
    public void tareaConEstadoIndicadoSeGuarda(){

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 4 de MADS", "Completada", "Moderada", "Low", 0);

        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getEstado()).isEqualTo("Completada");
    }

    @Test
    public void tareaSinDificultadQuedaTrivial(){

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN creamos una tarea sin dificultad (null),
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 5 de MADS", null, null, "Low", 0);

        // THEN la tarea se guarda con dificultad "Trivial"
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getDificultad()).isEqualTo("Trivial");
    }

    @Test
    public void tareaConDificultadVaciaQuedaTrivial(){

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 6 de MADS", "Pendiente", "   ", "Low", 0);

        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getDificultad()).isEqualTo("Trivial");
    }

    @Test
    public void tareaConDificultadIndicadoSeGuarda(){

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 7 de MADS", "Pendiente", "Alta", "Low", 0);

        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getDificultad()).isEqualTo("Alta");
    }

    @Test
    public void tareaConPrioridadIndicadoSeGuarda(){

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 8 de MADS", "Pendiente", "Alta", "High", 0);

        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getPrioridad()).isEqualTo("High");
    }
    @Test
    public void tareaSinPrioridadQuedaLow(){

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN creamos una tarea sin prioridad (null),
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 9 de MADS", "Pendiente", "Alta", null, 0);

        // THEN la tarea se guarda con prioridad "Low"
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getPrioridad()).isEqualTo("Low");
    }

    @Test
    public void tareaConPrioridadVaciaQuedaLow(){

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 10 de MADS", "Pendiente", "Alta", "   ", 0);

        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getPrioridad()).isEqualTo("Low");
    }


    @Test
    public void tareaDeEquipoSinPrioridadQuedaLow(){
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());

        // WHEN creamos una tarea de equipo sin prioridad (null),
        TareaData creada = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Trivial", null, 0);

        // THEN la tarea se guarda con prioridad "Low"
        TareaData recuperada = tareaService.findById(creada.getId());
        assertThat(recuperada.getPrioridad()).isEqualTo("Low");
    }

    @Test
    public void tareaConDuracionIndicadaQuedaGuardada(){
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 11 de MADS", "Pendiente", "Alta", "High", 120);

        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getDuracion()).isEqualTo(120);
    }

    @Test
    public void tareaConDuracionNegativaQuedaGuardadaComoCero(){
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 12 de MADS", "Pendiente", "Alta", "High", -30);

        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getDuracion()).isEqualTo(0);
    }
    @Test
    public void tareaConDuracionNulaQuedaGuardadaComoCero(){
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 13 de MADS", "Pendiente", "Alta", "High", null);

        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getDuracion()).isEqualTo(0);
    }

    @Test
    public void obtenerTableroTareasPersonalesAgrupadasPorEstado() {
        // GIVEN: un usuario con tareas personales en distintos estados y una tarea de equipo
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Estudiar Spring", "En progreso", "Moderada", "High", 60);
        EquipoData equipo = equipoService.crearEquipo("Proyecto Kanban", usuarioId);
        tareaService.nuevaTareaEquipo(equipo.getId(), usuarioId, "Tarea de equipo", "Cancelada", "Baja", "Low", 30);

        // WHEN: consultamos el tablero de tareas personales agrupadas por estado
        Map<String, List<TareaData>> tablero = tareaService.tareasUsuarioPorEstado(usuarioId);

        // THEN: existen las 4 columnas en orden, cada tarea personal está en su columna y no se incluyen tareas de equipo
        assertThat(tablero.keySet())
                .containsExactly("Pendiente", "En progreso", "Completada", "Cancelada");
        assertThat(tablero.get("Pendiente")).extracting(TareaData::getTitulo).containsExactly("Lavar coche");
        assertThat(tablero.get("En progreso")).extracting(TareaData::getTitulo).containsExactly("Estudiar Spring");
        assertThat(tablero.get("Completada")).extracting(TareaData::getTitulo).containsExactly("Renovar DNI");
        assertThat(tablero.get("Cancelada")).isEmpty();
    }

    @Test
    public void obtenerTableroTareasPersonalesDeUsuarioInexistenteLanzaExcepcion() {
        // GIVEN: un identificador de usuario que no existe
        Long usuarioInexistenteId = -1L;

        // WHEN / THEN: consultar su tablero lanza TareaServiceException
        assertThatThrownBy(() -> tareaService.tareasUsuarioPorEstado(usuarioInexistenteId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("Usuario " + usuarioInexistenteId + " no existe");
        assertThatThrownBy(() -> tareaService.tareasUsuarioPorEstado(null))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void crearTareaPersonalConEstadoEspecificoApareceEnSuColumnaDelTablero() {
        // GIVEN: un usuario existente
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN: creamos tareas con estados específicos (En progreso y Cancelada)
        TareaData enProgreso = tareaService.nuevaTareaUsuario(
                usuarioId, "Diseñar tablero", "En progreso", "Moderada", "High", 45);
        TareaData cancelada = tareaService.nuevaTareaUsuario(
                usuarioId, "Descartar prototipo", "Cancelada", "Baja", "Low", 15);

        // THEN: cada tarea aparece en la columna correspondiente con sus atributos
        Map<String, List<TareaData>> tablero = tareaService.tareasUsuarioPorEstado(usuarioId);
        assertThat(tablero.get("En progreso")).containsExactly(enProgreso);
        assertThat(tablero.get("En progreso").get(0).getDificultad()).isEqualTo("Moderada");
        assertThat(tablero.get("En progreso").get(0).getPrioridad()).isEqualTo("High");
        assertThat(tablero.get("En progreso").get(0).getDuracion()).isEqualTo(45);
        assertThat(tablero.get("Cancelada")).containsExactly(cancelada);
    }

    @Test
    public void cambiarEstadoDeTareaPersonalPersisteYLaMueveDeColumna() {
        // GIVEN: un usuario con una tarea personal con atributos definidos en estado Pendiente
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                usuarioId, "Preparar demo", "Pendiente", "Alta", "Critical", 90);

        // WHEN: cambiamos su estado a "En progreso"
        TareaData actualizada = tareaService.cambiarEstadoTarea(usuarioId, tarea.getId(), "En progreso");

        // THEN: el cambio persiste en BD, se mueve de columna y conserva el resto de atributos
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(actualizada.getEstado()).isEqualTo("En progreso");
        assertThat(tareaBD.getEstado()).isEqualTo("En progreso");
        assertThat(tareaBD.getTitulo()).isEqualTo("Preparar demo");
        assertThat(tareaBD.getDificultad()).isEqualTo("Alta");
        assertThat(tareaBD.getPrioridad()).isEqualTo("Critical");
        assertThat(tareaBD.getDuracion()).isEqualTo(90);

        Map<String, List<TareaData>> tablero = tareaService.tareasUsuarioPorEstado(usuarioId);
        assertThat(tablero.get("Pendiente")).doesNotContain(tareaBD);
        assertThat(tablero.get("En progreso")).containsExactly(tareaBD);
    }

    @Test
    public void cambiarEstadoDeTareaPersonalAEstadoInvalidoLanzaExcepcion() {
        // GIVEN: un usuario con una tarea personal en estado Pendiente
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // WHEN / THEN: intentar cambiar a un estado inválido, vacío o nulo lanza TareaServiceException
        assertThatThrownBy(() -> tareaService.cambiarEstadoTarea(usuarioId, tareaId, "Bloqueada"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("Estado de tarea no válido");
        assertThatThrownBy(() -> tareaService.cambiarEstadoTarea(usuarioId, tareaId, "   "))
                .isInstanceOf(TareaServiceException.class);
        assertThatThrownBy(() -> tareaService.cambiarEstadoTarea(usuarioId, tareaId, null))
                .isInstanceOf(TareaServiceException.class);

        // y el estado original se mantiene intacto en BD
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo("Pendiente");
    }

    @Test
    public void cambiarEstadoDeTareaInexistenteAjenaODeEquipoLanzaExcepcion() {
        // GIVEN: dos usuarios, una tarea personal del primero y una tarea de equipo
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaPersonalId = ids.get("tareaId");

        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro@ua");
        otro.setPassword("123");
        Long otroId = usuarioService.registrar(otro).getId();

        EquipoData equipo = equipoService.crearEquipo("Proyecto Kanban", usuarioId);
        TareaData tareaEquipo = tareaService.nuevaTareaEquipo(
                equipo.getId(), usuarioId, "Tarea compartida", "Pendiente", "Trivial", "Low", 0);

        // WHEN / THEN: tarea inexistente, ajena o de equipo lanzan TareaServiceException
        assertThatThrownBy(() -> tareaService.cambiarEstadoTarea(usuarioId, -1L, "Completada"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("No existe tarea");
        assertThatThrownBy(() -> tareaService.cambiarEstadoTarea(otroId, tareaPersonalId, "Completada"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea no pertenece al usuario");
        assertThatThrownBy(() -> tareaService.cambiarEstadoTarea(usuarioId, tareaEquipo.getId(), "Completada"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea pertenece a un equipo");

        assertThat(tareaService.findById(tareaPersonalId).getEstado()).isEqualTo("Pendiente");
        assertThat(tareaService.findById(tareaEquipo.getId()).getEstado()).isEqualTo("Pendiente");
    }

    @Test
    public void obtenerTableroTareasEquipoAgrupadasPorEstadoConResponsables() {
        // GIVEN: un equipo con propietario, colaborador y tareas en distintos estados y asignaciones
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);

        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);

        EquipoData equipo = equipoService.crearEquipo("Equipo Kanban", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());

        TareaData tPendiente = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Definir backlog", "Pendiente", "Baja", "Medium", 20, null);
        TareaData tEnProgreso = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Implementar vista", "En progreso", "Alta", "High", 90, colaborador.getId());
        TareaData tCancelada = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Descartar módulo", "Cancelada", "Trivial", "Low", 10, propietario.getId());

        // WHEN: consultamos el tablero de tareas del equipo como colaborador
        Map<String, List<TareaData>> tablero = tareaService.tareasEquipoPorEstado(equipo.getId(), colaborador.getId());

        // THEN: existen las 4 columnas en orden con cada tarea, sus atributos y su responsable asignado
        assertThat(tablero.keySet())
                .containsExactly("Pendiente", "En progreso", "Completada", "Cancelada");
        assertThat(tablero.get("Pendiente")).containsExactly(tPendiente);
        assertThat(tablero.get("Pendiente").get(0).getUsuarioId()).isNull();
        assertThat(tablero.get("En progreso")).containsExactly(tEnProgreso);
        assertThat(tablero.get("En progreso").get(0).getUsuarioId()).isEqualTo(colaborador.getId());
        assertThat(tablero.get("En progreso").get(0).getPrioridad()).isEqualTo("High");
        assertThat(tablero.get("Completada")).isEmpty();
        assertThat(tablero.get("Cancelada")).containsExactly(tCancelada);
        assertThat(tablero.get("Cancelada").get(0).getUsuarioId()).isEqualTo(propietario.getId());
    }

    @Test
    public void usuarioAjenoNoPuedeConsultarTableroTareasDeEquipo() {
        // GIVEN: un equipo con propietario y un usuario ajeno al equipo
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);

        UsuarioData ajeno = new UsuarioData();
        ajeno.setEmail("ajeno@ua");
        ajeno.setPassword("456");
        Long ajenoId = usuarioService.registrar(ajeno).getId();

        EquipoData equipo = equipoService.crearEquipo("Equipo Privado", propietario.getId());
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "Tarea interna", "Pendiente", "Baja", "Low", 0);

        // WHEN / THEN: el usuario ajeno recibe TareaServiceException al consultar el tablero
        assertThatThrownBy(() -> tareaService.tareasEquipoPorEstado(equipo.getId(), ajenoId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("El usuario no pertenece al equipo");
    }

    @Test
    public void propietarioYCoordinadorPuedenCambiarEstadoDeCualquierTareaDelEquipo() {
        // GIVEN: un equipo con propietario, coordinador, colaborador y una tarea asignada al colaborador
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);

        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);

        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("789");
        colaborador = usuarioService.registrar(colaborador);

        EquipoData equipo = equipoService.crearEquipo("Equipo Kanban", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinador.getId());
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinador.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());

        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Revisar PR", "Pendiente", "Alta", "High", 40, colaborador.getId());

        // WHEN: el propietario la mueve a "En progreso" y luego el coordinador la mueve a "Completada"
        tareaService.cambiarEstadoTareaEquipo(equipo.getId(), propietario.getId(), tarea.getId(), "En progreso");
        assertThat(tareaService.findById(tarea.getId()).getEstado()).isEqualTo("En progreso");

        TareaData completada = tareaService.cambiarEstadoTareaEquipo(
                equipo.getId(), coordinador.getId(), tarea.getId(), "Completada");

        // THEN: el cambio persiste, se refleja en el tablero y conserva título, atributos y responsable
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(completada.getEstado()).isEqualTo("Completada");
        assertThat(tareaBD.getEstado()).isEqualTo("Completada");
        assertThat(tareaBD.getTitulo()).isEqualTo("Revisar PR");
        assertThat(tareaBD.getDificultad()).isEqualTo("Alta");
        assertThat(tareaBD.getPrioridad()).isEqualTo("High");
        assertThat(tareaBD.getDuracion()).isEqualTo(40);
        assertThat(tareaBD.getUsuarioId()).isEqualTo(colaborador.getId());

        Map<String, List<TareaData>> tablero = tareaService.tareasEquipoPorEstado(equipo.getId(), propietario.getId());
        assertThat(tablero.get("Pendiente")).isEmpty();
        assertThat(tablero.get("En progreso")).isEmpty();
        assertThat(tablero.get("Completada")).containsExactly(tareaBD);
    }

    @Test
    public void colaboradorPuedeCambiarEstadoDeTareaDeEquipoAsignadaAElMismo() {
        // GIVEN: un equipo con un propietario, un colaborador y una tarea asignada al colaborador
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);

        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);

        EquipoData equipo = equipoService.crearEquipo("Equipo Kanban", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());

        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Desarrollar endpoint", "Pendiente", "Moderada", "Medium", 60, colaborador.getId());

        // WHEN: el colaborador cambia el estado de su propia tarea a "En progreso"
        TareaData actualizada = tareaService.cambiarEstadoTareaEquipo(
                equipo.getId(), colaborador.getId(), tarea.getId(), "En progreso");

        // THEN: el nuevo estado persiste en BD y la tarea aparece en la columna "En progreso"
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(actualizada.getEstado()).isEqualTo("En progreso");
        assertThat(tareaBD.getEstado()).isEqualTo("En progreso");
        assertThat(tareaBD.getUsuarioId()).isEqualTo(colaborador.getId());

        Map<String, List<TareaData>> tablero = tareaService.tareasEquipoPorEstado(equipo.getId(), colaborador.getId());
        assertThat(tablero.get("Pendiente")).isEmpty();
        assertThat(tablero.get("En progreso")).containsExactly(tareaBD);
    }

    @Test
    public void colaboradorNoPuedeCambiarEstadoDeTareasAjenasOSinAsignar() {
        // GIVEN: un equipo con propietario, colaborador, una tarea del propietario y una tarea sin asignar
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);

        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        Long colaboradorId = usuarioService.registrar(colaborador).getId();

        EquipoData equipo = equipoService.crearEquipo("Equipo Kanban", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaboradorId);

        TareaData tareaAjena = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Tarea del propietario", "Pendiente", "Baja", "Low", 0, propietario.getId());
        TareaData tareaSinAsignar = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Tarea libre", "Pendiente", "Baja", "Low", 0, null);

        // WHEN / THEN: el colaborador no puede cambiar el estado de ninguna de las dos
        assertThatThrownBy(() -> tareaService.cambiarEstadoTareaEquipo(
                equipo.getId(), colaboradorId, tareaAjena.getId(), "Completada"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("Solo puedes cambiar el estado de tus propias tareas de equipo");
        assertThatThrownBy(() -> tareaService.cambiarEstadoTareaEquipo(
                equipo.getId(), colaboradorId, tareaSinAsignar.getId(), "En progreso"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("Solo puedes cambiar el estado de tus propias tareas de equipo");

        assertThat(tareaService.findById(tareaAjena.getId()).getEstado()).isEqualTo("Pendiente");
        assertThat(tareaService.findById(tareaSinAsignar.getId()).getEstado()).isEqualTo("Pendiente");
    }

    @Test
    public void cambiarEstadoTareaEquipoConEstadoInvalidoODeOtroEquipoLanzaExcepcion() {
        // GIVEN: dos equipos distintos con sus respectivos propietarios y tareas
        UsuarioData propietarioUno = new UsuarioData();
        propietarioUno.setEmail("propietario-uno@ua");
        propietarioUno.setPassword("123");
        Long propietarioUnoId = usuarioService.registrar(propietarioUno).getId();

        UsuarioData propietarioDos = new UsuarioData();
        propietarioDos.setEmail("propietario-dos@ua");
        propietarioDos.setPassword("456");
        Long propietarioDosId = usuarioService.registrar(propietarioDos).getId();

        EquipoData equipoUno = equipoService.crearEquipo("Equipo Uno", propietarioUnoId);
        EquipoData equipoDos = equipoService.crearEquipo("Equipo Dos", propietarioDosId);

        TareaData tareaUno = tareaService.nuevaTareaEquipo(
                equipoUno.getId(), propietarioUnoId, "Tarea Uno", "Pendiente", "Baja", "Low", 0);
        TareaData tareaDos = tareaService.nuevaTareaEquipo(
                equipoDos.getId(), propietarioDosId, "Tarea Dos", "Pendiente", "Baja", "Low", 0);

        // WHEN / THEN: un estado inválido o una tarea de otro equipo lanzan TareaServiceException
        assertThatThrownBy(() -> tareaService.cambiarEstadoTareaEquipo(
                equipoUno.getId(), propietarioUnoId, tareaUno.getId(), "En revisión"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("Estado de tarea no válido");
        assertThatThrownBy(() -> tareaService.cambiarEstadoTareaEquipo(
                equipoUno.getId(), propietarioUnoId, tareaUno.getId(), null))
                .isInstanceOf(TareaServiceException.class);
        assertThatThrownBy(() -> tareaService.cambiarEstadoTareaEquipo(
                equipoUno.getId(), propietarioUnoId, tareaDos.getId(), "Completada"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea no pertenece al equipo");

        assertThat(tareaService.findById(tareaUno.getId()).getEstado()).isEqualTo("Pendiente");
        assertThat(tareaService.findById(tareaDos.getId()).getEstado()).isEqualTo("Pendiente");
    }

    @Test
    public void tableroMantieneOrdenEnColumnasYCoherenciaConListadoTrasCambiarEstado() {
        // GIVEN: un usuario con varias tareas en la misma columna (addUsuarioTareasBD crea "Lavar coche" [Pendiente] y "Renovar DNI" [Completada])
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long lavarCocheId = ids.get("tareaId");
        TareaData tarea2 = tareaService.nuevaTareaUsuario(usuarioId, "Comprar pan", "Pendiente", "Trivial", "Low", 10);
        TareaData tarea3 = tareaService.nuevaTareaUsuario(usuarioId, "Hacer deporte", "Pendiente", "Baja", "Medium", 45);

        // WHEN: movemos "Lavar coche" de Pendiente a Completada
        tareaService.cambiarEstadoTarea(usuarioId, lavarCocheId, "Completada");

        // THEN: las columnas con múltiples tareas mantienen el orden por ID y coinciden con el listado
        Map<String, List<TareaData>> tablero = tareaService.tareasUsuarioPorEstado(usuarioId);
        List<TareaData> listado = tareaService.allTareasUsuario(usuarioId);

        assertThat(tablero.get("Pendiente"))
                .extracting(TareaData::getTitulo)
                .containsExactly("Comprar pan", "Hacer deporte");
        assertThat(tablero.get("Completada"))
                .extracting(TareaData::getTitulo)
                .containsExactly("Lavar coche", "Renovar DNI");

        List<TareaData> todasEnTablero = tablero.values().stream()
                .flatMap(List::stream)
                .collect(java.util.stream.Collectors.toList());
        assertThat(todasEnTablero).containsExactlyInAnyOrderElementsOf(listado);
        assertThat(listado)
                .filteredOn(t -> t.getId().equals(lavarCocheId))
                .extracting(TareaData::getEstado)
                .containsExactly("Completada");
    }

    @Test
    public void buscarTareasPersonalesPorEstadoFiltraYConservaLasCuatroColumnas() {
        // GIVEN: un usuario con tareas en distintos estados, algunas coincidentes con el término "coche"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Revisar coche en taller", "En progreso", "Moderada", "High", 60);
        tareaService.nuevaTareaUsuario(usuarioId, "Vender coche viejo", "Cancelada", "Alta", "Low", 30);

        // WHEN: buscamos "  COCHE  " en el tablero personal
        Map<String, List<TareaData>> tablero = tareaService.buscarTareasUsuarioPorEstado(usuarioId, "  COCHE  ");

        // THEN: se conservan las 4 columnas en orden y solo aparecen las tareas coincidentes
        assertThat(tablero.keySet())
                .containsExactly("Pendiente", "En progreso", "Completada", "Cancelada");
        assertThat(tablero.get("Pendiente")).extracting(TareaData::getTitulo).containsExactly("Lavar coche");
        assertThat(tablero.get("En progreso")).extracting(TareaData::getTitulo).containsExactly("Revisar coche en taller");
        assertThat(tablero.get("Completada")).isEmpty();
        assertThat(tablero.get("Cancelada")).extracting(TareaData::getTitulo).containsExactly("Vender coche viejo");

        assertThatThrownBy(() -> tareaService.buscarTareasUsuarioPorEstado(usuarioId, null))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("consulta");
    }

    @Test
    public void tareasEquipoAsignadasPorEquipoVacioCuandoUsuarioNoTieneTareasDeEquipo() {
        // GIVEN: un usuario con tareas personales que pertenece a un equipo sin tareas asignadas a él
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        equipoService.crearEquipo("Equipo Sin Tareas", usuarioId);

        // WHEN: consultamos las tareas de equipo asignadas agrupadas por equipo
        Map<EquipoData, List<TareaData>> tareasEquipo = tareaService.tareasEquipoAsignadasPorEquipo(usuarioId);

        // THEN: el mapa de tareas de equipo está vacío y las tareas personales siguen intactas
        assertThat(tareasEquipo).isEmpty();
        assertThat(tareaService.allTareasUsuario(usuarioId))
                .extracting(TareaData::getTitulo)
                .containsExactly("Lavar coche", "Renovar DNI");
    }

    @Test
    public void tareasEquipoAsignadasPorEquipoDeUsuarioInexistenteONuloLanzaExcepcion() {
        // GIVEN: un identificador de usuario que no existe
        Long usuarioInexistenteId = -1L;

        // WHEN / THEN: consultar tareas de equipo asignadas lanza TareaServiceException
        assertThatThrownBy(() -> tareaService.tareasEquipoAsignadasPorEquipo(usuarioInexistenteId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("Usuario " + usuarioInexistenteId + " no existe");
        assertThatThrownBy(() -> tareaService.tareasEquipoAsignadasPorEquipo(null))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void tareasEquipoAsignadasAgrupadasYOrdenadasEnMultiplesEquipos() {
        // GIVEN: un usuario con tareas asignadas en dos equipos creados en orden inverso al alfabético
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("usuario@ua");
        usuario.setPassword("123");
        Long usuarioId = usuarioService.registrar(usuario).getId();

        EquipoData equipoZeta = equipoService.crearEquipo("Equipo Zeta", usuarioId);
        EquipoData equipoAlfa = equipoService.crearEquipo("Equipo Alfa", usuarioId);

        TareaData zeta1 = tareaService.nuevaTareaEquipo(
                equipoZeta.getId(), usuarioId, "Configurar CI", "En progreso", "Alta", "High", 60, usuarioId);
        TareaData alfa1 = tareaService.nuevaTareaEquipo(
                equipoAlfa.getId(), usuarioId, "Diseñar BD", "Pendiente", "Moderada", "Critical", 90, usuarioId);
        TareaData alfa2 = tareaService.nuevaTareaEquipo(
                equipoAlfa.getId(), usuarioId, "Documentar API", "Completada", "Baja", "Low", 30, usuarioId);

        // WHEN: consultamos las tareas de equipo asignadas agrupadas por equipo
        Map<EquipoData, List<TareaData>> agrupadas = tareaService.tareasEquipoAsignadasPorEquipo(usuarioId);

        // THEN: los equipos aparecen ordenados alfabéticamente y cada grupo mantiene sus tareas y atributos
        assertThat(agrupadas.keySet())
                .extracting(EquipoData::getNombre)
                .containsExactly("Equipo Alfa", "Equipo Zeta");

        List<TareaData> tareasAlfa = agrupadas.get(equipoAlfa);
        assertThat(tareasAlfa).extracting(TareaData::getId).containsExactly(alfa1.getId(), alfa2.getId());
        assertThat(tareasAlfa.get(0).getTitulo()).isEqualTo("Diseñar BD");
        assertThat(tareasAlfa.get(0).getEstado()).isEqualTo("Pendiente");
        assertThat(tareasAlfa.get(0).getDificultad()).isEqualTo("Moderada");
        assertThat(tareasAlfa.get(0).getPrioridad()).isEqualTo("Critical");
        assertThat(tareasAlfa.get(0).getDuracion()).isEqualTo(90);
        assertThat(tareasAlfa.get(0).getEquipoId()).isEqualTo(equipoAlfa.getId());
        assertThat(tareasAlfa.get(0).getUsuarioId()).isEqualTo(usuarioId);

        List<TareaData> tareasZeta = agrupadas.get(equipoZeta);
        assertThat(tareasZeta).extracting(TareaData::getId).containsExactly(zeta1.getId());
        assertThat(tareasZeta.get(0).getTitulo()).isEqualTo("Configurar CI");
        assertThat(tareasZeta.get(0).getEstado()).isEqualTo("En progreso");
        assertThat(tareasZeta.get(0).getEquipoId()).isEqualTo(equipoZeta.getId());
    }

    @Test
    public void tareasEquipoAsignadasExcluyeTareasSinAsignarDeOtrosUsuariosYPersonales() {
        // GIVEN: dos miembros en un equipo con tareas personales, sin asignar, ajenas y asignadas al usuario actual
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("usuario@ua");
        usuario.setPassword("123");
        Long usuarioId = usuarioService.registrar(usuario).getId();

        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro@ua");
        otro.setPassword("456");
        Long otroId = usuarioService.registrar(otro).getId();

        EquipoData equipo = equipoService.crearEquipo("Equipo Backend", usuarioId);
        equipoService.añadirUsuarioAEquipo(equipo.getId(), otroId);

        tareaService.nuevaTareaUsuario(usuarioId, "Tarea personal", "Pendiente", "Trivial", "Low", 10);
        tareaService.nuevaTareaEquipo(equipo.getId(), usuarioId, "Tarea sin asignar", "Pendiente", "Baja", "Low", 15, null);
        tareaService.nuevaTareaEquipo(equipo.getId(), usuarioId, "Tarea de otro miembro", "En progreso", "Alta", "High", 45, otroId);
        TareaData tareaPropia = tareaService.nuevaTareaEquipo(
                equipo.getId(), usuarioId, "Tarea asignada al usuario", "Pendiente", "Moderada", "Medium", 30, usuarioId);

        // WHEN: consultamos las tareas de equipo asignadas al usuario actual
        Map<EquipoData, List<TareaData>> agrupadas = tareaService.tareasEquipoAsignadasPorEquipo(usuarioId);

        // THEN: solo aparece la tarea de equipo asignada al usuario actual
        assertThat(agrupadas).containsOnlyKeys(equipo);
        assertThat(agrupadas.get(equipo))
                .extracting(TareaData::getId)
                .containsExactly(tareaPropia.getId());
    }

    @Test
    public void equiposSinTareasAsignadasAlUsuarioNoAparecenEnElMapa() {
        // GIVEN: un usuario que pertenece a tres equipos, pero solo tiene tareas asignadas en dos de ellos
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("usuario@ua");
        usuario.setPassword("123");
        Long usuarioId = usuarioService.registrar(usuario).getId();

        UsuarioData companero = new UsuarioData();
        companero.setEmail("companero@ua");
        companero.setPassword("456");
        Long companeroId = usuarioService.registrar(companero).getId();

        EquipoData equipoUno = equipoService.crearEquipo("Equipo Uno", usuarioId);
        EquipoData equipoDos = equipoService.crearEquipo("Equipo Dos", usuarioId);
        EquipoData equipoTres = equipoService.crearEquipo("Equipo Tres", usuarioId);
        equipoService.añadirUsuarioAEquipo(equipoTres.getId(), companeroId);

        tareaService.nuevaTareaEquipo(equipoUno.getId(), usuarioId, "Tarea en Uno", "Pendiente", "Baja", "Low", 20, usuarioId);
        tareaService.nuevaTareaEquipo(equipoDos.getId(), usuarioId, "Tarea en Dos", "En progreso", "Moderada", "Medium", 40, usuarioId);
        tareaService.nuevaTareaEquipo(equipoTres.getId(), usuarioId, "Tarea sin asignar en Tres", "Pendiente", "Trivial", "Low", 10, null);
        tareaService.nuevaTareaEquipo(equipoTres.getId(), usuarioId, "Tarea del companero en Tres", "Pendiente", "Alta", "High", 30, companeroId);

        // WHEN: consultamos las tareas de equipo asignadas al usuario
        Map<EquipoData, List<TareaData>> agrupadas = tareaService.tareasEquipoAsignadasPorEquipo(usuarioId);

        // THEN: Equipo Tres no aparece como bloque vacío en el mapa
        assertThat(agrupadas.keySet())
                .extracting(EquipoData::getNombre)
                .containsExactly("Equipo Dos", "Equipo Uno");
        assertThat(agrupadas).doesNotContainKey(equipoTres);
    }

    @Test
    public void desasignarTareaDeEquipoLaEliminaDeTareasAsignadasDelUsuario() {
        // GIVEN: un usuario con una tarea asignada en un equipo
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("usuario@ua");
        usuario.setPassword("123");
        Long usuarioId = usuarioService.registrar(usuario).getId();

        EquipoData equipo = equipoService.crearEquipo("Equipo QA", usuarioId);
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), usuarioId, "Escribir tests", "Pendiente", "Baja", "Medium", 25, usuarioId);

        assertThat(tareaService.tareasEquipoAsignadasPorEquipo(usuarioId)).containsKey(equipo);

        // WHEN: desasignamos la tarea del usuario
        tareaService.asignarTareaEquipo(equipo.getId(), usuarioId, tarea.getId(), null);

        // THEN: la tarea y el bloque del equipo desaparecen de sus tareas de equipo asignadas
        assertThat(tareaService.tareasEquipoAsignadasPorEquipo(usuarioId)).isEmpty();
    }

    @Test
    public void reasignarTareaDeEquipoAOtroMiembroActualizaAmbasVistasDeTareasAsignadas() {
        // GIVEN: un equipo con propietario y colaborador, con una tarea asignada inicialmente al propietario
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        Long propietarioId = usuarioService.registrar(propietario).getId();

        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        Long colaboradorId = usuarioService.registrar(colaborador).getId();

        EquipoData equipo = equipoService.crearEquipo("Equipo Frontend", propietarioId);
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaboradorId);

        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietarioId, "Maquetar vista", "Pendiente", "Moderada", "High", 50, propietarioId);

        assertThat(tareaService.tareasEquipoAsignadasPorEquipo(propietarioId).get(equipo))
                .extracting(TareaData::getId).containsExactly(tarea.getId());
        assertThat(tareaService.tareasEquipoAsignadasPorEquipo(colaboradorId)).isEmpty();

        // WHEN: reasignamos la tarea al colaborador
        tareaService.asignarTareaEquipo(equipo.getId(), propietarioId, tarea.getId(), colaboradorId);

        // THEN: desaparece del propietario y aparece en las tareas de equipo asignadas del colaborador
        assertThat(tareaService.tareasEquipoAsignadasPorEquipo(propietarioId)).isEmpty();
        assertThat(tareaService.tareasEquipoAsignadasPorEquipo(colaboradorId).get(equipo))
                .extracting(TareaData::getId).containsExactly(tarea.getId());
    }

    @Test
    public void eliminarTareaDeEquipoLaEliminaDeTareasAsignadasDelUsuario() {
        // GIVEN: un equipo con propietario y una tarea asignada al propio propietario
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        Long propietarioId = usuarioService.registrar(propietario).getId();

        EquipoData equipo = equipoService.crearEquipo("Equipo DevOps", propietarioId);
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietarioId, "Desplegar entorno", "Pendiente", "Alta", "Critical", 60, propietarioId);

        assertThat(tareaService.tareasEquipoAsignadasPorEquipo(propietarioId).get(equipo))
                .extracting(TareaData::getId).containsExactly(tarea.getId());

        // WHEN: el propietario elimina la tarea del equipo
        tareaService.eliminarTareaEquipo(equipo.getId(), propietarioId, tarea.getId());

        // THEN: la tarea desaparece de las tareas de equipo asignadas del usuario
        assertThat(tareaService.tareasEquipoAsignadasPorEquipo(propietarioId)).isEmpty();
    }

    @Test
    public void usuarioEliminadoDeEquipoNoVeTareasDeEseEquipoEnSusTareasAsignadas() {
        // GIVEN: un colaborador asignado a una tarea en un equipo del que luego es eliminado
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        Long propietarioId = usuarioService.registrar(propietario).getId();

        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        Long colaboradorId = usuarioService.registrar(colaborador).getId();

        EquipoData equipo = equipoService.crearEquipo("Equipo Seguridad", propietarioId);
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaboradorId);

        tareaService.nuevaTareaEquipo(
                equipo.getId(), propietarioId, "Revisar permisos", "Pendiente", "Alta", "High", 40, colaboradorId);

        assertThat(tareaService.tareasEquipoAsignadasPorEquipo(colaboradorId)).containsKey(equipo);

        // WHEN: el propietario elimina al colaborador del equipo
        equipoService.eliminarMiembroDeEquipo(equipo.getId(), propietarioId, colaboradorId);

        // THEN: las tareas de ese equipo ya no aparecen en las tareas asignadas del usuario
        assertThat(tareaService.tareasEquipoAsignadasPorEquipo(colaboradorId)).isEmpty();
    }

    @Test
    public void buscarTareasEquipoAsignadasPorEquipoFiltraYOcultaEquiposSinCoincidencias() {
        // GIVEN: un usuario con tareas de equipo asignadas en dos equipos distintos
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("usuario@ua");
        usuario.setPassword("123");
        Long usuarioId = usuarioService.registrar(usuario).getId();

        EquipoData equipoApi = equipoService.crearEquipo("Equipo API", usuarioId);
        EquipoData equipoMovil = equipoService.crearEquipo("Equipo Movil", usuarioId);

        tareaService.nuevaTareaEquipo(equipoApi.getId(), usuarioId, "Diseñar endpoint login", "Pendiente", "Alta", "High", 45, usuarioId);
        tareaService.nuevaTareaEquipo(equipoApi.getId(), usuarioId, "Optimizar consultas", "En progreso", "Moderada", "Medium", 30, usuarioId);
        tareaService.nuevaTareaEquipo(equipoMovil.getId(), usuarioId, "Actualizar iconos", "Pendiente", "Baja", "Low", 15, usuarioId);

        // WHEN: buscamos con espacios exteriores y mayúsculas el término "  LOGIN  "
        Map<EquipoData, List<TareaData>> filtradas =
                tareaService.buscarTareasEquipoAsignadasPorEquipo(usuarioId, "  LOGIN  ");

        // THEN: solo aparece el equipo con coincidencias y las tareas que coinciden; término nulo lanza excepción
        assertThat(filtradas).containsOnlyKeys(equipoApi);
        assertThat(filtradas.get(equipoApi))
                .extracting(TareaData::getTitulo)
                .containsExactly("Diseñar endpoint login");

        assertThatThrownBy(() -> tareaService.buscarTareasEquipoAsignadasPorEquipo(usuarioId, null))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("consulta");
    }

    @Test
    public void crearTareaPersonalConFechaLimiteLaGuardaEnBD() {
        // GIVEN: un usuario registrado
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN: creamos una tarea personal indicando una fecha límite
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica",
                "Pendiente", "Alta", "High", 120, LocalDate.of(2026, 12, 15));

        // THEN: la fecha límite se guarda en la BD y se recupera en el DTO
        assertThat(tareaService.findById(tarea.getId()).getFechaLimite())
                .isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    public void modificarFechaLimiteDeTareaPersonalLaActualizaEnBD() {
        // GIVEN: un usuario con una tarea personal con fecha límite
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica",
                "Pendiente", "Alta", "High", 120, LocalDate.of(2026, 12, 15));

        // WHEN: modificamos la tarea indicando una nueva fecha límite
        tareaService.modificaTarea(tarea.getId(), "Entregar práctica",
                "Pendiente", "Alta", "High", 120, LocalDate.of(2027, 1, 10));

        // THEN: la nueva fecha límite se guarda en la BD
        assertThat(tareaService.findById(tarea.getId()).getFechaLimite())
                .isEqualTo(LocalDate.of(2027, 1, 10));
    }

    @Test
    public void calendarioMensualMuestraTareaPersonalEnElDiaDeSuFechaLimite() {
        // GIVEN: un usuario con dos tareas sin fecha y una tarea personal con fecha límite
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica",
                "Pendiente", "Alta", "High", 120, LocalDate.of(2026, 12, 15));

        // WHEN: consultamos el calendario de diciembre de 2026
        Map<LocalDate, List<TareaData>> calendario =
                tareaService.tareasCalendarioUsuario(usuarioId, YearMonth.of(2026, 12));

        // THEN: la tarea aparece en el día de su fecha límite
        assertThat(calendario.get(LocalDate.of(2026, 12, 15)))
                .extracting(TareaData::getTitulo)
                .containsExactly("Entregar práctica");
    }

    @Test
    public void calendarioMensualSoloMuestraTareasDelMesConsultado() {
        // GIVEN: un usuario con una tarea en diciembre de 2026 y otra en enero de 2027
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica",
                "Pendiente", "Alta", "High", 120, LocalDate.of(2026, 12, 15));
        tareaService.nuevaTareaUsuario(usuarioId, "Preparar examen",
                "Pendiente", "Moderada", "Medium", 60, LocalDate.of(2027, 1, 10));

        // WHEN: consultamos los calendarios de diciembre, enero y noviembre
        Map<LocalDate, List<TareaData>> diciembre =
                tareaService.tareasCalendarioUsuario(usuarioId, YearMonth.of(2026, 12));
        Map<LocalDate, List<TareaData>> enero =
                tareaService.tareasCalendarioUsuario(usuarioId, YearMonth.of(2027, 1));
        Map<LocalDate, List<TareaData>> noviembre =
                tareaService.tareasCalendarioUsuario(usuarioId, YearMonth.of(2026, 11));

        // THEN: cada mes solo contiene sus tareas y un mes sin tareas está vacío
        assertThat(diciembre.keySet()).containsExactly(LocalDate.of(2026, 12, 15));
        assertThat(enero.keySet()).containsExactly(LocalDate.of(2027, 1, 10));
        assertThat(noviembre).isEmpty();
    }

    @Test
    public void calendarioMensualIncluyeTareasDeLosEquiposDelUsuario() {
        // GIVEN: un usuario propietario de un equipo con una tarea de equipo con fecha límite
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        EquipoData equipo = equipoService.crearEquipo("Equipo calendario", usuarioId);
        tareaService.nuevaTareaEquipo(equipo.getId(), usuarioId, "Reunión de equipo",
                "En progreso", "Baja", "Medium", 60, usuarioId, LocalDate.of(2026, 12, 20));

        // WHEN: consultamos el calendario de diciembre de 2026
        Map<LocalDate, List<TareaData>> calendario =
                tareaService.tareasCalendarioUsuario(usuarioId, YearMonth.of(2026, 12));

        // THEN: la tarea de equipo aparece en su día identificada con el equipo
        assertThat(calendario.get(LocalDate.of(2026, 12, 20)))
                .extracting(TareaData::getTitulo, TareaData::getEquipoId)
                .containsExactly(tuple("Reunión de equipo", equipo.getId()));
    }

    @Test
    public void modificarFechaLimiteDeTareaDeEquipoLaActualizaEnBD() {
        // GIVEN: un usuario propietario de un equipo con una tarea de equipo con fecha límite
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        EquipoData equipo = equipoService.crearEquipo("Equipo calendario", usuarioId);
        TareaData tarea = tareaService.nuevaTareaEquipo(equipo.getId(), usuarioId, "Reunión de equipo",
                "En progreso", "Baja", "Medium", 60, usuarioId, LocalDate.of(2026, 12, 20));

        // WHEN: el propietario modifica la tarea indicando una nueva fecha límite
        tareaService.modificarTareaEquipo(equipo.getId(), usuarioId, tarea.getId(), "Reunión de equipo",
                "En progreso", "Baja", "Medium", 60, usuarioId, LocalDate.of(2027, 1, 5));

        // THEN: la nueva fecha límite se guarda en la BD
        assertThat(tareaService.findById(tarea.getId()).getFechaLimite())
                .isEqualTo(LocalDate.of(2027, 1, 5));
    }

    @Test
    public void consultarCalendarioConMesNuloOUsuarioNuloOInexistenteLanzaExcepcion() {
        // GIVEN: un usuario registrado
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN / THEN: un mes nulo se rechaza
        assertThatThrownBy(() -> tareaService.tareasCalendarioUsuario(usuarioId, null))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("mes");

        // WHEN / THEN: un usuario nulo se rechaza
        assertThatThrownBy(() -> tareaService.tareasCalendarioUsuario(null, YearMonth.of(2026, 12)))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("usuario");

        // WHEN / THEN: un usuario inexistente se rechaza
        assertThatThrownBy(() -> tareaService.tareasCalendarioUsuario(usuarioId + 1000, YearMonth.of(2026, 12)))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("no existe");
    }

    @Test
    public void obtenerTareasPersonalesSinFechaLimite() {
        // GIVEN: un usuario con dos tareas sin fecha y una tarea personal con fecha límite
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica",
                "Pendiente", "Alta", "High", 120, LocalDate.of(2026, 12, 15));

        // WHEN: consultamos las tareas sin fecha del usuario
        List<TareaData> sinFecha = tareaService.tareasSinFechaUsuario(usuarioId);

        // THEN: solo aparecen las tareas sin fecha límite
        assertThat(sinFecha).extracting(TareaData::getTitulo)
                .containsExactly("Lavar coche", "Renovar DNI");
    }

    @Test
    public void crearTareaPersonalConTituloYDescripcionSeGuardaEnBD() {
        // GIVEN: un usuario registrado en la BD
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN: creamos una tarea personal con título y descripción
        TareaData creada = tareaService.nuevaTareaUsuario(
                usuarioId,
                "Estudiar patrones de diseño",
                "Pendiente",
                "Moderada",
                "High",
                90,
                LocalDate.of(2026, 12, 20),
                "Repasar Factory, Strategy y Observer con ejemplos prácticos.");

        // THEN: la descripción queda persistida en BD y asociada a la tarea
        TareaData tareaBD = tareaService.findById(creada.getId());
        assertThat(creada.getDescripcion())
                .isEqualTo("Repasar Factory, Strategy y Observer con ejemplos prácticos.");
        assertThat(tareaBD).isNotNull();
        assertThat(tareaBD.getTitulo()).isEqualTo("Estudiar patrones de diseño");
        assertThat(tareaBD.getDescripcion())
                .isEqualTo("Repasar Factory, Strategy y Observer con ejemplos prácticos.");
        assertThat(tareaService.allTareasUsuario(usuarioId))
                .filteredOn(t -> t.getId().equals(creada.getId()))
                .extracting(TareaData::getDescripcion)
                .containsExactly("Repasar Factory, Strategy y Observer con ejemplos prácticos.");
    }

    @Test
    public void crearTareaPersonalSinDescripcionOConEspaciosQuedaSinDescripcion() {
        // GIVEN: un usuario registrado en la BD
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN: creamos tareas con descripción nula, vacía y solo con espacios
        TareaData conNula = tareaService.nuevaTareaUsuario(
                usuarioId, "Tarea sin descripcion", "Pendiente", "Trivial", "Low", 10, null, null);
        TareaData conVacia = tareaService.nuevaTareaUsuario(
                usuarioId, "Tarea descripcion vacia", "Pendiente", "Trivial", "Low", 10, null, "");
        TareaData conEspacios = tareaService.nuevaTareaUsuario(
                usuarioId, "Tarea solo espacios", "Pendiente", "Trivial", "Low", 10, null, "   \n\t  ");

        // THEN: las tres tareas se crean correctamente y quedan sin descripción (null)
        assertThat(tareaService.findById(conNula.getId()).getDescripcion()).isNull();
        assertThat(tareaService.findById(conVacia.getId()).getDescripcion()).isNull();
        assertThat(tareaService.findById(conEspacios.getId()).getDescripcion()).isNull();
    }

    @Test
    public void consultarDetalleDeTareaPersonalDevuelveSuDescripcionPersistida() {
        // GIVEN: un usuario con una tarea personal que tiene descripción
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData creada = tareaService.nuevaTareaUsuario(
                usuarioId, "Preparar exposición", "En progreso", "Alta", "High", 45,
                LocalDate.of(2026, 12, 22), "Revisar diapositivas y ensayar tiempos.");

        // WHEN: el propietario consulta el detalle de su tarea
        TareaData detalle = tareaService.obtenerTareaUsuario(usuarioId, creada.getId());

        // THEN: se devuelven todos los datos de la tarea incluida su descripción persistida
        assertThat(detalle.getId()).isEqualTo(creada.getId());
        assertThat(detalle.getTitulo()).isEqualTo("Preparar exposición");
        assertThat(detalle.getDescripcion()).isEqualTo("Revisar diapositivas y ensayar tiempos.");
        assertThat(detalle.getEstado()).isEqualTo("En progreso");
        assertThat(detalle.getDuracion()).isEqualTo(45);
    }

    @Test
    public void modificarDescripcionDeTareaPersonalSustituyeLaAnterior() {
        // GIVEN: una tarea personal existente con una descripción inicial
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        LocalDate fechaLimite = LocalDate.of(2026, 12, 25);
        TareaData creada = tareaService.nuevaTareaUsuario(
                usuarioId, "Redactar informe", "Pendiente", "Moderada", "Medium", 60,
                fechaLimite, "Descripción inicial.");

        // WHEN: modificamos la tarea con una nueva descripción
        TareaData actualizada = tareaService.modificaTarea(
                creada.getId(), "Redactar informe", "En progreso", "Alta", "High", 90,
                fechaLimite, "Descripción actualizada con detalles finales.");

        // THEN: la nueva descripción sustituye a la anterior en BD
        TareaData tareaBD = tareaService.findById(creada.getId());
        assertThat(actualizada.getDescripcion()).isEqualTo("Descripción actualizada con detalles finales.");
        assertThat(tareaBD.getDescripcion()).isEqualTo("Descripción actualizada con detalles finales.");
        assertThat(tareaBD.getEstado()).isEqualTo("En progreso");
        assertThat(tareaBD.getDuracion()).isEqualTo(90);
    }

    @Test
    public void eliminarDescripcionDeTareaPersonalConservaTituloYRestoDeDatos() {
        // GIVEN: una tarea personal con descripción y el resto de atributos definidos
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        LocalDate fechaLimite = LocalDate.of(2026, 12, 28);
        TareaData creada = tareaService.nuevaTareaUsuario(
                usuarioId, "Revisar presupuesto", "En progreso", "Alta", "Critical", 75,
                fechaLimite, "Revisar partidas del Q4.");

        // WHEN: eliminamos la descripción pasando una cadena vacía/espacios
        tareaService.modificaTarea(
                creada.getId(), "Revisar presupuesto", "En progreso", "Alta", "Critical", 75,
                fechaLimite, "   ");

        // THEN: queda sin descripción pero conserva el título y el resto de atributos intactos
        TareaData tareaBD = tareaService.findById(creada.getId());
        assertThat(tareaBD.getDescripcion()).isNull();
        assertThat(tareaBD.getTitulo()).isEqualTo("Revisar presupuesto");
        assertThat(tareaBD.getEstado()).isEqualTo("En progreso");
        assertThat(tareaBD.getDificultad()).isEqualTo("Alta");
        assertThat(tareaBD.getPrioridad()).isEqualTo("Critical");
        assertThat(tareaBD.getDuracion()).isEqualTo(75);
        assertThat(tareaBD.getFechaLimite()).isEqualTo(fechaLimite);
    }

    @Test
    public void modificarTareaSinIndicarDescripcionConservaLaDescripcionExistente() {
        // GIVEN: una tarea personal con descripción persistida
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData creada = tareaService.nuevaTareaUsuario(
                usuarioId, "Preparar examen", "Pendiente", "Alta", "High", 120,
                LocalDate.of(2026, 12, 30), "Temas 1 a 5 completos.");

        // WHEN: modificamos la tarea con sobrecarga sin descripción y luego cambiamos su estado
        tareaService.modificaTarea(creada.getId(), "Preparar examen final", "En progreso", "Alta", "High", 150);
        tareaService.cambiarEstadoTarea(usuarioId, creada.getId(), "Completada");

        // THEN: la descripción original se conserva intacta
        TareaData tareaBD = tareaService.findById(creada.getId());
        assertThat(tareaBD.getTitulo()).isEqualTo("Preparar examen final");
        assertThat(tareaBD.getEstado()).isEqualTo("Completada");
        assertThat(tareaBD.getDescripcion()).isEqualTo("Temas 1 a 5 completos.");
    }

    @Test
    public void otroUsuarioNoPuedeConsultarDescripcionDeTareaPersonalAjena() {
        // GIVEN: dos usuarios y una tarea personal con descripción del primero
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tareaPrivada = tareaService.nuevaTareaUsuario(
                usuarioId, "Notas privadas", "Pendiente", "Baja", "Low", 20, null, "Información confidencial.");

        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro-desc@ua");
        otro.setPassword("456");
        Long otroId = usuarioService.registrar(otro).getId();

        // WHEN / THEN: otro usuario, tarea inexistente o parámetros nulos lanzan TareaServiceException
        assertThatThrownBy(() -> tareaService.obtenerTareaUsuario(otroId, tareaPrivada.getId()))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea no pertenece al usuario");
        assertThatThrownBy(() -> tareaService.obtenerTareaUsuario(usuarioId, -1L))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("No existe tarea");
        assertThatThrownBy(() -> tareaService.obtenerTareaUsuario(null, tareaPrivada.getId()))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void otroUsuarioNoPuedeModificarDescripcionDeTareaPersonalAjena() {
        // GIVEN: dos usuarios y una tarea personal del primero
        Long propietarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                propietarioId, "Plan de estudio", "Pendiente", "Moderada", "Medium", 30, null, "Descripción original.");

        UsuarioData otro = new UsuarioData();
        otro.setEmail("intruso-desc@ua");
        otro.setPassword("456");
        Long otroId = usuarioService.registrar(otro).getId();

        // WHEN / THEN: el otro usuario no puede modificar la descripción y el valor en BD permanece intacto
        assertThatThrownBy(() -> tareaService.actualizarDescripcionTarea(otroId, tarea.getId(), "Intento ajeno"))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea no pertenece al usuario");
        assertThat(tareaService.findById(tarea.getId()).getDescripcion()).isEqualTo("Descripción original.");

        // y el propietario sí puede actualizarla y vaciarla
        TareaData actualizada = tareaService.actualizarDescripcionTarea(
                propietarioId, tarea.getId(), "Nueva descripción del propietario.");
        assertThat(actualizada.getDescripcion()).isEqualTo("Nueva descripción del propietario.");

        TareaData vaciada = tareaService.actualizarDescripcionTarea(propietarioId, tarea.getId(), "   ");
        assertThat(vaciada.getDescripcion()).isNull();
        assertThat(tareaService.findById(tarea.getId()).getTitulo()).isEqualTo("Plan de estudio");
    }

    @Test
    public void crearYModificarDescripcionEnTareaDeEquipoRespetaPermisosDeRol() {
        // GIVEN: un equipo con propietario y colaborador
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("prop-desc@ua");
        propietario.setPassword("123");
        Long propietarioId = usuarioService.registrar(propietario).getId();

        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colab-desc@ua");
        colaborador.setPassword("456");
        Long colaboradorId = usuarioService.registrar(colaborador).getId();

        EquipoData equipo = equipoService.crearEquipo("Equipo Descripciones", propietarioId);
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaboradorId);

        // WHEN: el propietario crea una tarea de equipo con descripción y la modifica
        TareaData creada = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietarioId, "Revisar arquitectura", "Pendiente", "Alta", "High",
                60, colaboradorId, LocalDate.of(2026, 12, 24), "Comprobar capas y dependencias.");

        assertThat(tareaService.findById(creada.getId()).getDescripcion())
                .isEqualTo("Comprobar capas y dependencias.");

        // Colaborador no puede modificar la tarea ni su descripción
        assertThatThrownBy(() -> tareaService.modificarTareaEquipo(
                equipo.getId(), colaboradorId, creada.getId(), "Revisar arquitectura", "Pendiente", "Alta", "High",
                60, colaboradorId, LocalDate.of(2026, 12, 24), "Cambio no permitido"))
                .isInstanceOf(TareaServiceException.class);
        assertThat(tareaService.findById(creada.getId()).getDescripcion())
                .isEqualTo("Comprobar capas y dependencias.");

        // Propietario modifica la descripción y luego la vacía
        tareaService.modificarTareaEquipo(
                equipo.getId(), propietarioId, creada.getId(), "Revisar arquitectura", "En progreso", "Alta", "High",
                60, colaboradorId, LocalDate.of(2026, 12, 24), "Descripción actualizada del equipo.");
        assertThat(tareaService.findById(creada.getId()).getDescripcion())
                .isEqualTo("Descripción actualizada del equipo.");

        tareaService.modificarTareaEquipo(
                equipo.getId(), propietarioId, creada.getId(), "Revisar arquitectura", "En progreso", "Alta", "High",
                60, colaboradorId, LocalDate.of(2026, 12, 24), "");
        assertThat(tareaService.findById(creada.getId()).getDescripcion()).isNull();
    }

    @Test
    public void resumenEstadosDeEquipoSinTareasTieneTodosLosEstadosACero() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());

        Map<String, Long> resumen = tareaService.resumenEstadosTareasEquipo(equipo.getId(), propietario.getId());

        assertThat(resumen).containsOnlyKeys("Pendiente", "En progreso", "Completada", "Cancelada");
        assertThat(resumen.values()).containsOnly(0L);
    }

    @Test
    public void resumenEstadosDeEquipoCuentaLasTareasDeCadaEstado() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "T1", "Pendiente", "Trivial", "Low", 0);
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "T2", "Pendiente", "Trivial", "Low", 0);
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "T3", "En progreso", "Trivial", "Low", 0);
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "T4", "Completada", "Trivial", "Low", 0);

        Map<String, Long> resumen = tareaService.resumenEstadosTareasEquipo(equipo.getId(), propietario.getId());

        assertThat(resumen).containsEntry("Pendiente", 2L)
                .containsEntry("En progreso", 1L)
                .containsEntry("Completada", 1L)
                .containsEntry("Cancelada", 0L);
    }

    @Test
    public void resumenPrioridadesDeEquipoCuentaLasTareasDeCadaPrioridad() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "T1", "Pendiente", "Trivial", "Low", 0);
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "T2", "Pendiente", "Trivial", "High", 0);
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "T3", "Completada", "Trivial", "High", 0);

        Map<String, Long> resumen = tareaService.resumenPrioridadesTareasEquipo(equipo.getId(), propietario.getId());

        assertThat(resumen).containsOnlyKeys("Low", "Medium", "High", "Critical");
        assertThat(resumen).containsEntry("Low", 1L)
                .containsEntry("Medium", 0L)
                .containsEntry("High", 2L)
                .containsEntry("Critical", 0L);
    }

    @Test
    public void usuarioAjenoAlEquipoNoPuedeVerResumenesDelEquipo() {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData ajeno = new UsuarioData();
        ajeno.setEmail("ajeno@ua");
        ajeno.setPassword("456");
        ajeno = usuarioService.registrar(ajeno);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        Long idEquipo = equipo.getId();
        Long idAjeno = ajeno.getId();

        assertThatThrownBy(() -> tareaService.resumenEstadosTareasEquipo(idEquipo, idAjeno))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("no pertenece al equipo");
        assertThatThrownBy(() -> tareaService.resumenPrioridadesTareasEquipo(idEquipo, idAjeno))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("no pertenece al equipo");
    }
}
