package madstodolist.service;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import madstodolist.dto.CitaData;
import madstodolist.model.Cita;
import madstodolist.model.Usuario;
import madstodolist.repository.CitaRepository;
import madstodolist.repository.UsuarioRepository;

@Service
public class CitaService {

    @Autowired
    private CitaRepository citaRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;

    @Transactional
    public CitaData enviarCita(Long idRemitente, String emailDestinatario, String motivo, LocalDateTime fechaHora) {
        Usuario remitente = usuarioRepository.findById(idRemitente)
                .orElseThrow(() -> new CitaServiceException("No existe usuario con id " + idRemitente));
        Usuario destinatario = usuarioRepository.findByEmail(emailDestinatario)
                .orElseThrow(() -> new CitaServiceException("No existe usuario con email " + emailDestinatario));
        Cita cita = citaRepository.save(new Cita(remitente, destinatario, motivo, fechaHora));
        return citaData(cita);
    }

    private CitaData citaData(Cita cita) {
        CitaData data = new CitaData();
        data.setId(cita.getId());
        data.setRemitenteId(cita.getRemitente().getId());
        data.setDestinatarioId(cita.getDestinatario().getId());
        data.setMotivo(cita.getMotivo());
        data.setFechaHora(cita.getFechaHora());
        data.setEstado(cita.getEstado());
        return data;
    }
}