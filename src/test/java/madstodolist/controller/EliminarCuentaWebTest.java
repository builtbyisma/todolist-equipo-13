package madstodolist.controller;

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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EliminarCuentaWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    private UsuarioData registrar(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre("Usuario de prueba");
        usuario.setPassword("123");
        return usuarioService.registrar(usuario);
    }

    private MockHttpSession sesion(Long usuarioId) {
        MockHttpSession sesion = new MockHttpSession();
        sesion.setAttribute("idUsuarioLogeado", usuarioId);
        return sesion;
    }

    @Test
    public void formularioMuestraConfirmacionSinEliminarCuenta() throws Exception {
        UsuarioData usuario = registrar("propio@ua.es");

        mockMvc.perform(get("/cuenta/eliminar").session(sesion(usuario.getId())))
                .andExpect(status().isOk())
                .andExpect(view().name("confirmarEliminarCuenta"))
                .andExpect(model().attributeExists("usuario", "perfil"))
                .andExpect(content().string(containsString("propio@ua.es")))
                .andExpect(content().string(containsString("Confirmar eliminación")));

        assertThat(usuarioService.findById(usuario.getId())).isNotNull();
    }

    @Test
    public void formularioSinSesionDevuelve401() throws Exception {
        mockMvc.perform(get("/cuenta/eliminar"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void eliminacionConfirmadaBorraCuentaYTareasPersonalesEInvalidaSesion() throws Exception {
        UsuarioData usuario = registrar("propio@ua.es");
        UsuarioData otro = registrar("otro@ua.es");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                usuario.getId(), "Tarea personal", "Pendiente", "Trivial", "Low", 0);
        MockHttpSession sesion = sesion(usuario.getId());

        mockMvc.perform(post("/cuenta/eliminar")
                        .session(sesion)
                        .param("confirmar", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        assertThat(usuarioService.findById(usuario.getId())).isNull();
        assertThat(tareaService.findById(tarea.getId())).isNull();
        assertThat(usuarioService.findById(otro.getId())).isNotNull();
        assertThat(sesion.isInvalid()).isTrue();
    }

    @Test
    public void sinParametroDeConfirmacionNoEliminaCuenta() throws Exception {
        UsuarioData usuario = registrar("propio@ua.es");
        MockHttpSession sesion = sesion(usuario.getId());

        mockMvc.perform(post("/cuenta/eliminar").session(sesion))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cuenta/eliminar"));

        assertThat(usuarioService.findById(usuario.getId())).isNotNull();
        assertThat(sesion.isInvalid()).isFalse();
    }

    @Test
    public void confirmacionFalseNoEliminaCuenta() throws Exception {
        UsuarioData usuario = registrar("propio@ua.es");
        MockHttpSession sesion = sesion(usuario.getId());

        mockMvc.perform(post("/cuenta/eliminar")
                        .session(sesion)
                        .param("confirmar", "false"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cuenta/eliminar"));

        assertThat(usuarioService.findById(usuario.getId())).isNotNull();
        assertThat(sesion.isInvalid()).isFalse();
    }

    @Test
    public void postSinSesionNoEliminaCuenta() throws Exception {
        UsuarioData usuario = registrar("propio@ua.es");

        mockMvc.perform(post("/cuenta/eliminar")
                        .param("confirmar", "true")
                        .param("usuarioId", usuario.getId().toString()))
                .andExpect(status().isUnauthorized());

        assertThat(usuarioService.findById(usuario.getId())).isNotNull();
    }

    @Test
    public void sesionDeUsuarioInexistenteNoEliminaCuenta() throws Exception {
        UsuarioData usuario = registrar("propio@ua.es");

        mockMvc.perform(post("/cuenta/eliminar")
                        .session(sesion(Long.MAX_VALUE))
                        .param("confirmar", "true"))
                .andExpect(status().isUnauthorized());

        assertThat(usuarioService.findById(usuario.getId())).isNotNull();
    }

    @Test
    public void parametrosManipuladosNoPermitenEliminarOtraCuenta() throws Exception {
        UsuarioData propio = registrar("propio@ua.es");
        UsuarioData ajeno = registrar("ajeno@ua.es");
        MockHttpSession sesion = sesion(propio.getId());

        mockMvc.perform(post("/cuenta/eliminar")
                        .session(sesion)
                        .param("confirmar", "true")
                        .param("id", ajeno.getId().toString())
                        .param("usuarioId", ajeno.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        assertThat(usuarioService.findById(propio.getId())).isNull();
        assertThat(usuarioService.findById(ajeno.getId())).isNotNull();
        assertThat(sesion.isInvalid()).isTrue();
    }

    @Test
    public void propietarioDeEquipoRecibeErrorYConservaSesionYCuenta() throws Exception {
        UsuarioData propietario = registrar("propietario@ua.es");
        EquipoData equipo = equipoService.crearEquipo("Equipo de prueba", propietario.getId());
        MockHttpSession sesion = sesion(propietario.getId());

        mockMvc.perform(post("/cuenta/eliminar")
                        .session(sesion)
                        .param("confirmar", "true"))
                .andExpect(status().isOk())
                .andExpect(view().name("confirmarEliminarCuenta"))
                .andExpect(model().attributeExists("usuario", "perfil", "error"))
                .andExpect(content().string(containsString(
                        "No se puede eliminar la cuenta mientras sea propietario de un equipo")));

        assertThat(usuarioService.findById(propietario.getId())).isNotNull();
        assertThat(equipoService.recuperarEquipo(equipo.getId())).isNotNull();
        assertThat(sesion.isInvalid()).isFalse();
    }

    @Test
    public void usuarioConTareasDeEquipoRecibeErrorYConservaSesionYCuenta() throws Exception {
        UsuarioData propietario = registrar("propietario@ua.es");
        UsuarioData miembro = registrar("miembro@ua.es");
        EquipoData equipo = equipoService.crearEquipo("Equipo de prueba", propietario.getId());
        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());
        equipoService.asignarRolCoordinador(
                equipo.getId(), propietario.getId(), miembro.getId());
        TareaData tarea = tareaService.nuevaTareaEquipo(
                equipo.getId(), miembro.getId(), "Tarea de equipo", "Pendiente", "Trivial", "Low", 0);
        MockHttpSession sesion = sesion(miembro.getId());

        mockMvc.perform(post("/cuenta/eliminar")
                        .session(sesion)
                        .param("confirmar", "true"))
                .andExpect(status().isOk())
                .andExpect(view().name("confirmarEliminarCuenta"))
                .andExpect(model().attributeExists("usuario", "perfil", "error"))
                .andExpect(content().string(containsString(
                        "No se puede eliminar la cuenta mientras tenga tareas de equipo")));

        assertThat(usuarioService.findById(miembro.getId())).isNotNull();
        assertThat(tareaService.findById(tarea.getId())).isNotNull();
        assertThat(sesion.isInvalid()).isFalse();
    }
}
