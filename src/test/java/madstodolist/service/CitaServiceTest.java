package madstodolist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import madstodolist.dto.CitaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Cita;

// Sin @Transactional en los tests: usamos clean-db.sql para limpiar la BD
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class CitaServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    CitaService citaService;

    UsuarioData registrar(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario);
    }

    @Test
    public void enviarCitaValidaLaCreaPendiente() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        LocalDateTime fechaHora = LocalDateTime.now().plusDays(3);

        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión de seguimiento", fechaHora);

        assertThat(cita.getId()).isNotNull();
        assertThat(cita.getRemitenteId()).isEqualTo(remitente.getId());
        assertThat(cita.getDestinatarioId()).isEqualTo(destinatario.getId());
        assertThat(cita.getMotivo()).isEqualTo("Reunión de seguimiento");
        assertThat(cita.getFechaHora()).isEqualTo(fechaHora);
        assertThat(cita.getEstado()).isEqualTo(Cita.ESTADO_PENDIENTE);
    }

    @Test
    public void enviarCitaADestinatarioInexistenteLanzaExcepcion() {
        UsuarioData remitente = registrar("user1@ua");
        Long idRemitente = remitente.getId();
        LocalDateTime fechaHora = LocalDateTime.now().plusDays(3);

        assertThatThrownBy(() -> citaService.enviarCita(idRemitente, "noexiste@ua", "Reunión", fechaHora))
                .isInstanceOf(CitaServiceException.class)
                .hasMessageContaining("No existe usuario con email");
    }

    @Test
    public void enviarCitaAUnoMismoLanzaExcepcion() {
        UsuarioData usuario = registrar("user1@ua");
        Long idUsuario = usuario.getId();
        LocalDateTime fechaHora = LocalDateTime.now().plusDays(3);

        assertThatThrownBy(() -> citaService.enviarCita(idUsuario, "user1@ua", "Reunión", fechaHora))
                .isInstanceOf(CitaServiceException.class)
                .hasMessageContaining("a uno mismo");
    }

    @Test
    public void enviarCitaConFechaPasadaLanzaExcepcion() {
        UsuarioData remitente = registrar("user1@ua");
        registrar("user2@ua");
        Long idRemitente = remitente.getId();
        LocalDateTime fechaPasada = LocalDateTime.now().minusDays(1);

        assertThatThrownBy(() -> citaService.enviarCita(idRemitente, "user2@ua", "Reunión", fechaPasada))
                .isInstanceOf(CitaServiceException.class)
                .hasMessageContaining("fecha");
    }

    @Test
    public void enviarCitaConMotivoVacioLanzaExcepcion() {
        UsuarioData remitente = registrar("user1@ua");
        registrar("user2@ua");
        Long idRemitente = remitente.getId();
        LocalDateTime fechaHora = LocalDateTime.now().plusDays(3);

        assertThatThrownBy(() -> citaService.enviarCita(idRemitente, "user2@ua", "   ", fechaHora))
                .isInstanceOf(CitaServiceException.class)
                .hasMessageContaining("motivo");
    }
}