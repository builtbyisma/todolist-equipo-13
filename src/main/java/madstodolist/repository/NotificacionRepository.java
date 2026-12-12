package madstodolist.repository;

import madstodolist.model.Notificacion;
import org.springframework.data.repository.CrudRepository;

public interface NotificacionRepository extends CrudRepository<Notificacion, Long> {
}