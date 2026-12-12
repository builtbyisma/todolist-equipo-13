package madstodolist.repository;

import madstodolist.model.Notificacion;
import madstodolist.model.Usuario;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class NotificacionTest {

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
}