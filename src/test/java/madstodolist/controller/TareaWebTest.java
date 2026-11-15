package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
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
    public void getFormNuevaTareaIncluyeCampoEstado() throws Exception {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el formulario de nueva tarea contiene el select de estado
        // con los tres valores posibles

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/nueva"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"estado\"")))
                .andExpect(content().string(containsString("value=\"Pendiente\"")))
                .andExpect(content().string(containsString("value=\"En progreso\"")))
                .andExpect(content().string(containsString("value=\"Completada\"")));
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
    public void getFormEditarTareaMuestraEstadoActual() throws Exception {
        // GIVEN
        // una tarea con estado "Completada"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData completada = tareaService.nuevaTareaUsuario(usuarioId, "Entregar informe", "Completada");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        String html = this.mockMvc.perform(get("/tareas/" + completada.getId() + "/editar"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN
        // el select de estado aparece con la opción "Completada" preseleccionada
        // (el lookahead permite que value y selected salgan en cualquier orden)
        assertThat(html).containsPattern("<option(?=[^>]*value=\"Completada\")[^>]*selected");
    }

    @Test
    public void postEditarTareaModificaEstado() throws Exception {
        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // modificamos la tarea cambiando su estado a "Completada",

        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar coche")
                        .param("estado", "Completada"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        // la tarea en la BD tiene el nuevo estado
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo("Completada");
    }

    @Test
    public void getDescripcionTareaMuestraEstado() throws Exception {
        // GIVEN
        // una tarea con estado "En progreso"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData enProgreso = tareaService.nuevaTareaUsuario(usuarioId, "Preparar examen", "En progreso");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // la página de descripción muestra el título, el estado
        // y el badge con el color fosforescente asociado

        this.mockMvc.perform(get("/tareas/" + enProgreso.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Preparar examen")))
                .andExpect(content().string(containsString("En progreso")))
                .andExpect(content().string(containsString("background-color:#ff00cc")));
    }

    @Test
    public void listaTareasMuestraColoresPorEstado() throws Exception {
        // GIVEN
        // dos tareas "Pendiente" (addUsuarioTareasBD) y una "Completada"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Tarea terminada", "Completada");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el listado muestra el badge de color de cada estado:
        // amarillo para Pendiente y verde para Completada

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("background-color:#ccff00")))
                .andExpect(content().string(containsString("background-color:#39ff14")));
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
                        not(containsString("navbar-brand"))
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
}
