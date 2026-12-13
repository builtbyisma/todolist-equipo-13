package madstodolist.repository;

import madstodolist.model.Cita;
import org.springframework.data.repository.CrudRepository;
import java.util.List;

public interface CitaRepository extends CrudRepository<Cita, Long> {
    List<Cita> findByRemitente_IdOrDestinatario_IdOrderByFechaHora(Long idRemitente, Long idDestinatario);
}