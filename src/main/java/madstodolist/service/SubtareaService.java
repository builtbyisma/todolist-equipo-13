package madstodolist.service;

import madstodolist.dto.SubtareaData;
import madstodolist.model.Subtarea;
import madstodolist.model.Tarea;
import madstodolist.repository.SubtareaRepository;
import madstodolist.repository.TareaRepository;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubtareaService {

    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private SubtareaRepository subtareaRepository;
    @Autowired
    private ModelMapper modelMapper;

   @Transactional
    public SubtareaData nuevaSubtarea(Long idUsuario, Long idTarea, String titulo, String descripcion) {
        comprobarTitulo(titulo);   // <- sustituye al if que añadimos antes
        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new SubtareaServiceException("No existe tarea con id " + idTarea));
        Subtarea subtarea = new Subtarea(tarea, titulo, descripcion);
        subtarea = subtareaRepository.save(subtarea);
        return subtareaData(subtarea);
    }

    @Transactional
    public SubtareaData modificarSubtarea(Long idUsuario, Long idSubtarea, String nuevoTitulo, String nuevaDescripcion) {
        comprobarTitulo(nuevoTitulo);   // <- línea nueva
        Subtarea subtarea = subtareaRepository.findById(idSubtarea)
                .orElseThrow(() -> new SubtareaServiceException("No existe subtarea con id " + idSubtarea));
        subtarea.setTitulo(nuevoTitulo);
        subtarea.setDescripcion(nuevaDescripcion);
        subtarea = subtareaRepository.save(subtarea);
        return subtareaData(subtarea);
    }

    private SubtareaData subtareaData(Subtarea subtarea) {
        SubtareaData subtareaData = modelMapper.map(subtarea, SubtareaData.class);
        subtareaData.setTareaId(subtarea.getTarea().getId());
        return subtareaData;
    }

    @Transactional
    public SubtareaData cambiarEstadoSubtarea(Long idUsuario, Long idSubtarea, boolean completada) {
        Subtarea subtarea = subtareaRepository.findById(idSubtarea)
                .orElseThrow(() -> new SubtareaServiceException("No existe subtarea con id " + idSubtarea));
        subtarea.setCompletada(completada);
        subtarea = subtareaRepository.save(subtarea);
        return subtareaData(subtarea);
    }

    @Transactional
    public void eliminarSubtarea(Long idUsuario, Long idSubtarea) {
        Subtarea subtarea = subtareaRepository.findById(idSubtarea)
                .orElseThrow(() -> new SubtareaServiceException("No existe subtarea con id " + idSubtarea));
        subtareaRepository.delete(subtarea);
    }

    private void comprobarTitulo(String titulo) {
        if (titulo == null || titulo.trim().isEmpty()) {
            throw new SubtareaServiceException("El título de la subtarea es obligatorio");
        }
    }
}