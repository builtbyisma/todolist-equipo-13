package madstodolist.repository;

import madstodolist.model.Notificacion;
import madstodolist.model.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class NotificacionTest {

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    NotificacionRepository notificacionRepository;

    //
    // Tests modelo Notificacion en memoria, sin la conexión con la BD
    //

    @Test
    public void crearNotificacionConDestinatarioYMensajeSinLeer() {
        Usuario destinatario = new Usuario("user2@ua");

        Notificacion notificacion = new Notificacion(destinatario, "Tienes una nueva cita");

        assertThat(notificacion.getDestinatario()).isEqualTo(destinatario);
        assertThat(notificacion.getMensaje()).isEqualTo("Tienes una nueva cita");
        assertThat(notificacion.isLeida()).isFalse();
    }

    @Test
    @Transactional
    public void guardarNotificacionEnBDYRecuperarla() {
        Usuario destinatario = new Usuario("user2@ua");
        usuarioRepository.save(destinatario);

        Notificacion notificacion = new Notificacion(destinatario, "Tienes una nueva cita");
        notificacionRepository.save(notificacion);

        Notificacion recuperada = notificacionRepository.findById(notificacion.getId()).orElse(null);
        assertThat(recuperada).isNotNull();
        assertThat(recuperada.getDestinatario()).isEqualTo(destinatario);
        assertThat(recuperada.getMensaje()).isEqualTo("Tienes una nueva cita");
        assertThat(recuperada.isLeida()).isFalse();
    }
}