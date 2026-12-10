package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.SubtareaService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class TareaWebTest {

    @Autowired
    private MockMvc mockMvc;

    // Declaramos los servicios como Autowired
    @Autowired
    private TareaService tareaService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private SubtareaService subtareaService;

    // Moqueamos el managerUserSession para poder moquear el usuario logeado
    @MockBean
    private ManagerUserSession managerUserSession;

    // Método para inicializar los datos de prueba en la BD
    // Devuelve un mapa con los identificadores del usuario y de la primera tarea añadida

    Map<String, Long> addUsuarioTareasBD() {
        // Añadimos un usuario a la base de datos
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setNombre("Usuario de tareas");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);

        // Y añadimos dos tareas asociadas a ese usuario
        TareaData tarea1 = tareaService.nuevaTareaUsuario(usuario.getId(), "Lavar coche", "Pendiente", "Trivial", "Low", 0);
        tareaService.nuevaTareaUsuario(usuario.getId(), "Renovar DNI", tarea1.getEstado(), "Trivial", "Low", 0);

        // Devolvemos los ids del usuario y de la primera tarea añadida
        Map<String, Long> ids = new HashMap<>();
        ids.put("usuarioId", usuario.getId());
        ids.put("tareaId", tarea1.getId());
        return ids;

    }

    @Test
    public void paginasDeTareasMuestranMenuDelUsuario() throws Exception {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String[] rutas = {
                "/usuarios/" + usuarioId + "/tareas",
                "/usuarios/" + usuarioId + "/tareas/nueva",
                "/tareas/" + ids.get("tareaId") + "/editar",
                "/tareas/" + ids.get("tareaId")
        };

        for (String ruta : rutas) {
            this.mockMvc.perform(get(ruta))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("<a class=\"navbar-brand\" href=\"/about\">ToDoList</a>")))
                    .andExpect(content().string(containsString("href=\"/usuarios/" + usuarioId + "/tareas\">Tareas</a>")))
                    .andExpect(content().string(containsString(">Usuario de tareas</button>")))
                    .andExpect(content().string(containsString("href=\"/cuenta\">Cuenta</a>")))                    .andExpect(content().string(containsString("href=\"/logout\">Cerrar sesión Usuario de tareas</a>")))
                    .andExpect(content().string(not(containsString("href=\"/login\""))))
                    .andExpect(content().string(not(containsString("href=\"/registro\""))));
        }
    }

    @Test
    public void listaTareas() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // Moqueamos el método usuarioLogeado para que devuelva el usuario 1L,
        // el mismo que se está usando en la petición. De esta forma evitamos
        // que salte la excepción de que el usuario que está haciendo la
        // petición no está logeado.
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // se realiza la petición GET al listado de tareas del usuario,
        // el HTML devuelto contiene las descripciones de sus tareas.

        String url = "/usuarios/" + usuarioId.toString() + "/tareas";

        this.mockMvc.perform(get(url))
                .andExpect((content().string(allOf(
                        containsString("Lavar coche"),
                        containsString("Renovar DNI")
                ))));
    }

    @Test
    public void miembroPuedeConsultarTareasDeEquipo() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setNombre("Propietario");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua");
        miembro.setNombre("Miembro");
        miembro.setPassword("456");
        miembro = usuarioService.registrar(miembro);
        EquipoData equipo = equipoService.crearEquipo("Proyecto compartido", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Baja", "Low", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(miembro.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/miembros"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "href=\"/equipos/" + equipo.getId() + "/tareas\">")));

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(view().name("listaTareasEquipo"))
                .andExpect(model().attribute("equipo", equipo))
                .andExpect(model().attribute("tareas", contains(tarea)))
                .andExpect(content().string(containsString("Proyecto compartido")))
                .andExpect(content().string(containsString("Preparar entrega")));
    }

    @Test
    public void propietarioPuedeAsignarTareaDesdeElListadoDelEquipo() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua");
        miembro.setNombre("Miembro del equipo");
        miembro.setPassword("456");
        miembro = usuarioService.registrar(miembro);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Baja", "Low", 0);
        tareaService.asignarTareaEquipo(equipo.getId(), propietario.getId(), tarea.getId(), null);
        when(managerUserSession.usuarioLogeado()).thenReturn(propietario.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Preparar entrega")))
                .andExpect(content().string(containsString("Sin asignar")))
                .andExpect(content().string(containsString("bi-person-plus")))
                .andExpect(content().string(containsString("class=\"td-team-assignee-avatar\">M</span>")))
                .andExpect(content().string(not(containsString("Guardar asignación"))))
                .andExpect(content().string(containsString(
                        "action=\"/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/asignar\"")))
                .andExpect(content().string(containsString("Miembro del equipo")));

        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/asignar")
                        .param("idUsuarioAsignado", miembro.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(flash().attribute("mensaje", "Tarea asignada correctamente"));

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(miembro.getId());
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Miembro del equipo")));
    }

    @Test
    public void propietarioPuedeCambiarYQuitarResponsableDesdeElListado() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData primerMiembro = new UsuarioData();
        primerMiembro.setEmail("primero@ua");
        primerMiembro.setPassword("456");
        primerMiembro = usuarioService.registrar(primerMiembro);
        UsuarioData segundoMiembro = new UsuarioData();
        segundoMiembro.setEmail("segundo@ua");
        segundoMiembro.setPassword("789");
        segundoMiembro = usuarioService.registrar(segundoMiembro);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), primerMiembro.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), segundoMiembro.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Baja", "Low", 0);
        tareaService.asignarTareaEquipo(
                equipo.getId(), propietario.getId(), tarea.getId(), primerMiembro.getId());
        when(managerUserSession.usuarioLogeado()).thenReturn(propietario.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("primero@ua")))
                .andExpect(content().string(containsString("segundo@ua")));
        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/asignar")
                        .param("idUsuarioAsignado", segundoMiembro.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", "Tarea asignada correctamente"));

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(segundoMiembro.getId());
        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/asignar")
                        .param("idUsuarioAsignado", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", "Tarea desasignada correctamente"));

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isNull();
    }

    @Test
    public void colaboradorPuedeAsignarseYDesasignarseDesdeElListado() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setNombre("Colaborador");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Baja", "Low", 0);
        tareaService.asignarTareaEquipo(equipo.getId(), propietario.getId(), tarea.getId(), null);
        when(managerUserSession.usuarioLogeado()).thenReturn(colaborador.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Asignarme")))
                .andExpect(content().string(containsString("td-team-self-assignment-btn")))
                .andExpect(content().string(containsString("bi-person-plus-fill")));
        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/asignar")
                        .param("idUsuarioAsignado", colaborador.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", "Tarea asignada correctamente"));

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(colaborador.getId());
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Desasignarme")))
                .andExpect(content().string(containsString("bi-person-dash-fill")));
        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/asignar")
                        .param("idUsuarioAsignado", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", "Tarea desasignada correctamente"));

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isNull();
    }

    @Test
    public void coordinadorPuedeAsignarTareaDesdeElListadoDelEquipo() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);
        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua");
        miembro.setPassword("789");
        miembro = usuarioService.registrar(miembro);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinador.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinador.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Baja", "Low", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(coordinador.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "action=\"/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/asignar\"")));
        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/asignar")
                        .param("idUsuarioAsignado", miembro.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipo.getId() + "/tareas"));

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(miembro.getId());
    }

    @Test
    public void coordinadorPuedeDesasignarTareaDesdeElListadoDelEquipo() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);
        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua");
        miembro.setPassword("789");
        miembro = usuarioService.registrar(miembro);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinador.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinador.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Baja", "Low", 0);
        tareaService.asignarTareaEquipo(equipo.getId(), propietario.getId(), tarea.getId(), miembro.getId());
        when(managerUserSession.usuarioLogeado()).thenReturn(coordinador.getId());

        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/asignar")
                        .param("idUsuarioAsignado", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(flash().attribute("mensaje", "Tarea desasignada correctamente"));

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isNull();
        assertThat(tareaService.tareasEquipo(equipo.getId(), coordinador.getId()))
                .extracting(TareaData::getId).containsExactly(tarea.getId());
    }

    @Test
    public void colaboradorSoloVeAccionesDeAsignacionParaTareasDisponiblesOPropias() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colaborador@ua");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);
        UsuarioData responsable = new UsuarioData();
        responsable.setEmail("responsable@ua");
        responsable.setNombre("Otro responsable");
        responsable.setPassword("789");
        responsable = usuarioService.registrar(responsable);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), responsable.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Tarea de otro miembro", "Pendiente", "Baja", "Low", 0);
        tareaService.asignarTareaEquipo(
                equipo.getId(), propietario.getId(), tarea.getId(), responsable.getId());
        when(managerUserSession.usuarioLogeado()).thenReturn(colaborador.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Otro responsable"))))
                .andExpect(content().string(not(containsString("Asignarme"))))
                .andExpect(content().string(not(containsString("Desasignarme"))))
                .andExpect(content().string(not(containsString("/editar"))));
    }

    @Test
    public void propietarioNoPuedeAsignarTareaAUsuarioAjenoDesdeLaVista() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData ajeno = new UsuarioData();
        ajeno.setEmail("ajeno@ua");
        ajeno.setPassword("456");
        ajeno = usuarioService.registrar(ajeno);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Baja", "Low", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(propietario.getId());

        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/asignar")
                        .param("idUsuarioAsignado", ajeno.getId().toString()))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason("El usuario asignado no pertenece al equipo"));

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(propietario.getId());
    }

    @Test
    public void colaboradorNoPuedeCambiarAsignacionAjenaDesdePeticionDirecta() throws Exception {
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
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente", "Baja", "Low", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(colaborador.getId());

        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/asignar")
                        .param("idUsuarioAsignado", colaborador.getId().toString()))
                .andExpect(status().isForbidden())
                .andExpect(status().reason("No tienes permiso para gestionar tareas de este equipo"));

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isEqualTo(propietario.getId());
    }

    @Test
    public void usuarioAjenoNoPuedeConsultarTareasDeEquipo() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData ajeno = new UsuarioData();
        ajeno.setEmail("ajeno@ua");
        ajeno.setPassword("456");
        ajeno = usuarioService.registrar(ajeno);
        EquipoData equipo = equipoService.crearEquipo("Proyecto privado", propietario.getId());
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "Tarea privada", "Pendiente", "Trivial", "Low", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(ajeno.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isForbidden())
                .andExpect(status().reason("No tienes acceso a este equipo"));
    }

    @Test
    public void coordinadorPuedeCrearTareaDesdeElEquipo() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);
        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua");
        miembro.setNombre("Miembro del equipo");
        miembro.setPassword("789");
        miembro = usuarioService.registrar(miembro);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinador.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinador.getId());
        when(managerUserSession.usuarioLogeado()).thenReturn(coordinador.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "href=\"/equipos/" + equipo.getId() + "/tareas/nueva\">")))
                .andExpect(content().string(not(containsString("name=\"idUsuarioAsignado\""))))
                .andExpect(content().string(containsString("name=\"estado\"")))
                .andExpect(content().string(containsString("name=\"dificultad\"")))
                .andExpect(content().string(containsString("name=\"prioridad\"")))
                .andExpect(content().string(containsString("name=\"duracion\"")));
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas/nueva"))
                .andExpect(status().isOk())
                .andExpect(view().name("formNuevaTareaEquipo"))
                .andExpect(content().string(containsString("name=\"titulo\"")))
                .andExpect(content().string(not(containsString("idUsuarioAsignado"))))
                .andExpect(content().string(containsString("name=\"estado\"")))
                .andExpect(content().string(containsString("name=\"dificultad\"")))
                .andExpect(content().string(containsString("name=\"prioridad\"")))
                .andExpect(content().string(containsString("name=\"duracion\"")));

        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/nueva")
                        .param("titulo", "Revisar entrega")
                        .param("estado", "En progreso")
                        .param("dificultad", "Alta")
                        .param("prioridad", "High")
                        .param("duracion", "90"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(flash().attribute("mensaje", "Tarea creada correctamente"));

        TareaData tareaCreada = tareaService.tareasEquipo(equipo.getId(), coordinador.getId()).get(0);
        assertThat(tareaCreada.getUsuarioId()).isNull();
        assertThat(tareaCreada.getEstado()).isEqualTo("En progreso");
        assertThat(tareaCreada.getDificultad()).isEqualTo("Alta");
        assertThat(tareaCreada.getPrioridad()).isEqualTo("High");
        assertThat(tareaCreada.getDuracion()).isEqualTo(90);
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Revisar entrega")));
    }

    @Test
    public void colaboradorNoPuedeCrearTareaDeEquipoDesdePeticionDirecta() throws Exception {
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
        when(managerUserSession.usuarioLogeado()).thenReturn(colaborador.getId());

        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/nueva")
                        .param("titulo", "Tarea no autorizada"))
                .andExpect(status().isForbidden())
                .andExpect(status().reason("No tienes permiso para gestionar tareas de este equipo"));

        assertThat(tareaService.tareasEquipo(equipo.getId(), propietario.getId())).isEmpty();
    }

    @Test
    public void coordinadorPuedeEditarTareaDesdeElEquipo() throws Exception {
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
                equipo.getId(), propietario.getId(), "Título original", "Pendiente", "Trivial", "Low", 0,
                coordinador.getId());
        when(managerUserSession.usuarioLogeado()).thenReturn(coordinador.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "href=\"/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/editar\"")))
                .andExpect(content().string(containsString("title=\"Previsualizar tarea\"")))
                .andExpect(content().string(containsString("id=\"modalPrevisualizarTareaEquipo\"")));
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/editar"))
                .andExpect(status().isOk())
                .andExpect(view().name("formEditarTareaEquipo"))
                .andExpect(model().attribute("equipo", equipo))
                .andExpect(model().attribute("tarea", tarea))
                .andExpect(model().attribute("tareaData", hasProperty("titulo", equalTo("Título original"))))
                .andExpect(content().string(containsString("name=\"titulo\"")))
                .andExpect(content().string(containsString("name=\"estado\"")))
                .andExpect(content().string(containsString("name=\"dificultad\"")))
                .andExpect(content().string(containsString("name=\"prioridad\"")))
                .andExpect(content().string(containsString("name=\"duracion\"")))
                .andExpect(content().string(not(containsString("idUsuarioAsignado"))));

        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Título actualizado")
                        .param("estado", "En progreso")
                        .param("dificultad", "Alta")
                        .param("prioridad", "High")
                        .param("duracion", "60"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(flash().attribute("mensaje", "Tarea modificada correctamente"));

        TareaData actualizada = tareaService.findById(tarea.getId());
        assertThat(actualizada.getTitulo()).isEqualTo("Título actualizado");
        assertThat(actualizada.getEquipoId()).isEqualTo(equipo.getId());
        assertThat(actualizada.getEstado()).isEqualTo("En progreso");
        assertThat(actualizada.getDificultad()).isEqualTo("Alta");
        assertThat(actualizada.getPrioridad()).isEqualTo("High");
        assertThat(actualizada.getDuracion()).isEqualTo(60);
        assertThat(actualizada.getUsuarioId()).isEqualTo(coordinador.getId());
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Título actualizado")));
    }

    @Test
    public void soloPropietarioPuedeEliminarTareaDesdeElEquipo() throws Exception {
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
                equipo.getId(), propietario.getId(), "Tarea eliminable", "Pendiente", "Trivial", "Low", 0);

        when(managerUserSession.usuarioLogeado()).thenReturn(propietario.getId());
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">Acciones</th>")))
                .andExpect(content().string(containsString("class=\"td-team-task-actions\" data-label=\"Acciones\"")))
                .andExpect(content().string(containsString("class=\"td-team-task-action-buttons\"")))
                .andExpect(content().string(containsString("td-team-action-preview")))
                .andExpect(content().string(containsString("td-team-action-edit")))
                .andExpect(content().string(containsString("td-team-action-delete")))
                .andExpect(content().string(containsString("title=\"Previsualizar tarea\"")))
                .andExpect(content().string(containsString("title=\"Modificar tarea\"")))
                .andExpect(content().string(containsString("title=\"Eliminar tarea\"")))
                .andExpect(content().string(containsString("id=\"modalEliminarTareaEquipo\"")));

        when(managerUserSession.usuarioLogeado()).thenReturn(coordinador.getId());
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("title=\"Eliminar tarea\""))))
                .andExpect(content().string(not(containsString("id=\"modalEliminarTareaEquipo\""))));
        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/eliminar"))
                .andExpect(status().isForbidden())
                .andExpect(status().reason("No tienes permiso para gestionar tareas de este equipo"));
        assertThat(tareaService.findById(tarea.getId())).isNotNull();

        when(managerUserSession.usuarioLogeado()).thenReturn(propietario.getId());
        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/eliminar"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(flash().attribute("mensaje", "Tarea eliminada correctamente"));
        assertThat(tareaService.findById(tarea.getId())).isNull();
    }

    @Test
    public void colaboradorNoPuedeEditarTareaDeEquipoDesdePeticionDirecta() throws Exception {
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
        when(managerUserSession.usuarioLogeado()).thenReturn(colaborador.getId());

        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Cambio no autorizado"))
                .andExpect(status().isForbidden())
                .andExpect(status().reason("No tienes permiso para gestionar tareas de este equipo"));

        assertThat(tareaService.findById(tarea.getId()).getTitulo()).isEqualTo("Título original");
    }

    @Test
    public void usuarioAjenoNoPuedeAbrirFormularioEditarTareaDeEquipo() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("propietario@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);
        UsuarioData ajeno = new UsuarioData();
        ajeno.setEmail("ajeno@ua");
        ajeno.setPassword("456");
        ajeno = usuarioService.registrar(ajeno);
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Tarea privada", "Pendiente", "Trivial", "Low", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(ajeno.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/editar"))
                .andExpect(status().isForbidden())
                .andExpect(status().reason("No tienes acceso a este equipo"));
    }

    @Test
    public void propietarioNoPuedeEditarTareaDeOtroEquipoDesdeLaVista() throws Exception {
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
        when(managerUserSession.usuarioLogeado()).thenReturn(propietarioUno.getId());

        mockMvc.perform(post("/equipos/" + equipoUno.getId() + "/tareas/" + tareaDos.getId() + "/editar")
                        .param("titulo", "Cambio no autorizado"))
                .andExpect(status().isNotFound())
                .andExpect(status().reason("Tarea no encontrada"));

        assertThat(tareaService.findById(tareaDos.getId()).getTitulo()).isEqualTo("Tarea de otro equipo");
    }

    @Test
    public void getNuevaTareaDevuelveForm() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // si ejecutamos una petición GET para crear una nueva tarea de un usuario,
        // el HTML resultante contiene un formulario y la ruta con
        // la acción para crear la nueva tarea.

        String urlPeticion = "/usuarios/" + usuarioId.toString() + "/tareas/nueva";
        String urlAction = "action=\"/usuarios/" + usuarioId.toString() + "/tareas/nueva\"";

        this.mockMvc.perform(get(urlPeticion))
                .andExpect((content().string(allOf(
                        containsString("form method=\"post\""),
                        containsString(urlAction)
                ))));
    }

    @Test
    public void postNuevaTareaDevuelveRedirectYAñadeTarea() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // realizamos la petición POST para añadir una nueva tarea,
        // el estado HTTP que se devuelve es un REDIRECT al listado
        // de tareas.

        String urlPost = "/usuarios/" + usuarioId.toString() + "/tareas/nueva";
        String urlRedirect = "/usuarios/" + usuarioId.toString() + "/tareas";

        this.mockMvc.perform(post(urlPost)
                        .param("titulo", "Estudiar examen MADS"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(urlRedirect));

        // y si después consultamos el listado de tareas con una petición
        // GET el HTML contiene la tarea añadida.

        this.mockMvc.perform(get(urlRedirect))
                .andExpect((content().string(containsString("Estudiar examen MADS"))));
    }

    @Test
    public void deleteTareaDevuelveOKyBorraTarea() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaLavarCocheId = ids.get("tareaId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // realizamos la petición DELETE para borrar una tarea,
        // se devuelve el estado HTTP que se devuelve es OK,

        String urlDelete = "/tareas/" + tareaLavarCocheId.toString();

        this.mockMvc.perform(delete(urlDelete))
                .andExpect(status().isOk());

        // y cuando se pide un listado de tareas del usuario, la tarea borrada ya no aparece.

        String urlListado = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(urlListado))
                .andExpect(content().string(
                        allOf(not(containsString("Lavar coche")),
                                containsString("Renovar DNI"))));
    }

    @Test
    public void editarTareaActualizaLaTarea() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaLavarCocheId = ids.get("tareaId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // realizamos una petición POST al endpoint para editar una tarea

        String urlEditar = "/tareas/" + tareaLavarCocheId + "/editar";
        String urlRedirect = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(post(urlEditar)
                        .param("titulo", "Limpiar cristales coche"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(urlRedirect));

        // Y si realizamos un listado de las tareas del usuario
        // ha cambiado el título de la tarea modificada

        String urlListado = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(urlListado))
                .andExpect(content().string(containsString("Limpiar cristales coche")));
    }

    @Test
    public void getFormNuevaTareaIncluyeCamposEstadoYDificultadYPrioridad() throws Exception {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el formulario de nueva tarea contiene el select de estado
        // con los tres valores posibles, y los de dificultad y prioridad

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/nueva"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"estado\"")))
                .andExpect(content().string(containsString("value=\"Pendiente\"")))
                .andExpect(content().string(containsString("value=\"En progreso\"")))
                .andExpect(content().string(containsString("value=\"Completada\"")))
                .andExpect(content().string(containsString("name=\"dificultad\"")))
                .andExpect(content().string(containsString("value=\"Trivial\"")))
                .andExpect(content().string(containsString("value=\"Baja\"")))
                .andExpect(content().string(containsString("value=\"Moderada\"")))
                .andExpect(content().string(containsString("value=\"Alta\"")))
                .andExpect(content().string(containsString("value=\"Crítica\"")))
                .andExpect(content().string(containsString("name=\"prioridad\"")))
                .andExpect(content().string(containsString("value=\"Low\"")))
                .andExpect(content().string(containsString("value=\"Medium\"")))
                .andExpect(content().string(containsString("value=\"High\"")))
                .andExpect(content().string(containsString("value=\"Critical\"")));
    }

    @Test
    public void postNuevaTareaConEstadoLoGuarda() throws Exception {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // creamos una tarea indicando el estado "En progreso",

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Práctica 4 de MADS")
                        .param("estado", "En progreso"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        // la tarea se ha guardado en la BD con ese estado

        TareaData tareaBD = tareaService.buscarTareaPorTitulo(usuarioId, "Práctica 4 de MADS");
        assertThat(tareaBD).isNotNull();
        assertThat(tareaBD.getEstado()).isEqualTo("En progreso");
    }

    @Test
    public void postNuevaTareaSinEstadoQuedaPendiente() throws Exception {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // creamos una tarea sin indicar el estado,

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Comprar pan"))
                .andExpect(status().is3xxRedirection());

        // THEN
        // la tarea se ha guardado con el estado por defecto

        TareaData tareaBD = tareaService.buscarTareaPorTitulo(usuarioId, "Comprar pan");
        assertThat(tareaBD).isNotNull();
        assertThat(tareaBD.getEstado()).isEqualTo("Pendiente");
    }

    @Test
    public void postNuevaTareaConDificultadLoGuarda() throws Exception {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // creamos una tarea indicando la dificultad "Alta",

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Práctica 5 de MADS")
                        .param("estado", "Pendiente")
                        .param("dificultad", "Alta"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        // la tarea se ha guardado en la BD con esa dificultad

        TareaData tareaBD = tareaService.buscarTareaPorTitulo(usuarioId, "Práctica 5 de MADS");
        assertThat(tareaBD).isNotNull();
        assertThat(tareaBD.getDificultad()).isEqualTo("Alta");
    }

    @Test
    public void postNuevaTareaConPrioridadLoGuarda() throws Exception {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Práctica 6 de MADS")
                        .param("estado", "Pendiente")
                        .param("dificultad", "Trivial")
                        .param("prioridad", "High"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        TareaData tareaBD = tareaService.buscarTareaPorTitulo(usuarioId, "Práctica 6 de MADS");
        assertThat(tareaBD).isNotNull();
        assertThat(tareaBD.getPrioridad()).isEqualTo("High");
    }

    @Test
    public void getFormEditarTareaMuestraEstadoActual() throws Exception {
        // GIVEN
        // una tarea con estado "Completada", dificultad "Alta" y prioridad "Medium"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData completada = tareaService.nuevaTareaUsuario(usuarioId, "Entregar informe", "Completada", "Alta", "Medium", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        String html = this.mockMvc.perform(get("/tareas/" + completada.getId() + "/editar"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN
        // el select de estado aparece con la opción "Completada" preseleccionada
        // y el de dificultad con la opción "Alta" y prioridad "Medium"
        // (el lookahead permite que value y selected salgan en cualquier orden)
        assertThat(html).containsPattern("<option(?=[^>]*value=\"Completada\")[^>]*selected");
        assertThat(html).containsPattern("<option(?=[^>]*value=\"Alta\")[^>]*selected");
        assertThat(html).containsPattern("<option(?=[^>]*value=\"Medium\")[^>]*selected");
    }

    @Test
    public void postEditarTareaModificaEstado() throws Exception {
        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // modificamos la tarea cambiando estado, dificultad y prioridad,

        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar coche")
                        .param("estado", "Completada")
                .param("dificultad", "Alta")
                .param("prioridad", "Critical"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        // la tarea en la BD tiene estado, dificultad y prioridad actualizados
        TareaData modificada = tareaService.findById(tareaId);
        assertThat(modificada.getEstado()).isEqualTo("Completada");
        assertThat(modificada.getDificultad()).isEqualTo("Alta");
        assertThat(modificada.getPrioridad()).isEqualTo("Critical");
    }

    @Test
    public void postEditarTareaSinDificultadQuedaTrivial() throws Exception {
        // GIVEN
        // una tarea con dificultad "Alta"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Tarea difícil", "Pendiente", "Alta", "Low", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // modificamos la tarea sin enviar la dificultad,

        this.mockMvc.perform(post("/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Tarea difícil")
                        .param("estado", "Pendiente"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        // la tarea se guarda con la dificultad por defecto "Trivial"
        assertThat(tareaService.findById(tarea.getId()).getDificultad()).isEqualTo("Trivial");
    }

    @Test
    public void postEditarTareaSinPrioridadQuedaLow() throws Exception {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Tarea urgente", "Pendiente", "Alta", "Critical", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        this.mockMvc.perform(post("/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Tarea urgente")
                        .param("estado", "Pendiente")
                        .param("dificultad", "Alta"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        assertThat(tareaService.findById(tarea.getId()).getPrioridad()).isEqualTo("Low");
    }

    @Test
    public void getDescripcionTareaMuestraEstado() throws Exception {
        // GIVEN
        // una tarea con estado "En progreso", dificultad "Moderada" y prioridad "High"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData enProgreso = tareaService.nuevaTareaUsuario(usuarioId, "Preparar examen", "En progreso", "Moderada", "High", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // la página de descripción muestra título, estado, dificultad y prioridad
        // con los badges y colores fosforescentes asociados

        this.mockMvc.perform(get("/tareas/" + enProgreso.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Preparar examen")))
                .andExpect(content().string(containsString("En progreso")))
                .andExpect(content().string(containsString("background-color:#ff00cc")))
                .andExpect(content().string(containsString("Moderada")))
                .andExpect(content().string(containsString("background-color:#ffff33")))
                .andExpect(content().string(containsString("High")))
                .andExpect(content().string(containsString("background-color:#ff9900")));
    }

    @Test
    public void listaTareasMuestraColoresPorEstadoYDificultadYPrioridad() throws Exception {
        // GIVEN
        // dos tareas "Pendiente" (addUsuarioTareasBD), una "Completada"
        // y una de dificultad "Baja" con prioridad "Critical"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Tarea terminada", "Completada", "Trivial", "Low", 0);
        tareaService.nuevaTareaUsuario(usuarioId, "Tarea difícil", "Pendiente", "Baja", "Critical", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el listado muestra el badge de color de cada estado:
        // amarillo para Pendiente y verde para Completada,
        // y los de dificultad/prioridad: cian para Trivial, lima para Baja y rojo para Critical

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("background-color:#ccff00")))
                .andExpect(content().string(containsString("background-color:#39ff14")))
                .andExpect(content().string(containsString("background-color:#00ffff")))
                .andExpect(content().string(containsString("background-color:#7fff00")))
                .andExpect(content().string(containsString("background-color:#ff0033")));
    }
    
    @Test
    public void listaTareasFiltraPorBusquedaParcial() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String url = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(url).param("busqueda", "coche"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        not(containsString("Renovar DNI"))
                )));
    }

    @Test
    public void listaTareasFiltraSinDistinguirMayusculas() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String url = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(url).param("busqueda", "COcHe"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        not(containsString("Renovar DNI"))
                )));
    }

    @Test
    public void listaTareasConBusquedaVaciaOEspaciosMuestraTodasLasTareas() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String url = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(url).param("busqueda", "   "))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        containsString("Renovar DNI")
                )));
    }

    @Test
    public void listaTareasConBusquedaExigeUsuarioPropietarioLogeado() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId + 999L);

        String url = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(url).param("busqueda", "coche"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void listaTareasMuestraBarraDeBusqueda() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String url = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"busquedaTareas\""),
                        containsString("name=\"busqueda\""),
                        containsString("placeholder=\"Buscar tareas por título...\""),
                        not(containsString("No se encontraron tareas que coincidan con la búsqueda."))
                )));
    }

    @Test
    public void listaTareasConservaTerminoBuscadoEnElCampo() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String url = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(url).param("busqueda", "coche"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"coche\"")));
    }

    @Test
    public void listaTareasSinCoincidenciasMuestraMensajeInformativo() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String url = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(url).param("busqueda", "bicicleta"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        not(containsString("Lavar coche")),
                        not(containsString("Renovar DNI")),
                        containsString("No se encontraron tareas que coincidan con la búsqueda.")
                )));
    }

    @Test
    public void listaTareasPeticionAjaxDevuelveFragmentoActualizadoSinRecarga() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String url = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(url)
                        .param("busqueda", "coche")
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"contenedorTareas\""),
                        containsString("Lavar coche"),
                        not(containsString("Renovar DNI")),
                        not(containsString("navbar-brand")),
                        // el parcial también conserva la columna de duración
                        containsString("<th>Duración</th>"),
                        containsString("duracion-tarea")
                )));
    }

    @Test
    public void listaTareasIncluyeActualizacionDinamicaSinRecarga() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String url = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"formBusquedaTareas\""),
                        containsString("id=\"contenedorTareas\""),
                        containsString("function actualizarListadoTareas("),
                        containsString("'X-Requested-With': 'XMLHttpRequest'"),
                        containsString("inputBusqueda.addEventListener('input'")
                )));
    }

    // ---------------------------------------------------------------
    // Pruebas del atributo duración en la capa controller
    // ---------------------------------------------------------------

    @Test
    public void getFormNuevaTareaIncluyeCampoDuracion() throws Exception {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el formulario de nueva tarea contiene el campo numérico de
        // duración, con su etiqueta y la unidad en minutos

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/nueva"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Duración estimada")))
                .andExpect(content().string(containsString("name=\"duracion\"")))
                .andExpect(content().string(containsString("type=\"number\"")))
                .andExpect(content().string(containsString("minutos")));
    }

    @Test
    public void postNuevaTareaConYSinDuracion() throws Exception {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // creamos una tarea indicando una duración de 45 minutos
        // y otra sin enviar el campo duración,

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Práctica 7 de MADS")
                        .param("estado", "Pendiente")
                        .param("duracion", "45"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Práctica 8 de MADS")
                        .param("estado", "Pendiente"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        // la primera queda con esa duración y la segunda con el valor 0

        TareaData conDuracion = tareaService.buscarTareaPorTitulo(usuarioId, "Práctica 7 de MADS");
        TareaData sinDuracion = tareaService.buscarTareaPorTitulo(usuarioId, "Práctica 8 de MADS");
        assertThat(conDuracion).isNotNull();
        assertThat(conDuracion.getDuracion()).isEqualTo(45);
        assertThat(sinDuracion).isNotNull();
        assertThat(sinDuracion.getDuracion()).isEqualTo(0);
    }

    @Test
    public void getFormEditarTareaMuestraDuracionActual() throws Exception {
        // GIVEN
        // una tarea con una duración estimada de 90 minutos
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Escribir la memoria", "Pendiente", "Alta", "Medium", 90);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        String html = this.mockMvc.perform(get("/tareas/" + tarea.getId() + "/editar"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN
        // el campo de duración aparece precargado con 90
        // ("value=\"90\"" solo puede estar en el campo de duración)
        assertThat(html).contains("id=\"duracion\"");
        assertThat(html).contains("value=\"90\"");
    }

    @Test
    public void postEditarTareaModificaYSinDuracion() throws Exception {
        // GIVEN
        // una tarea con una duración de 90 minutos
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Comprar regalo", "Pendiente", "Baja", "Low", 90);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // modificamos la tarea indicando una duración de 120 minutos,

        this.mockMvc.perform(post("/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Comprar regalo")
                        .param("estado", "En progreso")
                        .param("duracion", "120"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        // la tarea en la BD tiene la nueva duración
        assertThat(tareaService.findById(tarea.getId()).getDuracion()).isEqualTo(120);

        // WHEN
        // y la volvemos a modificar sin enviar el campo duración,

        this.mockMvc.perform(post("/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Comprar regalo")
                        .param("estado", "En progreso"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        // la duración vuelve al valor por defecto 0
        assertThat(tareaService.findById(tarea.getId()).getDuracion()).isEqualTo(0);
    }

    @Test
    public void getDescripcionTareaMuestraDuracion() throws Exception {
        // GIVEN
        // una tarea con una duración estimada de 120 minutos
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Estudiar para el examen", "En progreso", "Alta", "High", 120);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // la ficha muestra la duración como tiempo formateado junto a una
        // barra de progreso, y no como badge:
        // 120 minutos -> "2 h 00 min" y barra al 50 % (escala 0-240 min)

        this.mockMvc.perform(get("/tareas/" + tarea.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Duración")))
                .andExpect(content().string(containsString("Tiempo estimado")))
                .andExpect(content().string(containsString("2 h 00 min")))
                .andExpect(content().string(containsString("width:50%")));
    }

    @Test
    public void getDescripcionTareaMuestraSinDuracion() throws Exception {
        // GIVEN
        // una tarea sin duración estimada (0), como las de addUsuarioTareasBD
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // la ficha indica "Sin duración estimada" y no dibuja barra alguna
        // (progress-bar solo aparece en los fragmentos de duración)

        this.mockMvc.perform(get("/tareas/" + tareaId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Duración")))
                .andExpect(content().string(containsString("Sin duración estimada")))
                .andExpect(content().string(not(containsString("progress-bar"))));
    }

    @Test
    public void listaTareasMuestraColumnaDuracionConTodasLasRamas() throws Exception {
        // GIVEN
        // tareas que cubren todas las ramas del formateador: 45 y 60 minutos,
        // otra por encima del tope de 240 y las de addUsuarioTareasBD con 0
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Descansar", "Pendiente", "Trivial", "Low", 45);
        tareaService.nuevaTareaUsuario(usuarioId, "Lavar la ropa", "Pendiente", "Trivial", "Low", 60);
        tareaService.nuevaTareaUsuario(usuarioId, "Mudanza", "En progreso", "Alta", "High", 300);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el listado incluye la columna Duración con la barra de progreso
        // y, según los minutos, cada rama del formato: 45 -> "45 min" (18 %),
        // 60 -> "1 h 00 min" (25 %), 300 -> "5 h 00 min" con la barra llena
        // (tope del 100 %) y "Sin duración" en las tareas con 0

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<th>Duración</th>")))
                .andExpect(content().string(containsString("duracion-tarea")))
                .andExpect(content().string(containsString("45 min")))
                .andExpect(content().string(containsString("width:18%")))
                .andExpect(content().string(containsString("1 h 00 min")))
                .andExpect(content().string(containsString("width:25%")))
                .andExpect(content().string(containsString("5 h 00 min")))
                .andExpect(content().string(containsString("width:100%")))
                .andExpect(content().string(containsString("Sin duración")))
                .andExpect(content().string(containsString("linear-gradient(90deg,#00e5ff,#39ff14)")));
    }

    @Test
    public void vistaTableroTareasPersonalesMuestraCuatroColumnasYTareas() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Diseñar Kanban", "En progreso", "Moderada", "High", 60);
        tareaService.nuevaTareaUsuario(usuarioId, "Descartar prueba", "Cancelada", "Baja", "Low", 15);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas").param("vista", "tablero"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"tableroTareas\""),
                        containsString("id=\"btnVistaLista\""),
                        containsString("id=\"btnVistaTablero\""),
                        containsString("data-estado=\"Pendiente\""),
                        containsString("data-estado=\"En progreso\""),
                        containsString("data-estado=\"Completada\""),
                        containsString("data-estado=\"Cancelada\""),
                        containsString("Lavar coche"),
                        containsString("Diseñar Kanban"),
                        containsString("Renovar DNI"),
                        containsString("Descartar prueba")
                )));
    }

    @Test
    public void cambiarEstadoTareaPersonalPorAjaxYFormularioPersisteEnBD() throws Exception {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // Cambio por AJAX (drag & drop)
        this.mockMvc.perform(post("/tareas/" + tareaId + "/estado")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .param("estado", "En progreso"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("En progreso")));
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo("En progreso");

        // Cambio por formulario preservando vista=tablero
        this.mockMvc.perform(post("/tareas/" + tareaId + "/estado")
                        .param("estado", "Cancelada")
                        .param("vista", "tablero"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?vista=tablero"));
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo("Cancelada");

        // Estado inválido devuelve 400 Bad Request y mantiene el estado anterior
        this.mockMvc.perform(post("/tareas/" + tareaId + "/estado")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .param("estado", "Invalido"))
                .andExpect(status().isBadRequest());
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo("Cancelada");
    }

    @Test
    public void cambiarEstadoTareaPersonalDeOtroUsuarioDevuelveUnauthorized() throws Exception {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId + 999L);

        this.mockMvc.perform(post("/tareas/" + tareaId + "/estado")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .param("estado", "Completada"))
                .andExpect(status().isUnauthorized());

        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo("Pendiente");
    }

    @Test
    public void crearTareaPersonalDesdeTableroConEstadoEspecificoRedirigeATablero() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Tarea desde tablero")
                        .param("estado", "Cancelada")
                        .param("dificultad", "Baja")
                        .param("prioridad", "Medium")
                        .param("duracion", "30")
                        .param("vista", "tablero"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?vista=tablero"));

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas").param("vista", "tablero"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tarea desde tablero")));
    }

    @Test
    public void vistaTableroTareasEquipoMuestraColumnasResponsablesYPermisosSegunRol() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("prop-board@ua");
        propietario.setPassword("123");
        propietario.setNombre("Ana Propietaria");
        propietario = usuarioService.registrar(propietario);

        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colab-board@ua");
        colaborador.setPassword("456");
        colaborador.setNombre("Luis Colaborador");
        colaborador = usuarioService.registrar(colaborador);

        EquipoData equipo = equipoService.crearEquipo("Equipo Kanban", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "Tarea de Ana", "Pendiente", "Alta", "High", 45, propietario.getId());
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "Tarea de Luis", "En progreso", "Baja", "Medium", 20, colaborador.getId());

        // Propietario ve tablero, responsables, creación y eliminación
        when(managerUserSession.usuarioLogeado()).thenReturn(propietario.getId());
        this.mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas").param("vista", "tablero"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"tableroTareasEquipo\""),
                        containsString("data-estado=\"Pendiente\""),
                        containsString("data-estado=\"En progreso\""),
                        containsString("data-estado=\"Completada\""),
                        containsString("data-estado=\"Cancelada\""),
                        containsString("Tarea de Ana"),
                        containsString("Tarea de Luis"),
                        containsString("Ana Propietaria"),
                        containsString("Luis Colaborador"),
                        containsString("id=\"modalNuevaTareaEquipo\""),
                        containsString("id=\"modalEliminarTareaEquipo\"")
                )));

        // Colaborador ve el tablero pero no los modales de creación/eliminación, y solo puede arrastrar su tarea
        when(managerUserSession.usuarioLogeado()).thenReturn(colaborador.getId());
        this.mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas").param("vista", "tablero"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"tableroTareasEquipo\""),
                        containsString("Tarea de Ana"),
                        containsString("Tarea de Luis"),
                        containsString("draggable=\"true\""),
                        containsString("draggable=\"false\""),
                        not(containsString("id=\"modalNuevaTareaEquipo\"")),
                        not(containsString("id=\"modalEliminarTareaEquipo\""))
                )));
    }

    @Test
    public void cambiarEstadoTareaEquipoRespetaPermisosDeRolYEstadoValido() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("prop-est@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);

        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coord-est@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);

        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colab-est@ua");
        colaborador.setPassword("789");
        colaborador = usuarioService.registrar(colaborador);

        EquipoData equipo = equipoService.crearEquipo("Equipo Permisos", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinador.getId());
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinador.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());

        TareaData tareaColab = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Tarea Col", "Pendiente", "Baja", "Low", 0, colaborador.getId());
        TareaData tareaProp = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Tarea Prop", "Pendiente", "Alta", "High", 0, propietario.getId());

        // Propietario puede mover la tarea del colaborador
        when(managerUserSession.usuarioLogeado()).thenReturn(propietario.getId());
        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tareaColab.getId() + "/estado")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .param("estado", "En progreso"))
                .andExpect(status().isOk());
        assertThat(tareaService.findById(tareaColab.getId()).getEstado()).isEqualTo("En progreso");

        // Coordinador puede mover la tarea del colaborador
        when(managerUserSession.usuarioLogeado()).thenReturn(coordinador.getId());
        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tareaColab.getId() + "/estado")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .param("estado", "Pendiente"))
                .andExpect(status().isOk());
        assertThat(tareaService.findById(tareaColab.getId()).getEstado()).isEqualTo("Pendiente");

        // Colaborador puede mover su propia tarea pero recibe 403 en la del propietario
        when(managerUserSession.usuarioLogeado()).thenReturn(colaborador.getId());
        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tareaColab.getId() + "/estado")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .param("estado", "Completada"))
                .andExpect(status().isOk());
        assertThat(tareaService.findById(tareaColab.getId()).getEstado()).isEqualTo("Completada");

        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tareaProp.getId() + "/estado")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .param("estado", "Completada"))
                .andExpect(status().isForbidden());
        assertThat(tareaService.findById(tareaProp.getId()).getEstado()).isEqualTo("Pendiente");

        // Estado inválido devuelve 400
        when(managerUserSession.usuarioLogeado()).thenReturn(propietario.getId());
        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tareaProp.getId() + "/estado")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .param("estado", "NoExiste"))
                .andExpect(status().isBadRequest());
        assertThat(tareaService.findById(tareaProp.getId()).getEstado()).isEqualTo("Pendiente");
    }

    @Test
    public void eliminarTareaEquipoSoloPermitidoParaPropietario() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("prop-del@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);

        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coord-del@ua");
        coordinador.setPassword("456");
        coordinador = usuarioService.registrar(coordinador);

        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colab-del@ua");
        colaborador.setPassword("789");
        colaborador = usuarioService.registrar(colaborador);

        EquipoData equipo = equipoService.crearEquipo("Equipo Borrado", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinador.getId());
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinador.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());

        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Tarea a borrar", "Pendiente", "Baja", "Low", 0);

        // Colaborador y coordinador reciben 403 Forbidden
        when(managerUserSession.usuarioLogeado()).thenReturn(colaborador.getId());
        this.mockMvc.perform(delete("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId()))
                .andExpect(status().isForbidden());
        assertThat(tareaService.findById(tarea.getId())).isNotNull();

        when(managerUserSession.usuarioLogeado()).thenReturn(coordinador.getId());
        this.mockMvc.perform(delete("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId()))
                .andExpect(status().isForbidden());
        assertThat(tareaService.findById(tarea.getId())).isNotNull();

        // Propietario elimina correctamente
        when(managerUserSession.usuarioLogeado()).thenReturn(propietario.getId());
        this.mockMvc.perform(delete("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId()))
                .andExpect(status().isOk());
        assertThat(tareaService.findById(tarea.getId())).isNull();
    }

    @Test
    public void editarTareaEquipoDesdeModalActualizaAsignacionYRedirigeATablero() throws Exception {
        UsuarioData propietario = new UsuarioData();
        propietario.setEmail("prop-edit-asig@ua");
        propietario.setPassword("123");
        propietario = usuarioService.registrar(propietario);

        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colab-edit-asig@ua");
        colaborador.setPassword("456");
        colaborador = usuarioService.registrar(colaborador);

        EquipoData equipo = equipoService.crearEquipo("Equipo Asignación", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaborador.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietario.getId(), "Tarea inicial", "Pendiente", "Baja", "Low", 20, propietario.getId());

        when(managerUserSession.usuarioLogeado()).thenReturn(propietario.getId());

        // Reasignar al colaborador desde el modal de edición en vista tablero
        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Tarea reasignada")
                        .param("estado", "En progreso")
                        .param("dificultad", "Alta")
                        .param("prioridad", "High")
                        .param("duracion", "45")
                        .param("actualizarAsignacion", "true")
                        .param("idUsuarioAsignado", colaborador.getId().toString())
                        .param("vista", "tablero"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipo.getId() + "/tareas?vista=tablero"));

        TareaData actualizada = tareaService.findById(tarea.getId());
        assertThat(actualizada.getTitulo()).isEqualTo("Tarea reasignada");
        assertThat(actualizada.getEstado()).isEqualTo("En progreso");
        assertThat(actualizada.getUsuarioId()).isEqualTo(colaborador.getId());

        // Desasignar dejando idUsuarioAsignado vacío
        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Tarea sin asignar")
                        .param("estado", "En progreso")
                        .param("dificultad", "Alta")
                        .param("prioridad", "High")
                        .param("duracion", "45")
                        .param("actualizarAsignacion", "true")
                        .param("idUsuarioAsignado", "")
                        .param("vista", "tablero"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipo.getId() + "/tareas?vista=tablero"));

        assertThat(tareaService.findById(tarea.getId()).getUsuarioId()).isNull();
    }

    @Test
    public void vistaInicialSinTareasDeEquipoMuestraPersonalesYMensajeInformativo() throws Exception {
        // GIVEN: un usuario con tareas personales pero sin tareas de equipo asignadas
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        equipoService.crearEquipo("Equipo Sin Asignaciones", usuarioId);

        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN / THEN: la vista inicial muestra tareas personales y el mensaje informativo en la sección de equipo
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"seccionTareasPersonales\""),
                        containsString("Tareas personales"),
                        containsString("Lavar coche"),
                        containsString("Renovar DNI"),
                        containsString("id=\"seccionTareasEquipo\""),
                        containsString("Tareas de equipo asignadas"),
                        containsString("id=\"sinTareasEquipoAsignadas\""),
                        containsString("No tienes tareas de equipo asignadas en este momento."),
                        not(containsString("Equipo Sin Asignaciones"))
                )));
    }

    @Test
    public void vistaInicialMuestraTareasDeEquipoAgrupadasPorEquipoYExcluyeAjenasOSinAsignar() throws Exception {
        // GIVEN: un usuario con tareas asignadas en dos equipos, otro equipo sin tareas asignadas y tareas ajenas/libres
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        UsuarioData companero = new UsuarioData();
        companero.setEmail("companero-vista@ua");
        companero.setPassword("456");
        Long companeroId = usuarioService.registrar(companero).getId();

        EquipoData equipoZeta = equipoService.crearEquipo("Equipo Zeta", usuarioId);
        EquipoData equipoAlfa = equipoService.crearEquipo("Equipo Alfa", usuarioId);
        EquipoData equipoVacio = equipoService.crearEquipo("Equipo Vacio", usuarioId);
        equipoService.añadirUsuarioAEquipo(equipoAlfa.getId(), companeroId);
        equipoService.añadirUsuarioAEquipo(equipoVacio.getId(), companeroId);

        TareaData tareaAlfa = tareaService.nuevaTareaEquipo(
                equipoAlfa.getId(), usuarioId, "Implementar login", "En progreso", "Alta", "High", 60, usuarioId);
        TareaData tareaZeta = tareaService.nuevaTareaEquipo(
                equipoZeta.getId(), usuarioId, "Preparar deploy", "Pendiente", "Moderada", "Critical", 45, usuarioId);
        tareaService.nuevaTareaEquipo(
                equipoAlfa.getId(), usuarioId, "Tarea sin asignar", "Pendiente", "Baja", "Low", 15, null);
        tareaService.nuevaTareaEquipo(
                equipoAlfa.getId(), usuarioId, "Tarea de otro usuario", "Pendiente", "Alta", "High", 30, companeroId);
        tareaService.nuevaTareaEquipo(
                equipoVacio.getId(), usuarioId, "Tarea ajena en equipo vacio", "Pendiente", "Baja", "Low", 10, companeroId);

        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN / THEN: aparecen agrupadas por equipo, sin tareas ajenas/sin asignar ni bloques vacíos
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Equipo Alfa"),
                        containsString("Equipo Zeta"),
                        containsString("Implementar login"),
                        containsString("Preparar deploy"),
                        containsString("/tareas/" + tareaAlfa.getId() + "?origen=mis-tareas"),
                        containsString("/tareas/" + tareaZeta.getId() + "?origen=mis-tareas"),
                        containsString("/equipos/" + equipoAlfa.getId() + "/tareas"),
                        containsString("/equipos/" + equipoZeta.getId() + "/tareas"),
                        not(containsString("Tarea sin asignar")),
                        not(containsString("Tarea de otro usuario")),
                        not(containsString("Equipo Vacio")),
                        not(containsString("id=\"sinTareasEquipoAsignadas\""))
                )))
                .andReturn().getResponse().getContentAsString();

        assertThat(html.indexOf("Equipo Alfa")).isLessThan(html.indexOf("Equipo Zeta"));
    }

    @Test
    public void desasignarOReasignarTareaDeEquipoDesapareceInmediatamenteDeVistaInicial() throws Exception {
        // GIVEN: un equipo con propietario y colaborador y dos tareas asignadas al propietario
        Long propietarioId = addUsuarioTareasBD().get("usuarioId");
        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colab-reasig@ua");
        colaborador.setPassword("456");
        Long colaboradorId = usuarioService.registrar(colaborador).getId();

        EquipoData equipo = equipoService.crearEquipo("Equipo Dinamico", propietarioId);
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaboradorId);

        TareaData tareaDesasignar = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietarioId, "Tarea para desasignar", "Pendiente", "Baja", "Low", 20, propietarioId);
        TareaData tareaReasignar = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietarioId, "Tarea para reasignar", "En progreso", "Alta", "High", 40, propietarioId);

        when(managerUserSession.usuarioLogeado()).thenReturn(propietarioId);
        this.mockMvc.perform(get("/usuarios/" + propietarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Tarea para desasignar"),
                        containsString("Tarea para reasignar")
                )));

        // WHEN: desasignamos la primera y reasignamos la segunda al colaborador
        tareaService.asignarTareaEquipo(equipo.getId(), propietarioId, tareaDesasignar.getId(), null);
        tareaService.asignarTareaEquipo(equipo.getId(), propietarioId, tareaReasignar.getId(), colaboradorId);

        // THEN: ambas desaparecen de la vista inicial del propietario y la reasignada aparece en la del colaborador
        this.mockMvc.perform(get("/usuarios/" + propietarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"sinTareasEquipoAsignadas\""),
                        not(containsString("Tarea para desasignar")),
                        not(containsString("Tarea para reasignar")),
                        not(containsString("Equipo Dinamico"))
                )));

        when(managerUserSession.usuarioLogeado()).thenReturn(colaboradorId);
        this.mockMvc.perform(get("/usuarios/" + colaboradorId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Equipo Dinamico"),
                        containsString("Tarea para reasignar"),
                        not(containsString("Tarea para desasignar"))
                )));
    }

    @Test
    public void vistaInicialRespetaPermisosPorRolYPermiteNavegarADetalleYEquipo() throws Exception {
        // GIVEN: un usuario con distintos roles en tres equipos (PROPIETARIO, COORDINADOR, COLABORADOR)
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("roles-vista@ua");
        usuario.setNombre("Usuario Roles");
        usuario.setPassword("123");
        Long usuarioId = usuarioService.registrar(usuario).getId();

        UsuarioData otroPropietario = new UsuarioData();
        otroPropietario.setEmail("otro-prop-vista@ua");
        otroPropietario.setPassword("456");
        Long otroPropietarioId = usuarioService.registrar(otroPropietario).getId();

        EquipoData equipoPropio = equipoService.crearEquipo("Equipo Propio", usuarioId);
        EquipoData equipoCoord = equipoService.crearEquipo("Equipo Coord", otroPropietarioId);
        EquipoData equipoColab = equipoService.crearEquipo("Equipo Colab", otroPropietarioId);

        equipoService.añadirUsuarioAEquipo(equipoCoord.getId(), usuarioId);
        equipoService.asignarRolCoordinador(equipoCoord.getId(), otroPropietarioId, usuarioId);
        equipoService.añadirUsuarioAEquipo(equipoColab.getId(), usuarioId);

        TareaData tareaPropio = tareaService.nuevaTareaEquipo(
                equipoPropio.getId(), usuarioId, "Tarea como propietario", "Pendiente", "Alta", "High", 30, usuarioId);
        TareaData tareaCoord = tareaService.nuevaTareaEquipo(
                equipoCoord.getId(), otroPropietarioId, "Tarea como coordinador", "Pendiente", "Moderada", "Medium", 20, usuarioId);
        TareaData tareaColab = tareaService.nuevaTareaEquipo(
                equipoColab.getId(), otroPropietarioId, "Tarea como colaborador", "Pendiente", "Baja", "Low", 15, usuarioId);

        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN / THEN: las acciones visibles en la vista inicial respetan cada rol
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        // Propietario: editar y borrar
                        containsString("/equipos/" + equipoPropio.getId() + "/tareas/" + tareaPropio.getId() + "/editar"),
                        containsString("data-delete-url=\"/equipos/" + equipoPropio.getId() + "/tareas/" + tareaPropio.getId() + "\""),
                        // Coordinador: editar pero NO borrar
                        containsString("/equipos/" + equipoCoord.getId() + "/tareas/" + tareaCoord.getId() + "/editar"),
                        not(containsString("data-delete-url=\"/equipos/" + equipoCoord.getId() + "/tareas/" + tareaCoord.getId() + "\"")),
                        // Colaborador: ni editar ni borrar
                        not(containsString("/equipos/" + equipoColab.getId() + "/tareas/" + tareaColab.getId() + "/editar")),
                        not(containsString("data-delete-url=\"/equipos/" + equipoColab.getId() + "/tareas/" + tareaColab.getId() + "\""))
                )));

        // Navegar al detalle desde "mis-tareas" como colaborador no muestra botón Editar y permite volver a "Mis tareas"
        this.mockMvc.perform(get("/tareas/" + tareaColab.getId()).param("origen", "mis-tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Tarea como colaborador"),
                        containsString("Volver a mis tareas"),
                        containsString("/usuarios/" + usuarioId + "/tareas"),
                        not(containsString("Editar tarea"))
                )));

        // Navegar al detalle desde "mis-tareas" como coordinador sí muestra botón Editar
        this.mockMvc.perform(get("/tareas/" + tareaCoord.getId()).param("origen", "mis-tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Tarea como coordinador"),
                        containsString("Volver a mis tareas"),
                        containsString("Editar tarea"),
                        containsString("/equipos/" + equipoCoord.getId() + "/tareas/" + tareaCoord.getId() + "/editar")
                )));
    }

    @Test
    public void crearTareaConYSinDescripcionYConsultarEnDetalle() throws Exception {
        // GIVEN: un usuario logeado
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN: crea una tarea con descripción y otra sin descripción
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Preparar demo final")
                        .param("descripcion", "Probar flujo completo y preparar diapositivas.")
                        .param("estado", "Pendiente")
                        .param("dificultad", "Moderada")
                        .param("prioridad", "High")
                        .param("duracion", "60"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Tarea sin descripcion")
                        .param("descripcion", "")
                        .param("estado", "Pendiente")
                        .param("dificultad", "Trivial")
                        .param("prioridad", "Low")
                        .param("duracion", "15"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN: ambas se persisten y su detalle muestra la descripción o el aviso "Sin descripción"
        TareaData conDesc = tareaService.buscarTareaPorTitulo(usuarioId, "Preparar demo final");
        TareaData sinDesc = tareaService.buscarTareaPorTitulo(usuarioId, "Tarea sin descripcion");
        assertThat(conDesc.getDescripcion()).isEqualTo("Probar flujo completo y preparar diapositivas.");
        assertThat(sinDesc.getDescripcion()).isNull();

        this.mockMvc.perform(get("/tareas/" + conDesc.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Preparar demo final"),
                        containsString("Probar flujo completo y preparar diapositivas.")
                )));

        this.mockMvc.perform(get("/tareas/" + sinDesc.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Tarea sin descripcion"),
                        containsString("Sin descripción")
                )));
    }

    @Test
    public void modificarYVaciarDescripcionDeTareaConservandoRestoDeDatos() throws Exception {
        // GIVEN: una tarea personal con descripción inicial
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                usuarioId, "Documentar proyecto", "En progreso", "Alta", "High", 90,
                null, "Primera version de la documentacion.");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // El formulario de edición precarga la descripción actual
        this.mockMvc.perform(get("/tareas/" + tarea.getId() + "/editar"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Primera version de la documentacion.")));

        // WHEN: modificamos la descripción
        this.mockMvc.perform(post("/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Documentar proyecto")
                        .param("descripcion", "Versión definitiva revisada.")
                        .param("estado", "En progreso")
                        .param("dificultad", "Alta")
                        .param("prioridad", "High")
                        .param("duracion", "90"))
                .andExpect(status().is3xxRedirection());

        // THEN: la nueva descripción sustituye a la anterior
        assertThat(tareaService.findById(tarea.getId()).getDescripcion())
                .isEqualTo("Versión definitiva revisada.");

        // WHEN: vaciamos la descripción
        this.mockMvc.perform(post("/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Documentar proyecto")
                        .param("descripcion", "")
                        .param("estado", "En progreso")
                        .param("dificultad", "Alta")
                        .param("prioridad", "High")
                        .param("duracion", "90"))
                .andExpect(status().is3xxRedirection());

        // THEN: queda sin descripción conservando el título y el resto de datos
        TareaData vaciada = tareaService.findById(tarea.getId());
        assertThat(vaciada.getDescripcion()).isNull();
        assertThat(vaciada.getTitulo()).isEqualTo("Documentar proyecto");
        assertThat(vaciada.getEstado()).isEqualTo("En progreso");
        assertThat(vaciada.getDificultad()).isEqualTo("Alta");
        assertThat(vaciada.getPrioridad()).isEqualTo("High");
        assertThat(vaciada.getDuracion()).isEqualTo(90);
    }

    @Test
    public void otroUsuarioNoPuedeConsultarNiModificarDescripcionDeTareaAjena() throws Exception {
        // GIVEN: dos usuarios y una tarea personal del primero con descripción
        Long propietarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tareaPrivada = tareaService.nuevaTareaUsuario(
                propietarioId, "Tarea confidencial", "Pendiente", "Baja", "Low", 20,
                null, "Solo visible para su propietario.");

        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro-web-desc@ua");
        otro.setPassword("456");
        Long otroId = usuarioService.registrar(otro).getId();

        when(managerUserSession.usuarioLogeado()).thenReturn(otroId);

        // WHEN / THEN: el otro usuario recibe 401 al consultar o intentar modificar la descripción
        this.mockMvc.perform(get("/tareas/" + tareaPrivada.getId()))
                .andExpect(status().isUnauthorized());

        this.mockMvc.perform(get("/tareas/" + tareaPrivada.getId() + "/editar"))
                .andExpect(status().isUnauthorized());

        this.mockMvc.perform(post("/tareas/" + tareaPrivada.getId() + "/editar")
                        .param("titulo", "Tarea confidencial")
                        .param("descripcion", "Intento no autorizado")
                        .param("estado", "Pendiente")
                        .param("dificultad", "Baja")
                        .param("prioridad", "Low")
                        .param("duracion", "20"))
                .andExpect(status().isUnauthorized());

        assertThat(tareaService.findById(tareaPrivada.getId()).getDescripcion())
                .isEqualTo("Solo visible para su propietario.");
    }

    @Test
    public void crearYModificarDescripcionEnTareaDeEquipoDesdeControlador() throws Exception {
        // GIVEN: un equipo con propietario y colaborador
        Long propietarioId = addUsuarioTareasBD().get("usuarioId");
        UsuarioData colaborador = new UsuarioData();
        colaborador.setEmail("colab-web-desc@ua");
        colaborador.setPassword("456");
        Long colaboradorId = usuarioService.registrar(colaborador).getId();

        EquipoData equipo = equipoService.crearEquipo("Equipo Web Desc", propietarioId);
        equipoService.añadirUsuarioAEquipo(equipo.getId(), colaboradorId);

        // WHEN: el propietario crea una tarea de equipo con descripción y luego la edita
        when(managerUserSession.usuarioLogeado()).thenReturn(propietarioId);
        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/nueva")
                        .param("titulo", "Configurar servidor")
                        .param("descripcion", "Instalar Java 11 y PostgreSQL.")
                        .param("estado", "Pendiente")
                        .param("dificultad", "Alta")
                        .param("prioridad", "High")
                        .param("duracion", "60"))
                .andExpect(status().is3xxRedirection());

        TareaData creada = tareaService.tareasEquipo(equipo.getId(), propietarioId).get(0);
        assertThat(creada.getDescripcion()).isEqualTo("Instalar Java 11 y PostgreSQL.");

        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + creada.getId() + "/editar")
                        .param("titulo", "Configurar servidor")
                        .param("descripcion", "Añadir también copia de seguridad diaria.")
                        .param("estado", "En progreso")
                        .param("dificultad", "Alta")
                        .param("prioridad", "High")
                        .param("duracion", "90"))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(creada.getId()).getDescripcion())
                .isEqualTo("Añadir también copia de seguridad diaria.");

        // THEN: un colaborador no puede modificar la descripción de la tarea de equipo
        when(managerUserSession.usuarioLogeado()).thenReturn(colaboradorId);
        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + creada.getId() + "/editar")
                        .param("titulo", "Configurar servidor")
                        .param("descripcion", "Cambio sin permiso"))
                .andExpect(status().isForbidden());
        assertThat(tareaService.findById(creada.getId()).getDescripcion())
                .isEqualTo("Añadir también copia de seguridad diaria.");
    }

    @Test
    public void gestionarSubtareasDeTareaPersonalDesdeModalFlotanteYBadgeDeProgreso() throws Exception {
        // GIVEN: un usuario con una tarea personal y otro usuario ajeno
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        UsuarioData otro = new UsuarioData();
        otro.setEmail("ajeno-submodal@ua");
        otro.setPassword("456");
        Long otroId = usuarioService.registrar(otro).getId();

        // Otro usuario no puede consultar el JSON de subtareas de una tarea personal ajena
        when(managerUserSession.usuarioLogeado()).thenReturn(otroId);
        this.mockMvc.perform(get("/tareas/" + tareaId + "/subtareas/json"))
                .andExpect(status().isUnauthorized());

        // WHEN: el propietario crea, completa, edita y consulta subtareas vía AJAX (modal flotante)
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        this.mockMvc.perform(post("/tareas/" + tareaId + "/subtareas")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .param("titulo", "Subtarea modal")
                        .param("descripcion", "Detalle inicial"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Subtarea modal"),
                        containsString("\"total\":1"),
                        containsString("\"completadas\":0")
                )));

        Long subtareaId = subtareaService.subtareasTarea(tareaId).get(0).getId();

        this.mockMvc.perform(post("/tareas/" + tareaId + "/subtareas/" + subtareaId + "/estado")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .param("completada", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("\"completadas\":1"),
                        containsString("\"porcentaje\":100")
                )));

        this.mockMvc.perform(post("/tareas/" + tareaId + "/subtareas/" + subtareaId + "/editar")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .param("titulo", "Subtarea modal editada")
                        .param("descripcion", "Detalle actualizado"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Subtarea modal editada"),
                        containsString("Detalle actualizado")
                )));

        // THEN: el listado muestra el badge de progreso, el desplegable inline y el modal de subtareas
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"modalDetalleSubtareas\""),
                        containsString("id=\"formModalNuevaSubtarea\""),
                        containsString("data-subtareas-toggle-tarea-id=\"" + tareaId + "\""),
                        containsString("id=\"subtareasExpand-" + tareaId + "\""),
                        containsString("1/1")
                )));

        // Eliminar subtarea vía AJAX
        this.mockMvc.perform(post("/tareas/" + tareaId + "/subtareas/" + subtareaId + "/eliminar")
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"total\":0")));
    }
}
