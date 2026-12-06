package madstodolist.service;

import madstodolist.dto.SubtareaData;
import madstodolist.model.Subtarea;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
import madstodolist.repository.SubtareaRepository;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import madstodolist.model.Equipo;
import madstodolist.model.RolEquipo;
import madstodolist.dto.ProgresoSubtareasData;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SubtareaService {

    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private SubtareaRepository subtareaRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private ModelMapper modelMapper;

    @Transactional
    public SubtareaData nuevaSubtarea(Long idUsuario, Long idTarea, String titulo, String descripcion) {
        comprobarTitulo(titulo);
        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new SubtareaServiceException("No existe tarea con id " + idTarea));
        comprobarPermisoModificar(idUsuario, tarea);
        Subtarea subtarea = new Subtarea(tarea, titulo, descripcion);
        subtarea = subtareaRepository.save(subtarea);
        return subtareaData(subtarea);
    }

    @Transactional
    public SubtareaData modificarSubtarea(Long idUsuario, Long idSubtarea, String nuevoTitulo, String nuevaDescripcion) {
        comprobarTitulo(nuevoTitulo);
        Subtarea subtarea = subtareaRepository.findById(idSubtarea)
                .orElseThrow(() -> new SubtareaServiceException("No existe subtarea con id " + idSubtarea));
        comprobarPermisoModificar(idUsuario, subtarea.getTarea());
        subtarea.setTitulo(nuevoTitulo);
        subtarea.setDescripcion(nuevaDescripcion);
        subtarea = subtareaRepository.save(subtarea);
        return subtareaData(subtarea);
    }

    @Transactional
    public SubtareaData cambiarEstadoSubtarea(Long idUsuario, Long idSubtarea, boolean completada) {
        Subtarea subtarea = subtareaRepository.findById(idSubtarea)
                .orElseThrow(() -> new SubtareaServiceException("No existe subtarea con id " + idSubtarea));
        comprobarPermisoModificar(idUsuario, subtarea.getTarea());
        subtarea.setCompletada(completada);
        subtarea = subtareaRepository.save(subtarea);
        return subtareaData(subtarea);
    }

    @Transactional
    public void eliminarSubtarea(Long idUsuario, Long idSubtarea) {
        Subtarea subtarea = subtareaRepository.findById(idSubtarea)
                .orElseThrow(() -> new SubtareaServiceException("No existe subtarea con id " + idSubtarea));
        comprobarPermisoModificar(idUsuario, subtarea.getTarea());
        subtareaRepository.delete(subtarea);
    }

    @Transactional(readOnly = true)
    public ProgresoSubtareasData progresoSubtareas(Long idTarea) {
        if (idTarea == null || !tareaRepository.existsById(idTarea)) {
            throw new SubtareaServiceException("No existe tarea con id " + idTarea);
        }
        int total = (int) subtareaRepository.countByTarea_Id(idTarea);
        int completadas = (int) subtareaRepository.countByTarea_IdAndCompletadaTrue(idTarea);
        return new ProgresoSubtareasData(total, completadas);
    }

    @Transactional(readOnly = true)
    public List<SubtareaData> subtareasTarea(Long idTarea) {
        if (idTarea == null || !tareaRepository.existsById(idTarea)) {
            throw new SubtareaServiceException("No existe tarea con id " + idTarea);
        }
        return subtareaRepository.findByTarea_IdOrderByIdAsc(idTarea).stream()
                .map(this::subtareaData)
                .collect(Collectors.toList());
    }

    // Lo usa la vista para decidir si muestra los botones de gestión de subtareas
    @Transactional(readOnly = true)
    public boolean puedeModificarSubtareas(Long idUsuario, Long idTarea) {
        if (idUsuario == null || idTarea == null) return false;
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        return usuario != null && tarea != null && tienePermisoModificar(usuario, tarea);
    }

    private void comprobarTitulo(String titulo) {
        if (titulo == null || titulo.trim().isEmpty()) {
            throw new SubtareaServiceException("El título de la subtarea es obligatorio");
        }
    }

    // Solo puede modificar subtareas quien puede modificar la tarea principal:
    // - tarea personal: su dueño
    // - tarea de equipo: propietario, coordinador, o el colaborador al que está asignada
    private void comprobarPermisoModificar(Long idUsuario, Tarea tarea) {
        if (idUsuario == null) {
            throw new SubtareaServiceException("El identificador del usuario es obligatorio");
        }
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new SubtareaServiceException("No existe usuario con id " + idUsuario));
        if (!tienePermisoModificar(usuario, tarea)) {
            throw new SubtareaServiceException("El usuario no tiene permisos para modificar las subtareas de esta tarea");
        }
    }

    private boolean tienePermisoModificar(Usuario usuario, Tarea tarea) {
        boolean esResponsable = tarea.getUsuario() != null && usuario.getId().equals(tarea.getUsuario().getId());
        Equipo equipo = tarea.getEquipo();
        if (equipo == null) {
            return esResponsable;
        }
        RolEquipo rol = equipo.getRolUsuario(usuario);
        boolean puedeGestionar = rol == RolEquipo.PROPIETARIO || rol == RolEquipo.COORDINADOR;
        return puedeGestionar || (rol == RolEquipo.COLABORADOR && esResponsable);
    }

    private SubtareaData subtareaData(Subtarea subtarea) {
        SubtareaData subtareaData = modelMapper.map(subtarea, SubtareaData.class);
        subtareaData.setTareaId(subtarea.getTarea().getId());
        return subtareaData;
    }
}