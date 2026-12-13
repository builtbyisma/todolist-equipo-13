package madstodolist.repository;

import madstodolist.model.Notificacion;
import org.springframework.data.repository.CrudRepository;
import java.util.List;

public interface NotificacionRepository extends CrudRepository<Notificacion, Long> {
    List<Notificacion> findByDestinatario_IdOrderById(Long idDestinatario);
}