package madstodolist.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StreamUtils;

import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.FotoPerfilService;
import madstodolist.service.UsuarioService;

// MockMvc no aplica los límites de subida: se arranca también el servidor real para
// probarlos. Los valores son los de application.properties, que los tests no cargan
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.servlet.multipart.max-file-size=2MB",
        "server.tomcat.max-swallow-size=50MB"})
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class FotoPerfilWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private FotoPerfilService fotoPerfilService;

    @Autowired
    private EquipoService equipoService;

    private Long crearUsuario(String nombre, boolean administrador) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(nombre + "@ua.es");
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        usuario.setAdministrador(administrador);
        return usuarioService.registrar(usuario).getId();
    }

    private MockHttpSession sesion(Long usuarioId) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("idUsuarioLogeado", usuarioId);
        return session;
    }

    // Genera una imagen cuadrada real en el formato ("png", "jpg"...) y lado indicados
    private byte[] crearImagen(String formato, int lado) throws IOException {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(lado, lado, BufferedImage.TYPE_INT_RGB), formato, salida);
        return salida.toByteArray();
    }

    private MockMultipartFile archivo(byte[] contenido) {
        return new MockMultipartFile("foto", "foto.png", "image/png", contenido);
    }

    private String urlFoto(Long usuarioId) {
        return "/usuarios/" + usuarioId + "/foto";
    }

    @Test
    public void usuarioSinFotoMuestraLaPredeterminada() throws Exception {
        // GIVEN
        Long usuarioId = crearUsuario("ana", false);
        byte[] predeterminada = StreamUtils.copyToByteArray(
                new ClassPathResource("static/img/perfil-predeterminado.svg").getInputStream());

        // WHEN, THEN
        // Se sirve la imagen predeterminada
        mockMvc.perform(get(urlFoto(usuarioId)).session(sesion(usuarioId)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andExpect(content().bytes(predeterminada));

        // Y el perfil permite subir una foto, pero no eliminarla
        mockMvc.perform(get("/cuenta").session(sesion(usuarioId)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("src=\"" + urlFoto(usuarioId) + "\"")))
                .andExpect(content().string(containsString("alt=\"Foto de perfil de ana\"")))
                .andExpect(content().string(containsString("action=\"/cuenta/foto\"")))
                .andExpect(content().string(containsString("Subir foto")))
                .andExpect(content().string(not(containsString("action=\"/cuenta/foto/eliminar\""))));
    }

    @Test
    public void subirFotoLaGuardaYSeMantieneEnOtraSesion() throws Exception {
        // GIVEN
        Long usuarioId = crearUsuario("ana", false);
        byte[] imagen = crearImagen("png", 1);

        // WHEN
        mockMvc.perform(multipart("/cuenta/foto").file(archivo(imagen)).session(sesion(usuarioId)))
                .andExpect(redirectedUrl("/cuenta"))
                .andExpect(flash().attribute("mensaje", "Foto de perfil actualizada correctamente"));

        // THEN
        // La foto se sirve en una sesión nueva
        mockMvc.perform(get(urlFoto(usuarioId)).session(sesion(usuarioId)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(imagen));

        // Y el perfil permite cambiarla o eliminarla
        mockMvc.perform(get("/cuenta").session(sesion(usuarioId)))
                .andExpect(content().string(containsString("Cambiar foto")))
                .andExpect(content().string(containsString("action=\"/cuenta/foto/eliminar\"")));
    }

    @Test
    public void cambiarFotoSustituyeLaAnteriorYNoSeUsaLaCopiaDelNavegador() throws Exception {
        // GIVEN
        // Un usuario con una foto que el navegador ya ha descargado
        Long usuarioId = crearUsuario("ana", false);
        fotoPerfilService.guardarFoto(usuarioId, crearImagen("png", 1));
        String etag = mockMvc.perform(get(urlFoto(usuarioId)).session(sesion(usuarioId)))
                .andExpect(header().string("Cache-Control", containsString("no-cache")))
                .andReturn().getResponse().getHeader("ETag");
        mockMvc.perform(get(urlFoto(usuarioId)).header("If-None-Match", etag).session(sesion(usuarioId)))
                .andExpect(status().isNotModified());
        byte[] nueva = crearImagen("jpg", 2);

        // WHEN
        mockMvc.perform(multipart("/cuenta/foto").file(archivo(nueva)).session(sesion(usuarioId)))
                .andExpect(redirectedUrl("/cuenta"));

        // THEN
        // La copia anterior deja de ser válida y se sirve la nueva
        mockMvc.perform(get(urlFoto(usuarioId)).header("If-None-Match", etag).session(sesion(usuarioId)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(nueva));
    }

    @Test
    public void eliminarFotoRecuperaLaPredeterminada() throws Exception {
        // GIVEN
        Long usuarioId = crearUsuario("ana", false);
        fotoPerfilService.guardarFoto(usuarioId, crearImagen("png", 1));

        // WHEN
        mockMvc.perform(post("/cuenta/foto/eliminar").session(sesion(usuarioId)))
                .andExpect(redirectedUrl("/cuenta"))
                .andExpect(flash().attribute("mensaje", "Foto de perfil eliminada correctamente"));

        // THEN
        assertThat(fotoPerfilService.tieneFoto(usuarioId)).isFalse();
        mockMvc.perform(get(urlFoto(usuarioId)).session(sesion(usuarioId)))
                .andExpect(content().contentType("image/svg+xml"));
    }

    @Test
    public void subirFormatoNoPermitidoMuestraErrorYConservaLaFoto() throws Exception {
        // GIVEN
        Long usuarioId = crearUsuario("ana", false);
        byte[] actual = crearImagen("png", 1);
        fotoPerfilService.guardarFoto(usuarioId, actual);

        // WHEN
        // Se sube un texto que dice ser una imagen PNG
        mockMvc.perform(multipart("/cuenta/foto").file(archivo("Esto no es una imagen".getBytes()))
                        .session(sesion(usuarioId)))
                .andExpect(redirectedUrl("/cuenta"))
                .andExpect(flash().attribute("error", "La foto debe ser una imagen JPG o PNG"));

        // THEN
        assertThat(fotoPerfilService.obtenerFoto(usuarioId).getContenido()).isEqualTo(actual);
        // El perfil muestra el mensaje recibido
        mockMvc.perform(get("/cuenta").session(sesion(usuarioId))
                        .flashAttr("error", "La foto debe ser una imagen JPG o PNG"))
                .andExpect(content().string(containsString("<span>La foto debe ser una imagen JPG o PNG</span>")));
    }

    @Test
    public void servidorRechazaFotoDemasiadoGrandeYElPerfilMuestraElError() throws Exception {
        // GIVEN
        // Un usuario que ha iniciado sesión en el servidor real
        Long usuarioId = crearUsuario("ana", false);
        MultiValueMap<String, Object> login = new LinkedMultiValueMap<>();
        login.add("eMail", "ana@ua.es");
        login.add("password", "123");
        String cookie = restTemplate.postForEntity("/login", login, String.class)
                .getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertThat(cookie).isNotNull();
        HttpHeaders cabeceras = new HttpHeaders();
        cabeceras.add(HttpHeaders.COOKIE, cookie.split(";")[0]);

        // Y una imagen de 5 MB
        MultiValueMap<String, Object> datos = new LinkedMultiValueMap<>();
        datos.add("foto", new ByteArrayResource(Arrays.copyOf(crearImagen("png", 1), 5 * 1024 * 1024)) {
            @Override
            public String getFilename() {
                return "foto.png";
            }
        });

        // WHEN
        ResponseEntity<String> subida = restTemplate.postForEntity("/cuenta/foto",
                new HttpEntity<>(datos, cabeceras), String.class);
        ResponseEntity<String> perfil = restTemplate.exchange("/cuenta", HttpMethod.GET,
                new HttpEntity<>(cabeceras), String.class);

        // THEN
        assertThat(subida.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(subida.getHeaders().getLocation().getPath()).isEqualTo("/cuenta");
        assertThat(perfil.getBody()).contains("<span>La foto no puede superar los 2 MB</span>");
        assertThat(fotoPerfilService.tieneFoto(usuarioId)).isFalse();
    }

    @Test
    public void otroUsuarioNoPuedeModificarNiEliminarUnaFotoAjena() throws Exception {
        // GIVEN
        // Ana tiene foto y Luis intenta actuar sobre ella
        Long anaId = crearUsuario("ana", false);
        Long luisId = crearUsuario("luis", false);
        byte[] fotoAna = crearImagen("png", 1);
        byte[] fotoLuis = crearImagen("png", 2);
        fotoPerfilService.guardarFoto(anaId, fotoAna);

        // WHEN, THEN
        // Aunque indique el identificador de Ana, solo cambia la foto de Luis
        mockMvc.perform(multipart("/cuenta/foto").file(archivo(fotoLuis))
                .param("id", anaId.toString()).param("usuarioId", anaId.toString())
                .session(sesion(luisId)));
        assertThat(fotoPerfilService.obtenerFoto(anaId).getContenido()).isEqualTo(fotoAna);
        assertThat(fotoPerfilService.obtenerFoto(luisId).getContenido()).isEqualTo(fotoLuis);

        mockMvc.perform(post("/cuenta/foto/eliminar")
                .param("id", anaId.toString()).param("usuarioId", anaId.toString())
                .session(sesion(luisId)));
        assertThat(fotoPerfilService.obtenerFoto(anaId).getContenido()).isEqualTo(fotoAna);
        assertThat(fotoPerfilService.tieneFoto(luisId)).isFalse();

        // Y la URL de la foto de Ana solo permite consultarla
        mockMvc.perform(multipart(urlFoto(anaId)).file(archivo(fotoLuis)).session(sesion(luisId)))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    public void sinSesionNoSePuedeVerSubirNiEliminarFotos() throws Exception {
        // GIVEN
        Long usuarioId = crearUsuario("ana", false);
        byte[] imagen = crearImagen("png", 1);
        fotoPerfilService.guardarFoto(usuarioId, imagen);

        // WHEN, THEN
        mockMvc.perform(get(urlFoto(usuarioId))).andExpect(status().isUnauthorized());
        mockMvc.perform(multipart("/cuenta/foto").file(archivo(crearImagen("png", 2))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/cuenta/foto/eliminar")).andExpect(status().isUnauthorized());
        assertThat(fotoPerfilService.obtenerFoto(usuarioId).getContenido()).isEqualTo(imagen);
    }

    @Test
    public void fotoSeMuestraEnMenuListadoDescripcionYMiembrosDeEquipo() throws Exception {
        // GIVEN
        // Un administrador y otro usuario que pertenece a un equipo
        Long adminId = crearUsuario("admin", true);
        Long anaId = crearUsuario("ana", false);
        EquipoData equipo = equipoService.crearEquipo("Desarrollo", anaId);
        String fotoAdmin = "src=\"" + urlFoto(adminId) + "\"";
        String fotoAna = "src=\"" + urlFoto(anaId) + "\"";

        // WHEN, THEN
        // En "Acerca de" solo aparece la foto del menú
        mockMvc.perform(get("/about").session(sesion(adminId)))
                .andExpect(content().string(containsString(fotoAdmin)));

        // En el resto de páginas aparece también la foto del otro usuario
        for (String url : new String[]{"/registrados", "/registrados/" + anaId,
                "/equipos/" + equipo.getId() + "/miembros"}) {
            mockMvc.perform(get(url).session(sesion(adminId)))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString(fotoAna)))
                    .andExpect(content().string(containsString("alt=\"Foto de perfil de ana\"")));
        }
    }
}
