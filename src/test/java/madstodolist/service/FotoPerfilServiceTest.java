package madstodolist.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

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

    // Genera una imagen real en el formato indicado ("png", "jpg"...)
    byte[] crearImagen(String formato) throws IOException {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), formato, salida);
        return salida.toByteArray();
    }

    @Test
    public void guardarFotoPerfilSeGuardaEnBD() throws IOException {
        // GIVEN
        // Un usuario sin foto y una imagen PNG
        Long usuarioId = addUsuarioBD();
        byte[] imagen = crearImagen("png");

        // WHEN
        fotoPerfilService.guardarFoto(usuarioId, imagen);

        // THEN
        // La foto queda asociada al usuario en la base de datos
        FotoPerfil foto = fotoPerfilRepository.findById(usuarioId).orElse(null);
        assertThat(foto).isNotNull();
        assertThat(foto.getContenido()).isEqualTo(imagen);
    }
}
