package madstodolist.repository;

import madstodolist.model.Cita;
import madstodolist.model.Usuario;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

public class CitaTest {

    //
    // Tests modelo Cita en memoria, sin la conexión con la BD
    //

    @Test
    public void crearCitaConDatosYEstadoPendiente() {
        Usuario remitente = new Usuario("user1@ua");
        Usuario destinatario = new Usuario("user2@ua");
        LocalDateTime fechaHora = LocalDateTime.of(2026, 12, 20, 10, 30);

        Cita cita = new Cita(remitente, destinatario, "Reunión de seguimiento", fechaHora);

        assertThat(cita.getRemitente()).isEqualTo(remitente);
        assertThat(cita.getDestinatario()).isEqualTo(destinatario);
        assertThat(cita.getMotivo()).isEqualTo("Reunión de seguimiento");
        assertThat(cita.getFechaHora()).isEqualTo(fechaHora);
        assertThat(cita.getEstado()).isEqualTo(Cita.ESTADO_PENDIENTE);
    }
}