package madstodolist.repository;

import madstodolist.model.Subtarea;
import org.springframework.data.repository.CrudRepository;

public interface SubtareaRepository extends CrudRepository<Subtarea, Long> {
    long countByTarea_Id(Long idTarea);

    long countByTarea_IdAndCompletadaTrue(Long idTarea);
}