package madstodolist.service;

import madstodolist.dto.RespuestaCopilotoIaData;
import madstodolist.dto.SubtareaData;
import madstodolist.dto.SubtareaSugeridaData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.ai.LlmProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class IaServiceTest {

    @Autowired
    private IaService iaService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private SubtareaService subtareaService;

    @MockBean
    private LlmProvider llmProvider;

    private UsuarioData crearUsuario(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("1234");
        return usuarioService.registrar(usuario);
    }

    @Test
    public void generarDescripcionTareaProponeDescripcionCoherenteDesdeTituloYContexto() {
        UsuarioData usuario = crearUsuario("ia@ua.es");
        when(llmProvider.generarJson(anyString(), anyString()))
                .thenReturn("{\"descripcion\": \"  Preparar las diapositivas de arquitectura, ensayar tiempos y revisar la demo en directo.  \"}");

        String descripcion = iaService.generarDescripcionTarea(
                usuario.getId(),
                "Preparar presentación del proyecto",
                "Incluir demo técnica"
        );

        assertThat(descripcion).isEqualTo("Preparar las diapositivas de arquitectura, ensayar tiempos y revisar la demo en directo.");
        verify(llmProvider).generarJson(anyString(), contains("Preparar presentación del proyecto"));
    }

    @Test
    public void generarDescripcionTareaFallaSiJsonEsMalformadoOTituloVacio() {
        UsuarioData usuario = crearUsuario("ia-err@ua.es");

        assertThatThrownBy(() -> iaService.generarDescripcionTarea(usuario.getId(), "   ", null))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("título");
        verifyNoInteractions(llmProvider);

        when(llmProvider.generarJson(anyString(), anyString())).thenReturn("{json-roto");
        assertThatThrownBy(() -> iaService.generarDescripcionTarea(usuario.getId(), "Revisar memoria", null))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("JSON");

        when(llmProvider.generarJson(anyString(), anyString())).thenReturn("{\"otroCampo\":\"valor\"}");
        assertThatThrownBy(() -> iaService.generarDescripcionTarea(usuario.getId(), "Revisar memoria", null))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("descripción");
    }

    @Test
    public void generarSubtareasDevuelveListaEstructuradaDeSubtareasSugeridas() {
        UsuarioData usuario = crearUsuario("ia-sub@ua.es");
        when(llmProvider.generarJson(anyString(), anyString()))
                .thenReturn("{\"subtareas\":["
                        + "{\"titulo\":\"Definir índice\",\"descripcion\":\"Estructurar los apartados principales\"},"
                        + "{\"titulo\":\"   \",\"descripcion\":\"Debe ignorarse por título vacío\"},"
                        + "{\"titulo\":\"Ensayar demo\",\"descripcion\":\"\"}"
                        + "]}");

        List<SubtareaSugeridaData> sugeridas = iaService.generarSubtareas(
                usuario.getId(),
                "Preparar defensa TFG",
                "Presentación de 15 minutos"
        );

        assertThat(sugeridas).hasSize(2);
        assertThat(sugeridas.get(0).getTitulo()).isEqualTo("Definir índice");
        assertThat(sugeridas.get(0).getDescripcion()).isEqualTo("Estructurar los apartados principales");
        assertThat(sugeridas.get(1).getTitulo()).isEqualTo("Ensayar demo");
        assertThat(sugeridas.get(1).getDescripcion()).isNull();
    }

    @Test
    public void generarYGuardarSubtareasEnTareaPersisteSubtareasParaElPropietario() {
        UsuarioData usuario = crearUsuario("ia-save-sub@ua.es");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                usuario.getId(), "Organizar viaje", "Pendiente", "Moderada", "Medium", 60, null, "Escapada de fin de semana");

        when(llmProvider.generarJson(anyString(), anyString()))
                .thenReturn("{\"subtareas\":["
                        + "{\"titulo\":\"Reservar alojamiento\",\"descripcion\":\"Comparar hoteles céntricos\"},"
                        + "{\"titulo\":\"Comprar billetes\",\"descripcion\":\"Ida y vuelta en tren\"}"
                        + "]}");

        List<SubtareaData> creadas = iaService.generarYGuardarSubtareasEnTarea(usuario.getId(), tarea.getId());

        assertThat(creadas).hasSize(2);
        List<SubtareaData> enBd = subtareaService.subtareasTarea(tarea.getId());
        assertThat(enBd)
                .extracting(SubtareaData::getTitulo)
                .containsExactly("Reservar alojamiento", "Comprar billetes");
    }

    @Test
    public void generarYGuardarSubtareasEnTareaImpideAccesoAOtroUsuarioSinInvocarLlm() {
        UsuarioData propietario = crearUsuario("propietario@ua.es");
        UsuarioData intruso = crearUsuario("intruso@ua.es");
        TareaData tareaAjena = tareaService.nuevaTareaUsuario(
                propietario.getId(), "Tarea confidencial", "Pendiente", "Alta", "High", 45);

        assertThatThrownBy(() -> iaService.generarYGuardarSubtareasEnTarea(intruso.getId(), tareaAjena.getId()))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("permisos");

        verifyNoInteractions(llmProvider);
        assertThat(subtareaService.subtareasTarea(tareaAjena.getId())).isEmpty();
    }

    @Test
    public void copilotoCreaMultiplesTareasConAtributosDescripcionYSubtareas() {
        UsuarioData usuario = crearUsuario("copiloto@ua.es");
        UsuarioData otroUsuario = crearUsuario("otro-copiloto@ua.es");

        String respuestaJson = "{"
                + "\"esSolicitudValida\": true,"
                + "\"mensaje\": \"He creado tus 2 tareas con sus subtareas.\","
                + "\"tareas\": ["
                + "  {"
                + "    \"titulo\": \"Preparar presentación del viernes\","
                + "    \"descripcion\": \"Elaborar diapositivas y repasar la exposición\","
                + "    \"prioridad\": \"alta\","
                + "    \"dificultad\": \"Alta\","
                + "    \"duracion\": 90,"
                + "    \"fechaLimite\": \"2026-12-18\","
                + "    \"subtareas\": ["
                + "      {\"titulo\": \"Crear diapositivas\", \"descripcion\": \"Diseño y esquema\"},"
                + "      {\"titulo\": \"Ensayar charla\", \"descripcion\": \"Medir tiempo\"}"
                + "    ]"
                + "  },"
                + "  {"
                + "    \"titulo\": \"Comprar ingredientes para la cena\","
                + "    \"descripcion\": \"Ir al supermercado antes de las 20:00\","
                + "    \"prioridad\": \"Medium\","
                + "    \"dificultad\": \"Baja\","
                + "    \"duracion\": 30,"
                + "    \"fechaLimite\": \"2026-12-10\","
                + "    \"subtareas\": ["
                + "      {\"titulo\": \"Hacer lista de compra\", \"descripcion\": \"Revisar nevera\"}"
                + "    ]"
                + "  }"
                + "]"
                + "}";

        when(llmProvider.generarJson(anyString(), anyString())).thenReturn(respuestaJson);

        RespuestaCopilotoIaData respuesta = iaService.procesarMensajeCopiloto(
                usuario.getId(),
                "Tengo que preparar la presentación del viernes con prioridad alta y comprar ingredientes para la cena de hoy"
        );

        assertThat(respuesta.isAceptada()).isTrue();
        assertThat(respuesta.getMensaje()).contains("2 tareas");
        assertThat(respuesta.getTareasCreadas()).hasSize(2);

        List<TareaData> tareasUsuario = tareaService.allTareasUsuario(usuario.getId());
        assertThat(tareasUsuario).hasSize(2);
        assertThat(tareaService.allTareasUsuario(otroUsuario.getId())).isEmpty();

        TareaData presentacion = respuesta.getTareasCreadas().get(0).getTarea();
        assertThat(presentacion.getTitulo()).isEqualTo("Preparar presentación del viernes");
        assertThat(presentacion.getPrioridad()).isEqualTo("High");
        assertThat(presentacion.getDificultad()).isEqualTo("Alta");
        assertThat(presentacion.getDuracion()).isEqualTo(90);
        assertThat(presentacion.getFechaLimite()).isEqualTo(LocalDate.of(2026, 12, 18));
        assertThat(presentacion.getDescripcion()).isEqualTo("Elaborar diapositivas y repasar la exposición");
        assertThat(subtareaService.subtareasTarea(presentacion.getId())).hasSize(2);

        TareaData compra = respuesta.getTareasCreadas().get(1).getTarea();
        assertThat(compra.getPrioridad()).isEqualTo("Medium");
        assertThat(subtareaService.subtareasTarea(compra.getId())).hasSize(1);
    }

    @Test
    public void copilotoAplicaGuardrailsYNoCreaNadaAntePeticionIrrelevante() {
        UsuarioData usuario = crearUsuario("guardrail@ua.es");

        // Caso 1: el modelo rechaza explícitamente la solicitud fuera de ámbito
        when(llmProvider.generarJson(anyString(), anyString()))
                .thenReturn("{\"esSolicitudValida\": false, \"mensaje\": \"Solo puedo ayudarte a crear o gestionar tareas.\", \"tareas\": []}");

        RespuestaCopilotoIaData rechazo1 = iaService.procesarMensajeCopiloto(usuario.getId(), "¿Qué tiempo hace hoy?");
        assertThat(rechazo1.isAceptada()).isFalse();
        assertThat(rechazo1.getTareasCreadas()).isEmpty();
        assertThat(rechazo1.getMensaje()).contains("tareas");
        assertThat(tareaService.allTareasUsuario(usuario.getId())).isEmpty();

        // Caso 2: guardrail en backend si el modelo marca válida pero no aporta ninguna tarea con título válido
        when(llmProvider.generarJson(anyString(), anyString()))
                .thenReturn("{\"esSolicitudValida\": true, \"mensaje\": \"\", \"tareas\": [{\"titulo\": \"   \"}]}");

        RespuestaCopilotoIaData rechazo2 = iaService.procesarMensajeCopiloto(usuario.getId(), "Cuéntame un chiste");
        assertThat(rechazo2.isAceptada()).isFalse();
        assertThat(rechazo2.getTareasCreadas()).isEmpty();
        assertThat(rechazo2.getMensaje()).isEqualTo(IaService.MENSAJE_GUARDRAIL_POR_DEFECTO);
        assertThat(tareaService.allTareasUsuario(usuario.getId())).isEmpty();
    }

    @Test
    public void copilotoPropagaErrorControladoSiLlmFallaODevuelveJsonInvalidoSinCorromperBd() {
        UsuarioData usuario = crearUsuario("fallo-ia@ua.es");

        when(llmProvider.generarJson(anyString(), anyString()))
                .thenThrow(new IaServiceException("El servicio de IA tardó demasiado en responder (timeout)."));

        assertThatThrownBy(() -> iaService.procesarMensajeCopiloto(usuario.getId(), "Añade tarea estudiar examen"))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("timeout");
        assertThat(tareaService.allTareasUsuario(usuario.getId())).isEmpty();

        doReturn("respuesta-no-json").when(llmProvider).generarJson(anyString(), anyString());

        assertThatThrownBy(() -> iaService.procesarMensajeCopiloto(usuario.getId(), "Añade tarea estudiar examen"))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("JSON");
        assertThat(tareaService.allTareasUsuario(usuario.getId())).isEmpty();
    }
}
