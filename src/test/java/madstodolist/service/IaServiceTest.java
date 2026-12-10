package madstodolist.service;

import madstodolist.dto.UsuarioData;
import madstodolist.service.ai.LlmProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.verify;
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
}
