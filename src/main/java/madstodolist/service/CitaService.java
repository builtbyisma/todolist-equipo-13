package madstodolist.service;

import madstodolist.dto.CitaData;
import madstodolist.model.Cita;
import madstodolist.model.Notificacion;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
import madstodolist.repository.CitaRepository;
import madstodolist.repository.NotificacionRepository;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import madstodolist.dto.NotificacionData;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.stream.Collectors;
import java.util.List;
import java.time.format.DateTimeFormatter;

@Service
public class CitaService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CitaRepository citaRepository;

    @Autowired
    private ModelMapper modelMapper;

    @Autowired
    private NotificacionRepository notificacionRepository;

    @Autowired 
    private TareaRepository tareaRepository;

    private CitaData citaData(Cita cita) {
        return modelMapper.map(cita, CitaData.class);
    }

    private Cita citaParaResponder(Long idUsuario, Long idCita) {
        Cita cita = citaRepository.findById(idCita)
            .orElseThrow(() -> new CitaServiceException("No existe cita con id " + idCita));
        if (!cita.getDestinatario().getId().equals(idUsuario)) {
            throw new CitaServiceException("Solo el destinatario puede responder a la cita");
        }
        if (!Cita.ESTADO_PENDIENTE.equals(cita.getEstado())) {
            throw new CitaServiceException("Solo se puede responder a una cita pendiente");
        }
        return cita;
    }

    private Tarea crearTareaCita(Cita cita, Usuario usuario) {
        Tarea tarea = new Tarea(usuario, "Cita: " + cita.getMotivo(),
                Tarea.ESTADO_PENDIENTE, "Trivial", "Medium", 0);
        tarea.setFechaLimite(cita.getFechaHora().toLocalDate());
                Usuario otro = usuario.getId().equals(cita.getRemitente().getId())
                ? cita.getDestinatario() : cita.getRemitente();
        tarea.setDescripcion("Reunión con " + otro.getEmail() + " el "
                + cita.getFechaHora().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                + " a las " + cita.getFechaHora().format(DateTimeFormatter.ofPattern("HH:mm")));
        return tareaRepository.save(tarea);
    }

    private void cancelarTarea(Tarea tarea) {
        if (tarea != null) {
            tarea.setEstado(Tarea.ESTADO_CANCELADA);
            tareaRepository.save(tarea);
        }
    }

    @Transactional
    public CitaData enviarCita(Long idRemitente, String emailDestinatario, String motivo, LocalDateTime fechaHora) {
        Usuario remitente = usuarioRepository.findById(idRemitente)
                .orElseThrow(() -> new CitaServiceException("No existe usuario con id " + idRemitente));
        Usuario destinatario = usuarioRepository.findByEmail(emailDestinatario)
                .orElseThrow(() -> new CitaServiceException("No existe usuario con email " + emailDestinatario));
        if (remitente.getId().equals(destinatario.getId())) {
            throw new CitaServiceException("No se puede enviar una cita a uno mismo");
        }
        if (fechaHora == null || !fechaHora.isAfter(LocalDateTime.now())) {
            throw new CitaServiceException("La fecha de la cita debe ser futura");
        }
        if (motivo == null || motivo.trim().isEmpty()) {
            throw new CitaServiceException("El motivo de la cita es obligatorio");
        }
        Cita cita = citaRepository.save(new Cita(remitente, destinatario, motivo, fechaHora));
        notificacionRepository.save(new Notificacion(destinatario,
                remitente.getEmail() + " te ha enviado una cita: " + motivo));
        return citaData(cita);
    }

    @Transactional
    public CitaData aceptarCita(Long idUsuario, Long idCita) {
        Cita cita = citaParaResponder(idUsuario, idCita);
        cita.setEstado(Cita.ESTADO_ACEPTADA);
                cita.setTarea(crearTareaCita(cita, cita.getDestinatario()));
        cita.setTareaRemitente(crearTareaCita(cita, cita.getRemitente()));
        notificacionRepository.save(new Notificacion(cita.getRemitente(),cita.getDestinatario().getEmail() + " ha aceptado tu cita: " + cita.getMotivo()));
        return citaData(citaRepository.save(cita));
    }

    @Transactional
    public CitaData rechazarCita(Long idUsuario, Long idCita) {
        Cita cita = citaParaResponder(idUsuario, idCita);
        cita.setEstado(Cita.ESTADO_RECHAZADA);
        notificacionRepository.save(new Notificacion(cita.getRemitente(),
                cita.getDestinatario().getEmail() + " ha rechazado tu cita: " + cita.getMotivo()));
        return citaData(citaRepository.save(cita));
    }

    @Transactional
    public CitaData cancelarCita(Long idUsuario, Long idCita) {
        Cita cita = citaRepository.findById(idCita)
                .orElseThrow(() -> new CitaServiceException("No existe cita con id " + idCita));
        if (!cita.getRemitente().getId().equals(idUsuario) && !cita.getDestinatario().getId().equals(idUsuario)) {
            throw new CitaServiceException("Solo los implicados pueden cancelar la cita");
        }
        cita.setEstado(Cita.ESTADO_CANCELADA);
        cancelarTarea(cita.getTarea());
        cancelarTarea(cita.getTareaRemitente());
        boolean cancelaRemitente = cita.getRemitente().getId().equals(idUsuario);
        Usuario quienCancela = cancelaRemitente ? cita.getRemitente() : cita.getDestinatario();
        Usuario aviso = cancelaRemitente ? cita.getDestinatario() : cita.getRemitente();
        notificacionRepository.save(new Notificacion(aviso,
                quienCancela.getEmail() + " ha cancelado la cita: " + cita.getMotivo()));
        return citaData(citaRepository.save(cita));
    }

    @Transactional(readOnly = true)
    public List<CitaData> citasUsuario(Long idUsuario) {
        return citaRepository.findByRemitente_IdOrDestinatario_IdOrderByFechaHora(idUsuario, idUsuario).stream()
                .map(this::citaData)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<NotificacionData> notificacionesUsuario(Long idUsuario) {
        return notificacionRepository.findByDestinatario_IdOrderById(idUsuario).stream()
                .map(n -> modelMapper.map(n, NotificacionData.class))
                .collect(Collectors.toList());
    }

    @Transactional
    public NotificacionData marcarNotificacionLeida(Long idUsuario, Long idNotificacion) {
        Notificacion notificacion = notificacionRepository.findById(idNotificacion)
                .orElseThrow(() -> new CitaServiceException("No existe notificación con id " + idNotificacion));
        if (!notificacion.getDestinatario().getId().equals(idUsuario)) {
            throw new CitaServiceException("Solo el destinatario puede marcar la notificación como leída");
        }
        notificacion.setLeida(true);
        return modelMapper.map(notificacionRepository.save(notificacion), NotificacionData.class);
    }
}