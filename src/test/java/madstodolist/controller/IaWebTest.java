package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.IaServiceException;
import madstodolist.service.SubtareaService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import madstodolist.service.ai.LlmProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IaWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private SubtareaService subtareaService;

    @MockBean
    private ManagerUserSession managerUserSession;

    @MockBean
    private LlmProvider llmProvider;

    private UsuarioData registrarUsuario(String email, String nombre) {
        UsuarioData u = new UsuarioData();
        u.setEmail(email);
        u.setNombre(nombre);
        u.setPassword("1234");
        return usuarioService.registrar(u);
    }

    @Test
    public void usuarioAutenticadoVePestanaCopilotoIaYAccedeAlChat() throws Exception {
        UsuarioData usuario = registrarUsuario("chat@ua.es", "Ana");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());
        when(llmProvider.getModelo()).thenReturn("granite4:3b");
        when(llmProvider.getNombreProveedor()).thenReturn("ollama");

        mockMvc.perform(get("/usuarios/" + usuario.getId() + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Lumen")))
                .andExpect(content().string(containsString("/copiloto")))
                .andExpect(content().string(containsString("Generar con IA")));

        mockMvc.perform(get("/copiloto"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Lumen")))
                .andExpect(content().string(containsString("copilotoForm")))
                .andExpect(content().string(not(containsString("granite4:3b"))))
                .andExpect(content().string(not(containsString("CPU local"))));
    }

    @Test
    public void usuarioNoAutenticadoNoPuedeAccederAlCopilotoNiEndpointsIa() throws Exception {
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        mockMvc.perform(get("/copiloto"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/ia/copiloto/mensaje")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mensaje\":\"Crear tarea\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/ia/tareas/descripcion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Mi tarea\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void endpointGenerarDescripcionProponeTextoYControlaErroresDeOllama() throws Exception {
        UsuarioData usuario = registrarUsuario("desc-ia@ua.es", "Luis");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());
        when(llmProvider.generarJson(anyString(), anyString()))
                .thenReturn("{\"descripcion\":\"Preparar diapositivas y practicar demo técnica.\"}");

        mockMvc.perform(post("/ia/tareas/descripcion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Preparar presentación\",\"contexto\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descripcion").value("Preparar diapositivas y practicar demo técnica."));

        when(llmProvider.generarJson(anyString(), anyString()))
                .thenThrow(new IaServiceException("No se pudo conectar con el servicio local de Ollama."));

        mockMvc.perform(post("/ia/tareas/descripcion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Preparar presentación\",\"contexto\":\"\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error", containsString("Ollama")));
    }

    @Test
    public void endpointGenerarSubtareasPersisteParaPropietarioYBloqueaAOtroUsuario() throws Exception {
        UsuarioData propietario = registrarUsuario("prop-ia@ua.es", "Eva");
        UsuarioData otro = registrarUsuario("otro-ia@ua.es", "Carlos");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                propietario.getId(), "Organizar sprint", "Pendiente", "Moderada", "High", 60);

        // Otro usuario intenta generar subtareas -> 403 sin invocar LLM
        when(managerUserSession.usuarioLogeado()).thenReturn(otro.getId());
        mockMvc.perform(post("/ia/tareas/" + tarea.getId() + "/subtareas/generar"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("permisos")));
        verifyNoInteractions(llmProvider);
        assertThat(subtareaService.subtareasTarea(tarea.getId())).isEmpty();

        // Propietario genera subtareas -> 200 y persistidas en BD
        when(managerUserSession.usuarioLogeado()).thenReturn(propietario.getId());
        when(llmProvider.generarJson(anyString(), anyString()))
                .thenReturn("{\"subtareas\":["
                        + "{\"titulo\":\"Revisar backlog\",\"descripcion\":\"Priorizar historias\"},"
                        + "{\"titulo\":\"Estimar tareas\",\"descripcion\":\"Asignar puntos\"}"
                        + "]}");

        mockMvc.perform(post("/ia/tareas/" + tarea.getId() + "/subtareas/generar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generadas", hasSize(2)))
                .andExpect(jsonPath("$.subtareas", hasSize(2)))
                .andExpect(jsonPath("$.progreso.total").value(2));

        assertThat(subtareaService.subtareasTarea(tarea.getId())).hasSize(2);
    }

    @Test
    public void endpointCopilotoCreaMultiplesTareasYAplicaGuardrails() throws Exception {
        UsuarioData usuario = registrarUsuario("copiloto-web@ua.es", "Marta");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());

        // 1. Petición válida con 2 tareas
        when(llmProvider.generarJson(anyString(), anyString()))
                .thenReturn("{"
                        + "\"esSolicitudValida\":true,"
                        + "\"mensaje\":\"He creado 2 tareas.\","
                        + "\"tareas\":["
                        + "{\"titulo\":\"Preparar presentación\",\"descripcion\":\"Diapositivas\",\"prioridad\":\"High\",\"dificultad\":\"Alta\",\"duracion\":60,\"fechaLimite\":\"2026-12-18\",\"subtareas\":[{\"titulo\":\"Esquema\",\"descripcion\":\"\"}]},"
                        + "{\"titulo\":\"Comprar cena\",\"descripcion\":\"Supermercado\",\"prioridad\":\"Medium\",\"dificultad\":\"Baja\",\"duracion\":20,\"fechaLimite\":\"2026-12-10\",\"subtareas\":[]}"
                        + "]}");

        mockMvc.perform(post("/ia/copiloto/mensaje")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mensaje\":\"Preparar presentación del viernes prioridad alta y comprar cena hoy\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aceptada").value(true))
                .andExpect(jsonPath("$.tareasCreadas", hasSize(2)))
                .andExpect(jsonPath("$.tareasCreadas[0].tarea.prioridad").value("High"))
                .andExpect(jsonPath("$.tareasCreadas[0].subtareas", hasSize(1)));

        assertThat(tareaService.allTareasUsuario(usuario.getId())).hasSize(2);

        // 2. Petición irrelevante -> guardrail activo, no añade nada
        when(llmProvider.generarJson(anyString(), anyString()))
                .thenReturn("{\"esSolicitudValida\":false,\"mensaje\":\"Solo proceso solicitudes de tareas.\",\"tareas\":[]}");

        mockMvc.perform(post("/ia/copiloto/mensaje")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mensaje\":\"¿Qué tiempo hace hoy?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aceptada").value(false))
                .andExpect(jsonPath("$.tareasCreadas", hasSize(0)))
                .andExpect(jsonPath("$.mensaje", containsString("tareas")));

        assertThat(tareaService.allTareasUsuario(usuario.getId())).hasSize(2);
    }

    @Test
    public void endpointConfirmarEliminacionBorraSoloTareasPropiasTrasConfirmacion() throws Exception {
        UsuarioData usuario = registrarUsuario("confirm-del@ua.es", "Sofía");
        UsuarioData otro = registrarUsuario("otro-del@ua.es", "Mario");
        TareaData cancelada = tareaService.nuevaTareaUsuario(usuario.getId(), "Obsoleta", "Cancelada", "Baja", "Low", 0);
        TareaData ajena = tareaService.nuevaTareaUsuario(otro.getId(), "Ajena", "Cancelada", "Baja", "Low", 0);

        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());
        when(llmProvider.generarJson(anyString(), anyString()))
                .thenReturn("{\"esSolicitudValida\":true,\"accion\":\"ELIMINAR_TAREAS\",\"filtroEstado\":\"Cancelada\",\"tareasIds\":[]}");

        mockMvc.perform(post("/ia/copiloto/mensaje")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mensaje\":\"Borra mis tareas canceladas\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiereConfirmacion").value(true))
                .andExpect(jsonPath("$.tareasPendientesEliminar", hasSize(1)))
                .andExpect(jsonPath("$.tareasEliminadas", hasSize(0)));

        assertThat(tareaService.findById(cancelada.getId())).isNotNull();

        mockMvc.perform(post("/ia/copiloto/confirmar-eliminacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tareasIds\":[" + cancelada.getId() + "," + ajena.getId() + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tareasEliminadas", hasSize(1)))
                .andExpect(jsonPath("$.tareasEliminadas[0].id").value(cancelada.getId()));

        assertThat(tareaService.findById(cancelada.getId())).isNull();
        assertThat(tareaService.findById(ajena.getId())).isNotNull();
    }
}
