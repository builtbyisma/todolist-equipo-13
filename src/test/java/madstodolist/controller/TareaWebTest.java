package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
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
        TareaData tarea1 = tareaService.nuevaTareaUsuario(usuario.getId(), "Lavar coche", "Pendiente");
        tareaService.nuevaTareaUsuario(usuario.getId(), "Renovar DNI", tarea1.getEstado());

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
                "/tareas/" + ids.get("tareaId") + "/editar"
        };

        for (String ruta : rutas) {
            this.mockMvc.perform(get(ruta))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("<a class=\"navbar-brand\" href=\"/about\">ToDoList</a>")))
                    .andExpect(content().string(containsString("href=\"/usuarios/" + usuarioId + "/tareas\">Tareas</a>")))
                    .andExpect(content().string(containsString(">Usuario de tareas</button>")))
                    .andExpect(content().string(containsString(">Cuenta</span>")))
                    .andExpect(content().string(containsString("href=\"/logout\">Cerrar sesión Usuario de tareas</a>")))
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
                equipo.getId(), propietario.getId(), "Preparar entrega", "Pendiente");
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
        tareaService.nuevaTareaEquipo(equipo.getId(), propietario.getId(), "Tarea privada", "Pendiente");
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
        EquipoData equipo = equipoService.crearEquipo("Proyecto", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), coordinador.getId());
        equipoService.asignarRolCoordinador(equipo.getId(), propietario.getId(), coordinador.getId());
        when(managerUserSession.usuarioLogeado()).thenReturn(coordinador.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "href=\"/equipos/" + equipo.getId() + "/tareas/nueva\">")));
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas/nueva"))
                .andExpect(status().isOk())
                .andExpect(view().name("formNuevaTareaEquipo"))
                .andExpect(content().string(containsString("name=\"titulo\"")));

        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/nueva")
                        .param("titulo", "Revisar entrega"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(flash().attribute("mensaje", "Tarea creada correctamente"));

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
                equipo.getId(), propietario.getId(), "Título original", "Pendiente");
        when(managerUserSession.usuarioLogeado()).thenReturn(coordinador.getId());

        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "href=\"/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/editar\"")));
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/editar"))
                .andExpect(status().isOk())
                .andExpect(view().name("formEditarTareaEquipo"))
                .andExpect(model().attribute("equipo", equipo))
                .andExpect(model().attribute("tarea", tarea))
                .andExpect(model().attribute("tareaData", hasProperty("titulo", equalTo("Título original"))))
                .andExpect(content().string(containsString("name=\"titulo\"")));

        mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Título actualizado"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(flash().attribute("mensaje", "Tarea modificada correctamente"));

        TareaData actualizada = tareaService.findById(tarea.getId());
        assertThat(actualizada.getTitulo()).isEqualTo("Título actualizado");
        assertThat(actualizada.getEquipoId()).isEqualTo(equipo.getId());
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Título actualizado")));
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
                equipo.getId(), propietario.getId(), "Título original", "Pendiente");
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
                equipo.getId(), propietario.getId(), "Tarea privada", "Pendiente");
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
                equipoDos.getId(), propietarioDos.getId(), "Tarea de otro equipo", "Pendiente");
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
}
