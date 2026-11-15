package madstodolist.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import madstodolist.dto.UsuarioData;
import madstodolist.service.UsuarioService;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class PerfilPropioWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Test
    public void usuarioAutenticadoPuedeConsultarSuPerfil() throws Exception {

        // GIVEN
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("usuario@ua.es");
        usuario.setNombre("Usuario de prueba");
        usuario.setPassword("123");

        usuario = usuarioService.registrar(usuario);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("idUsuarioLogeado", usuario.getId());

        // WHEN, THEN
        mockMvc.perform(get("/cuenta").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("perfilPropio"))
                .andExpect(content().string(
                        containsString("usuario@ua.es")))
                .andExpect(content().string(
                        containsString("Usuario de prueba")))
                .andExpect(content().string(
                        not(containsString("123"))));
    }

    @Test
    public void consultarPerfilSinSesionDevuelve401() throws Exception {

        mockMvc.perform(get("/cuenta"))
                .andExpect(status().isUnauthorized())
                .andExpect(status().reason("Usuario no autorizado"));
    }

    @Test
    public void consultarPerfilConSesionInvalidaDevuelve401() throws Exception {

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("idUsuarioLogeado", Long.MAX_VALUE);

        mockMvc.perform(get("/cuenta").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void modificarURLNoPermiteConsultarOtroPerfil() throws Exception {
        // GIVEN
        UsuarioData propio = new UsuarioData();
        propio.setEmail("propio@ua.es");
        propio.setNombre("Usuario propio");
        propio.setPassword("123");
        propio = usuarioService.registrar(propio);

        UsuarioData ajeno = new UsuarioData();
        ajeno.setEmail("ajeno@ua.es");
        ajeno.setNombre("Usuario ajeno");
        ajeno.setPassword("456");
        ajeno = usuarioService.registrar(ajeno);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("idUsuarioLogeado", propio.getId());

        // WHEN: intentar indicar el ID de otro usuario
        mockMvc.perform(get("/cuenta")
                        .param("id", ajeno.getId().toString())
                        .param("usuarioId", ajeno.getId().toString())
                        .session(session))

                // THEN: sigue mostrando el perfil propio
                .andExpect(status().isOk())
                .andExpect(view().name("perfilPropio"))
                .andExpect(content().string(
                        containsString("propio@ua.es")))
                .andExpect(content().string(
                        containsString("Usuario propio")))
                .andExpect(content().string(
                        not(containsString("ajeno@ua.es"))))
                .andExpect(content().string(
                        not(containsString("Usuario ajeno"))));
    }
}