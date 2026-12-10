package madstodolist.service;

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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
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
}
