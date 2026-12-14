package madstodolist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import madstodolist.dto.CitaData;
import madstodolist.dto.NotificacionData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Cita;
import madstodolist.model.Notificacion;
import madstodolist.repository.NotificacionRepository;
import madstodolist.dto.TareaData;

// Sin @Transactional en los tests: usamos clean-db.sql para limpiar la BD
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class CitaServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    CitaService citaService;

    @Autowired 
    NotificacionRepository notificacionRepository;

    @Autowired
    TareaService tareaService;

    UsuarioData registrar(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario);
    }

    List<Notificacion> notificacionesDe(Long idUsuario) {
        return ((List<Notificacion>) notificacionRepository.findAll()).stream()
                .filter(n -> n.getDestinatario().getId().equals(idUsuario))
                .collect(Collectors.toList());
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

    @Test
    public void enviarCitaCreaNotificacionParaElDestinatario() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");

        citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión", LocalDateTime.now().plusDays(3));

        List<Notificacion> notificaciones = (List<Notificacion>) notificacionRepository.findAll();
        assertThat(notificaciones).hasSize(1);
        assertThat(notificaciones.get(0).getDestinatario().getId()).isEqualTo(destinatario.getId());
        assertThat(notificaciones.get(0).getMensaje()).contains("user1@ua").contains("Reunión");
        assertThat(notificaciones.get(0).isLeida()).isFalse();
    }

    @Test
    public void aceptarCitaLaMarcaComoAceptada() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión",
                LocalDateTime.now().plusDays(3));

        CitaData aceptada = citaService.aceptarCita(destinatario.getId(), cita.getId());

        assertThat(aceptada.getEstado()).isEqualTo(Cita.ESTADO_ACEPTADA);
    }

    @Test
    public void aceptarCitaCreaTareaVinculada() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        LocalDateTime fechaHora = LocalDateTime.now().plusDays(3);
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión", fechaHora);

        CitaData aceptada = citaService.aceptarCita(destinatario.getId(), cita.getId());

        assertThat(aceptada.getTareaId()).isNotNull();
        TareaData tarea = tareaService.findById(aceptada.getTareaId());
        assertThat(tarea.getTitulo()).isEqualTo("Cita: Reunión");
        assertThat(tarea.getFechaLimite()).isEqualTo(fechaHora.toLocalDate());
    }

    @Test
    public void aceptarCitaNotificaAlRemitente() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión",
                LocalDateTime.now().plusDays(3));

        citaService.aceptarCita(destinatario.getId(), cita.getId());

        List<Notificacion> paraRemitente = ((List<Notificacion>) notificacionRepository.findAll()).stream()
                .filter(n -> n.getDestinatario().getId().equals(remitente.getId()))
                .collect(Collectors.toList());
        assertThat(paraRemitente).hasSize(1);
        assertThat(paraRemitente.get(0).getMensaje()).contains("user2@ua").contains("aceptado");
        assertThat(paraRemitente.get(0).isLeida()).isFalse();
    }

    @Test
    public void rechazarCitaLaMarcaComoRechazadaYNotificaAlRemitente() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión",
                LocalDateTime.now().plusDays(3));

        CitaData rechazada = citaService.rechazarCita(destinatario.getId(), cita.getId());

        assertThat(rechazada.getEstado()).isEqualTo(Cita.ESTADO_RECHAZADA);
        assertThat(rechazada.getTareaId()).isNull();
        List<Notificacion> avisos = notificacionesDe(remitente.getId());
        assertThat(avisos).hasSize(1);
        assertThat(avisos.get(0).getMensaje()).contains("user2@ua").contains("rechazado");
    }

    @Test
    public void remitenteCancelaCitaYNotificaAlDestinatario() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión",
                LocalDateTime.now().plusDays(3));

        CitaData cancelada = citaService.cancelarCita(remitente.getId(), cita.getId());

        assertThat(cancelada.getEstado()).isEqualTo(Cita.ESTADO_CANCELADA);
        // la del envío y la de la cancelación
        List<Notificacion> avisos = notificacionesDe(destinatario.getId());
        assertThat(avisos).hasSize(2);
        assertThat(avisos.get(1).getMensaje()).contains("user1@ua").contains("cancelado");
    }

    @Test
    public void destinatarioCancelaCitaYNotificaAlRemitente() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión",
                LocalDateTime.now().plusDays(3));

        CitaData cancelada = citaService.cancelarCita(destinatario.getId(), cita.getId());

        assertThat(cancelada.getEstado()).isEqualTo(Cita.ESTADO_CANCELADA);
        List<Notificacion> avisos = notificacionesDe(remitente.getId());
        assertThat(avisos).hasSize(1);
        assertThat(avisos.get(0).getMensaje()).contains("user2@ua").contains("cancelado");
    }

    @Test
    public void soloElDestinatarioPuedeAceptarORechazar() {
        UsuarioData remitente = registrar("user1@ua");
        registrar("user2@ua");
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión",
                LocalDateTime.now().plusDays(3));
        Long idRemitente = remitente.getId();
        Long idCita = cita.getId();

        assertThatThrownBy(() -> citaService.aceptarCita(idRemitente, idCita))
                .isInstanceOf(CitaServiceException.class)
                .hasMessageContaining("destinatario");
        assertThatThrownBy(() -> citaService.rechazarCita(idRemitente, idCita))
                .isInstanceOf(CitaServiceException.class)
                .hasMessageContaining("destinatario");
    }

    @Test
    public void soloLosImplicadosPuedenCancelar() {
        UsuarioData remitente = registrar("user1@ua");
        registrar("user2@ua");
        UsuarioData ajeno = registrar("user3@ua");
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión",
                LocalDateTime.now().plusDays(3));
        Long idAjeno = ajeno.getId();
        Long idCita = cita.getId();

        assertThatThrownBy(() -> citaService.cancelarCita(idAjeno, idCita))
                .isInstanceOf(CitaServiceException.class)
                .hasMessageContaining("implicados");
    }

    @Test
    public void soloSePuedeResponderACitaPendiente() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión",
                LocalDateTime.now().plusDays(3));
        Long idDestinatario = destinatario.getId();
        Long idCita = cita.getId();
        citaService.aceptarCita(idDestinatario, idCita);

        assertThatThrownBy(() -> citaService.aceptarCita(idDestinatario, idCita))
                .isInstanceOf(CitaServiceException.class)
                .hasMessageContaining("pendiente");
        assertThatThrownBy(() -> citaService.rechazarCita(idDestinatario, idCita))
                .isInstanceOf(CitaServiceException.class)
                .hasMessageContaining("pendiente");
    }

    @Test
    public void listarCitasDelUsuarioIncluyeEnviadasYRecibidas() {
        UsuarioData user1 = registrar("user1@ua");
        UsuarioData user2 = registrar("user2@ua");
        UsuarioData user3 = registrar("user3@ua");
        citaService.enviarCita(user1.getId(), "user2@ua", "Reunión", LocalDateTime.now().plusDays(3));

        assertThat(citaService.citasUsuario(user1.getId())).hasSize(1);
        assertThat(citaService.citasUsuario(user2.getId())).hasSize(1);
        assertThat(citaService.citasUsuario(user3.getId())).isEmpty();
    }

    @Test
    public void listarNotificacionesDelUsuario() {
        UsuarioData user1 = registrar("user1@ua");
        UsuarioData user2 = registrar("user2@ua");
        citaService.enviarCita(user1.getId(), "user2@ua", "Reunión", LocalDateTime.now().plusDays(3));

        List<NotificacionData> notificaciones = citaService.notificacionesUsuario(user2.getId());

        assertThat(notificaciones).hasSize(1);
        assertThat(notificaciones.get(0).getMensaje()).contains("user1@ua");
        assertThat(notificaciones.get(0).isLeida()).isFalse();
        assertThat(citaService.notificacionesUsuario(user1.getId())).isEmpty();
    }

    @Test
    public void marcarNotificacionLeidaSoloLaPuedeHacerSuDestinatario() {
        UsuarioData user1 = registrar("user1@ua");
        UsuarioData user2 = registrar("user2@ua");
        citaService.enviarCita(user1.getId(), "user2@ua", "Reunión", LocalDateTime.now().plusDays(3));
        Long idNotificacion = citaService.notificacionesUsuario(user2.getId()).get(0).getId();
        Long idUser1 = user1.getId();

        assertThatThrownBy(() -> citaService.marcarNotificacionLeida(idUser1, idNotificacion))
                .isInstanceOf(CitaServiceException.class)
                .hasMessageContaining("destinatario");

        NotificacionData leida = citaService.marcarNotificacionLeida(user2.getId(), idNotificacion);
        assertThat(leida.isLeida()).isTrue();
        assertThat(citaService.notificacionesUsuario(user2.getId()).get(0).isLeida()).isTrue();
    }

    @Test
    public void aceptarCitaCreaTareaVinculadaTambienParaElRemitente() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        LocalDateTime fechaHora = LocalDateTime.now().plusDays(3);
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión", fechaHora);

        CitaData aceptada = citaService.aceptarCita(destinatario.getId(), cita.getId());

        assertThat(aceptada.getTareaId()).isNotNull();
        assertThat(aceptada.getTareaRemitenteId()).isNotNull().isNotEqualTo(aceptada.getTareaId());
        TareaData tareaRemitente = tareaService.findById(aceptada.getTareaRemitenteId());
        assertThat(tareaRemitente.getUsuarioId()).isEqualTo(remitente.getId());
        assertThat(tareaRemitente.getTitulo()).isEqualTo("Cita: Reunión");
        assertThat(tareaRemitente.getFechaLimite()).isEqualTo(fechaHora.toLocalDate());
        assertThat(tareaService.allTareasUsuario(remitente.getId())).extracting(TareaData::getId)
                .contains(aceptada.getTareaRemitenteId());
    }

    @Test
    public void cancelarCitaAceptadaCancelaLasDosTareas() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión",
                LocalDateTime.now().plusDays(3));
        CitaData aceptada = citaService.aceptarCita(destinatario.getId(), cita.getId());

        citaService.cancelarCita(remitente.getId(), cita.getId());

        assertThat(tareaService.findById(aceptada.getTareaId()).getEstado()).isEqualTo("Cancelada");
        assertThat(tareaService.findById(aceptada.getTareaRemitenteId()).getEstado()).isEqualTo("Cancelada");
    }

    @Test
    public void citaAceptadaApareceEnElCalendarioDelRemitente() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        LocalDateTime fechaHora = LocalDateTime.now().plusDays(3);
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión", fechaHora);
        citaService.aceptarCita(destinatario.getId(), cita.getId());

        java.util.Map<java.time.LocalDate, List<TareaData>> calendario = tareaService
                .tareasCalendarioUsuario(remitente.getId(), java.time.YearMonth.from(fechaHora));

        assertThat(calendario.get(fechaHora.toLocalDate())).extracting(TareaData::getTitulo)
                .contains("Cita: Reunión");
    }

    @Test
    public void borrarTareaVinculadaCancelaLaCitaYLaOtraTarea() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión",
                LocalDateTime.now().plusDays(3));
        CitaData aceptada = citaService.aceptarCita(destinatario.getId(), cita.getId());

        tareaService.borraTarea(aceptada.getTareaId());

        CitaData resultado = citaService.citasUsuario(remitente.getId()).get(0);
        assertThat(resultado.getEstado()).isEqualTo(Cita.ESTADO_CANCELADA);
        assertThat(resultado.getTareaId()).isNull();
        assertThat(tareaService.findById(aceptada.getTareaRemitenteId()).getEstado()).isEqualTo("Cancelada");
        assertThat(citaService.notificacionesUsuario(remitente.getId())).extracting(NotificacionData::getMensaje)
                .contains("user2@ua ha cancelado la cita: Reunión");
    }

    @Test
    public void tareaDeLaCitaIndicaFechaHoraYParticipante() {
        UsuarioData remitente = registrar("user1@ua");
        UsuarioData destinatario = registrar("user2@ua");
        LocalDateTime fechaHora = LocalDateTime.of(2030, 5, 17, 10, 30);
        CitaData cita = citaService.enviarCita(remitente.getId(), "user2@ua", "Reunión", fechaHora);

        CitaData aceptada = citaService.aceptarCita(destinatario.getId(), cita.getId());

        assertThat(tareaService.findById(aceptada.getTareaId()).getDescripcion())
                .isEqualTo("Reunión con user1@ua el 17/05/2030 a las 10:30");
        assertThat(tareaService.findById(aceptada.getTareaRemitenteId()).getDescripcion())
                .isEqualTo("Reunión con user2@ua el 17/05/2030 a las 10:30");
    }
}