package madstodolist.controller;

import madstodolist.dto.UsuarioData;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.text.SimpleDateFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EditarPerfilWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    private UsuarioData registrar(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("clave-original");
        return usuarioService.registrar(usuario);
    }

    private MockHttpSession sesion(Long idUsuario) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("idUsuarioLogeado", idUsuario);
        return session;
    }

    @Test
    public void formularioMuestraDatosDelUsuarioAutenticado() throws Exception {
        UsuarioData usuario = registrar("propio@ua.es", "Nombre original");

        mockMvc.perform(get("/cuenta/editar").session(sesion(usuario.getId())))
                .andExpect(status().isOk())
                .andExpect(view().name("formEditarPerfil"))
                .andExpect(model().attributeExists("editarPerfilData"))
                .andExpect(content().string(containsString("propio@ua.es")))
                .andExpect(content().string(containsString("Nombre original")))
                .andExpect(content().string(not(containsString("clave-original"))));
    }

    @Test
    public void formularioSinSesionDevuelve401() throws Exception {
        mockMvc.perform(get("/cuenta/editar"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void formularioConSesionInvalidaDevuelve401() throws Exception {
        mockMvc.perform(get("/cuenta/editar").session(sesion(Long.MAX_VALUE)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void guardarPerfilActualizaLosDatosYRedirige() throws Exception {
        UsuarioData usuario = registrar("antes@ua.es", "Nombre anterior");

        mockMvc.perform(post("/cuenta/editar")
                        .session(sesion(usuario.getId()))
                        .param("nombre", "Nombre nuevo")
                        .param("email", "despues@ua.es")
                        .param("fechaNacimiento", "2000-01-20"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cuenta"));

        UsuarioData actualizado = usuarioService.findById(usuario.getId());
        assertThat(actualizado.getNombre()).isEqualTo("Nombre nuevo");
        assertThat(actualizado.getEmail()).isEqualTo("despues@ua.es");
        assertThat(new SimpleDateFormat("yyyy-MM-dd")
                .format(actualizado.getFechaNacimiento())).isEqualTo("2000-01-20");
        assertThat(actualizado.getPassword()).isEqualTo("clave-original");
    }

    @Test
    public void correoDuplicadoMuestraErrorYNoGuardaCambios() throws Exception {
        UsuarioData propio = registrar("propio@ua.es", "Nombre original");
        registrar("ocupado@ua.es", "Otra persona");

        mockMvc.perform(post("/cuenta/editar")
                        .session(sesion(propio.getId()))
                        .param("nombre", "Nombre modificado")
                        .param("email", "ocupado@ua.es"))
                .andExpect(status().isOk())
                .andExpect(view().name("formEditarPerfil"))
                .andExpect(content().string(containsString("ya está registrado")));

        UsuarioData usuario = usuarioService.findById(propio.getId());
        assertThat(usuario.getNombre()).isEqualTo("Nombre original");
        assertThat(usuario.getEmail()).isEqualTo("propio@ua.es");
    }


    @Test
    public void correoVacioMuestraErrorYNoGuardaCambios() throws Exception {
        UsuarioData propio = registrar("propio@ua.es", "Nombre original");

        mockMvc.perform(post("/cuenta/editar")
                        .session(sesion(propio.getId()))
                        .param("nombre", "Nombre cambiado")
                        .param("email", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("formEditarPerfil"))
                .andExpect(content().string(containsString("El usuario no tiene email")));

        assertThat(usuarioService.findById(propio.getId()).getNombre())
                .isEqualTo("Nombre original");
    }

    @Test
    public void fechaInvalidaMuestraErrorYNoGuardaCambios() throws Exception {
        UsuarioData propio = registrar("propio@ua.es", "Nombre original");

        mockMvc.perform(post("/cuenta/editar")
                        .session(sesion(propio.getId()))
                        .param("nombre", "Nombre modificado")
                        .param("email", "nuevo@ua.es")
                        .param("fechaNacimiento", "fecha-invalida"))
                .andExpect(status().isOk())
                .andExpect(view().name("formEditarPerfil"))
                .andExpect(model().attributeExists("error"));

        assertThat(usuarioService.findById(propio.getId()).getEmail())
                .isEqualTo("propio@ua.es");
    }

    @Test
    public void guardarPerfilSinSesionNoModificaLaCuenta() throws Exception {
        UsuarioData usuario = registrar("propio@ua.es", "Nombre original");

        mockMvc.perform(post("/cuenta/editar")
                        .param("id", usuario.getId().toString())
                        .param("nombre", "Cambio no autorizado")
                        .param("email", "intruso@ua.es"))
                .andExpect(status().isUnauthorized());

        assertThat(usuarioService.findById(usuario.getId()).getEmail())
                .isEqualTo("propio@ua.es");
    }

    @Test
    public void parametrosManipuladosNoEditanOtraCuentaNiCambianPrivilegios() throws Exception {
        UsuarioData propio = registrar("propio@ua.es", "Propio");
        UsuarioData ajeno = registrar("ajeno@ua.es", "Ajeno");

        mockMvc.perform(post("/cuenta/editar")
                        .session(sesion(propio.getId()))
                        .param("id", ajeno.getId().toString())
                        .param("usuarioId", ajeno.getId().toString())
                        .param("nombre", "Propio actualizado")
                        .param("email", "propio-nuevo@ua.es")
                        .param("administrador", "true")
                        .param("bloqueado", "true")
                        .param("password", "clave-cambiada"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cuenta"));

        UsuarioData usuarioPropio = usuarioService.findById(propio.getId());
        UsuarioData usuarioAjeno = usuarioService.findById(ajeno.getId());
        assertThat(usuarioPropio.getNombre()).isEqualTo("Propio actualizado");
        assertThat(usuarioPropio.getEmail()).isEqualTo("propio-nuevo@ua.es");
        assertThat(usuarioPropio.isAdministrador()).isFalse();
        assertThat(usuarioPropio.isBloqueado()).isFalse();
        assertThat(usuarioPropio.getPassword()).isEqualTo("clave-original");
        assertThat(usuarioAjeno.getNombre()).isEqualTo("Ajeno");
        assertThat(usuarioAjeno.getEmail()).isEqualTo("ajeno@ua.es");
    }
}