package madstodolist.repository;

import madstodolist.model.Cita;
import madstodolist.model.Usuario;
import madstodolist.model.Tarea;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class CitaTest {

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    CitaRepository citaRepository;

    @Autowired 
    TareaRepository tareaRepository;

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

    @Test
    @Transactional
    public void guardarCitaEnBDYRecuperarlaConSusDatos() {
        Usuario remitente = new Usuario("user1@ua");
        usuarioRepository.save(remitente);
        Usuario destinatario = new Usuario("user2@ua");
        usuarioRepository.save(destinatario);
        LocalDateTime fechaHora = LocalDateTime.of(2026, 12, 20, 10, 30);

        Cita cita = new Cita(remitente, destinatario, "Reunión de seguimiento", fechaHora);
        citaRepository.save(cita);

        Cita recuperada = citaRepository.findById(cita.getId()).orElse(null);
        assertThat(recuperada).isNotNull();
        assertThat(recuperada.getRemitente()).isEqualTo(remitente);
        assertThat(recuperada.getDestinatario()).isEqualTo(destinatario);
        assertThat(recuperada.getMotivo()).isEqualTo("Reunión de seguimiento");
        assertThat(recuperada.getFechaHora()).isEqualTo(fechaHora);
        assertThat(recuperada.getEstado()).isEqualTo(Cita.ESTADO_PENDIENTE);
    }

    @Test
    @Transactional
    public void citaGuardaLaTareaVinculada() {
        Usuario remitente = new Usuario("user1@ua");
        usuarioRepository.save(remitente);
        Usuario destinatario = new Usuario("user2@ua");
        usuarioRepository.save(destinatario);
        Cita cita = new Cita(remitente, destinatario, "Reunión de seguimiento",
                LocalDateTime.of(2026, 12, 20, 10, 30));
        Tarea tarea = new Tarea(remitente, "Cita: Reunión de seguimiento", Tarea.ESTADO_PENDIENTE, "Trivial", "Medium", 0);
        tareaRepository.save(tarea);

        cita.setTarea(tarea);
        citaRepository.save(cita);

        Cita recuperada = citaRepository.findById(cita.getId()).orElse(null);
        assertThat(recuperada).isNotNull();
        assertThat(recuperada.getTarea()).isEqualTo(tarea);
    }
}