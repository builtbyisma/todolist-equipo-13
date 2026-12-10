package madstodolist.repository;

import madstodolist.model.Subtarea;
import org.springframework.data.repository.CrudRepository;
import java.util.List;

public interface SubtareaRepository extends CrudRepository<Subtarea, Long> {
    long countByTarea_Id(Long idTarea);

    long countByTarea_IdAndCompletadaTrue(Long idTarea);
    
    List<Subtarea> findByTarea_IdOrderByIdAsc(Long idTarea);
}