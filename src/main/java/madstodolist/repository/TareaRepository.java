package madstodolist.repository;

import madstodolist.model.Tarea;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface TareaRepository extends CrudRepository<Tarea, Long> {
    List<Tarea> findByEquipo_Id(Long idEquipo);
    List<Tarea> findByUsuario_IdAndEquipoIsNotNull(Long idUsuario);
}
