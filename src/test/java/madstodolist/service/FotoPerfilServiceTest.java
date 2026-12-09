package madstodolist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import madstodolist.dto.FotoPerfilData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.FotoPerfil;
import madstodolist.repository.FotoPerfilRepository;

// Sin @Transactional en los tests: usamos clean-db.sql para limpiar la BD
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class FotoPerfilServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    FotoPerfilService fotoPerfilService;

    @Autowired
    FotoPerfilRepository fotoPerfilRepository;

    // Inicializa en la BD un usuario sin foto y devuelve su identificador
    Long addUsuarioBD() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    // Genera una imagen cuadrada real en el formato ("png", "jpg"...) y lado indicados
    byte[] crearImagen(String formato, int lado) throws IOException {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(lado, lado, BufferedImage.TYPE_INT_RGB), formato, salida);
        return salida.toByteArray();
    }

    @Test
    public void guardarFotoPerfilSeGuardaEnBD() throws IOException {
        // GIVEN
        // Un usuario sin foto y una imagen PNG
        Long usuarioId = addUsuarioBD();
        byte[] imagen = crearImagen("png", 1);

        // WHEN
        fotoPerfilService.guardarFoto(usuarioId, imagen);

        // THEN
        // La foto queda asociada al usuario en la base de datos
        FotoPerfil foto = fotoPerfilRepository.findById(usuarioId).orElse(null);
        assertThat(foto).isNotNull();
        assertThat(foto.getContenido()).isEqualTo(imagen);
    }

    @Test
    public void guardarOtraFotoPerfilSustituyeALaAnterior() throws IOException {
        // GIVEN
        // Un usuario que ya tiene una foto
        Long usuarioId = addUsuarioBD();
        fotoPerfilService.guardarFoto(usuarioId, crearImagen("png", 1));
        byte[] nuevaImagen = crearImagen("png", 2);

        // WHEN
        fotoPerfilService.guardarFoto(usuarioId, nuevaImagen);

        // THEN
        // En la base de datos queda la nueva foto
        FotoPerfil foto = fotoPerfilRepository.findById(usuarioId).orElse(null);
        assertThat(foto).isNotNull();
        assertThat(foto.getContenido()).isEqualTo(nuevaImagen);
    }

    @Test
    public void guardarFotoPerfilDeUsuarioInexistenteLanzaExcepcion() throws IOException {
        // GIVEN
        // Una imagen y un identificador que no corresponde a ningún usuario
        byte[] imagen = crearImagen("png", 1);

        // WHEN, THEN
        // Se lanza una excepción indicando el motivo
        assertThatThrownBy(() -> fotoPerfilService.guardarFoto(Long.MAX_VALUE, imagen))
                .isInstanceOf(FotoPerfilServiceException.class)
                .hasMessage("El usuario no existe");
    }

    @Test
    public void guardarFotoPerfilDeTamañoMaximoSeGuardaEnBD() throws IOException {
        // GIVEN
        // Un usuario y una imagen PNG rellenada hasta ocupar exactamente 2 MB
        Long usuarioId = addUsuarioBD();
        byte[] imagen = Arrays.copyOf(crearImagen("png", 1), 2 * 1024 * 1024);

        // WHEN
        fotoPerfilService.guardarFoto(usuarioId, imagen);

        // THEN
        // La foto se guarda completa en la base de datos
        FotoPerfil foto = fotoPerfilRepository.findById(usuarioId).orElse(null);
        assertThat(foto).isNotNull();
        assertThat(foto.getContenido()).isEqualTo(imagen);
    }

    @Test
    public void guardarFotoPerfilConFormatoNoPermitidoLanzaExcepcionYConservaLaActual() throws IOException {
        // GIVEN
        // Un usuario con una foto JPG y varios archivos que no son JPG ni PNG
        Long usuarioId = addUsuarioBD();
        byte[] fotoActual = crearImagen("jpg", 1);
        fotoPerfilService.guardarFoto(usuarioId, fotoActual);
        byte[] gif = crearImagen("gif", 1);
        byte[] texto = "Esto no es una imagen".getBytes();
        byte[] vacio = new byte[0];

        // WHEN, THEN
        // Se rechaza cada archivo indicando el motivo
        for (byte[] archivo : new byte[][]{gif, texto, vacio}) {
            assertThatThrownBy(() -> fotoPerfilService.guardarFoto(usuarioId, archivo))
                    .isInstanceOf(FotoPerfilServiceException.class)
                    .hasMessage("La foto debe ser una imagen JPG o PNG");
        }

        // Y el usuario conserva su foto
        assertThat(fotoPerfilRepository.findById(usuarioId).get().getContenido()).isEqualTo(fotoActual);
    }

    @Test
    public void obtenerFotoPerfilDevuelveContenidoYTipo() throws IOException {
        // GIVEN
        // Un usuario y una imagen de cada formato permitido
        Long usuarioId = addUsuarioBD();
        byte[] png = crearImagen("png", 1);
        byte[] jpg = crearImagen("jpg", 1);

        // WHEN
        // Guarda la PNG y después la sustituye por la JPG
        fotoPerfilService.guardarFoto(usuarioId, png);
        FotoPerfilData fotoPng = fotoPerfilService.obtenerFoto(usuarioId);
        fotoPerfilService.guardarFoto(usuarioId, jpg);
        FotoPerfilData fotoJpg = fotoPerfilService.obtenerFoto(usuarioId);

        // THEN
        // Cada consulta devuelve el contenido y el tipo de la foto de ese momento
        assertThat(fotoPng.getContenido()).isEqualTo(png);
        assertThat(fotoPng.getTipo()).isEqualTo("image/png");
        assertThat(fotoJpg.getContenido()).isEqualTo(jpg);
        assertThat(fotoJpg.getTipo()).isEqualTo("image/jpeg");
    }

    @Test
    public void guardarFotoPerfilQueSuperaElTamañoMaximoLanzaExcepcion() throws IOException {
        // GIVEN
        // Un usuario y una imagen PNG que supera los 2 MB por un solo byte
        Long usuarioId = addUsuarioBD();
        byte[] imagen = Arrays.copyOf(crearImagen("png", 1), 2 * 1024 * 1024 + 1);

        // WHEN, THEN
        // Se rechaza la imagen indicando el motivo
        assertThatThrownBy(() -> fotoPerfilService.guardarFoto(usuarioId, imagen))
                .isInstanceOf(FotoPerfilServiceException.class)
                .hasMessage("La foto no puede superar los 2 MB");
    }

    @Test
    public void eliminarFotoPerfilDejaAlUsuarioSinFoto() throws IOException {
        // GIVEN
        // Un usuario con foto
        Long usuarioId = addUsuarioBD();
        fotoPerfilService.guardarFoto(usuarioId, crearImagen("png", 1));

        // WHEN
        fotoPerfilService.eliminarFoto(usuarioId);

        // THEN
        // El usuario ya no tiene foto personalizada
        assertThat(fotoPerfilService.obtenerFoto(usuarioId)).isNull();
    }

    @Test
    public void eliminarCuentaEliminaTambienSuFotoPerfil() throws IOException {
        // GIVEN
        // Un usuario con foto
        Long usuarioId = addUsuarioBD();
        fotoPerfilService.guardarFoto(usuarioId, crearImagen("png", 1));

        // WHEN
        usuarioService.eliminarCuenta(usuarioId);

        // THEN
        // No queda ni el usuario ni su foto en la base de datos
        assertThat(usuarioService.findById(usuarioId)).isNull();
        assertThat(fotoPerfilRepository.existsById(usuarioId)).isFalse();
    }
}
