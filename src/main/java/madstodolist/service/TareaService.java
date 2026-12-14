package madstodolist.service;

import madstodolist.model.Tarea;
import madstodolist.model.Equipo;
import madstodolist.model.Notificacion;
import madstodolist.model.RolEquipo;
import madstodolist.repository.TareaRepository;
import madstodolist.model.Usuario;
import madstodolist.repository.EquipoRepository;
import madstodolist.repository.UsuarioRepository;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.model.Cita;
import madstodolist.repository.CitaRepository;
import madstodolist.repository.NotificacionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.modelmapper.ModelMapper;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.Arrays;

import java.util.stream.Collectors;


@Service
public class TareaService {

    Logger logger = LoggerFactory.getLogger(TareaService.class);

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private EquipoRepository equipoRepository;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private ModelMapper modelMapper;
    @Autowired
    private CitaRepository citaRepository;
    @Autowired
    private NotificacionRepository notificacionRepository;

    @Transactional
    public TareaData nuevaTareaUsuario(Long idUsuario, String tituloTarea, String estado, String dificultad, String prioridad, Integer duracion) {
        return nuevaTareaUsuario(idUsuario, tituloTarea, estado, dificultad, prioridad, duracion, null);
    }

    @Transactional
    public TareaData nuevaTareaUsuario(Long idUsuario, String tituloTarea, String estado, String dificultad,
                                       String prioridad, Integer duracion, LocalDate fechaLimite) {
        return nuevaTareaUsuario(idUsuario, tituloTarea, estado, dificultad, prioridad, duracion, fechaLimite, null);
    }

    @Transactional
    public TareaData nuevaTareaUsuario(Long idUsuario, String tituloTarea, String estado, String dificultad,
                                       String prioridad, Integer duracion, LocalDate fechaLimite, String descripcion) {
        logger.debug("Añadiendo tarea " + tituloTarea + " al usuario " + idUsuario);
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new TareaServiceException("Usuario " + idUsuario + " no existe al crear tarea " + tituloTarea);
        }
        String estadoTarea = (estado == null || estado.trim().isEmpty()) ? "Pendiente" : estado;
        String dificultadTarea = (dificultad == null || dificultad.trim().isEmpty()) ? "Trivial" : dificultad;
        String prioridadTarea = (prioridad == null || prioridad.trim().isEmpty()) ? "Low" : prioridad;
        Integer duracionTarea = (duracion == null || duracion < 0) ? 0 : duracion;
        Tarea tarea = new Tarea(usuario, tituloTarea, estadoTarea, dificultadTarea, prioridadTarea, duracionTarea);
        tarea.setFechaLimite(fechaLimite);
        tarea.setDescripcion(normalizarDescripcion(descripcion));
        tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    private String normalizarDescripcion(String descripcion) {
        if (descripcion == null) {
            return null;
        }
        String limpia = descripcion.trim();
        return limpia.isEmpty() ? null : limpia;
    }

    @Transactional
    public TareaData nuevaTareaEquipo(Long idEquipo, Long idUsuarioCreador, String tituloTarea, String estado, String dificultad, String prioridad, Integer duracion) {
        return nuevaTareaEquipo(idEquipo, idUsuarioCreador, tituloTarea, estado, dificultad, prioridad,
                duracion, idUsuarioCreador);
    }

    @Transactional
    public TareaData nuevaTareaEquipo(Long idEquipo, Long idUsuarioCreador, String tituloTarea, String estado,
                                      String dificultad, String prioridad, Integer duracion,
                                      Long idUsuarioAsignado) {
        return nuevaTareaEquipo(idEquipo, idUsuarioCreador, tituloTarea, estado, dificultad, prioridad,
                duracion, idUsuarioAsignado, null);
    }

    @Transactional
    public TareaData nuevaTareaEquipo(Long idEquipo, Long idUsuarioCreador, String tituloTarea, String estado,
                                      String dificultad, String prioridad, Integer duracion,
                                      Long idUsuarioAsignado, LocalDate fechaLimite) {
        return nuevaTareaEquipo(idEquipo, idUsuarioCreador, tituloTarea, estado, dificultad, prioridad,
                duracion, idUsuarioAsignado, fechaLimite, null);
    }

    @Transactional
    public TareaData nuevaTareaEquipo(Long idEquipo, Long idUsuarioCreador, String tituloTarea, String estado,
                                      String dificultad, String prioridad, Integer duracion,
                                      Long idUsuarioAsignado, LocalDate fechaLimite, String descripcion) {
        if (idEquipo == null || idUsuarioCreador == null) {
            throw new TareaServiceException("Los identificadores del equipo y del creador son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new TareaServiceException("Equipo " + idEquipo + " no existe al crear tarea de equipo"));
        Usuario creador = usuarioRepository.findById(idUsuarioCreador)
                .orElseThrow(() -> new TareaServiceException("Usuario " + idUsuarioCreador + " no existe al crear tarea de equipo"));
        comprobarPermisoGestionarTareasEquipo(equipo, creador, "crear");

        Usuario responsable = null;
        if (idUsuarioAsignado != null) {
            responsable = usuarioRepository.findById(idUsuarioAsignado)
                    .orElseThrow(() -> new TareaServiceException(
                            "Usuario " + idUsuarioAsignado + " no existe al asignar tarea de equipo"));
            if (equipo.getUsuarios().stream().noneMatch(miembro -> idUsuarioAsignado.equals(miembro.getId()))) {
                throw new TareaServiceException("El usuario asignado no pertenece al equipo");
            }
        }

        String estadoTarea = (estado == null || estado.trim().isEmpty()) ? "Pendiente" : estado;
        String dificultadTarea = (dificultad == null || dificultad.trim().isEmpty()) ? "Trivial" : dificultad;
        String prioridadTarea = (prioridad == null || prioridad.trim().isEmpty()) ? "Low" : prioridad;
        Integer duracionTarea = (duracion == null || duracion < 0) ? 0 : duracion;
        if (idUsuarioAsignado != null) {
            responsable = usuarioRepository.findById(idUsuarioAsignado)
                    .orElseThrow(() -> new TareaServiceException(
                            "No existe usuario con id " + idUsuarioAsignado));
            boolean esMiembro = equipo.getUsuarios().stream()
                    .anyMatch(miembro -> idUsuarioAsignado.equals(miembro.getId()));
            if (!esMiembro) {
                throw new TareaServiceException("El usuario asignado no pertenece al equipo");
            }
        }
        Tarea tarea = new Tarea(responsable, equipo, tituloTarea, estadoTarea, dificultadTarea, prioridadTarea, duracionTarea);
        tarea.setFechaLimite(fechaLimite);
        tarea.setDescripcion(normalizarDescripcion(descripcion));
        tareaRepository.save(tarea);
        return tareaData(tarea);
    }

    @Transactional
    public TareaData asignarTareaEquipo(Long idEquipo, Long idUsuarioSolicitante,
                                        Long idTarea, Long idUsuarioAsignado) {
        if (idEquipo == null || idUsuarioSolicitante == null || idTarea == null) {
            throw new TareaServiceException("Los identificadores del equipo, usuario y tarea son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new TareaServiceException("No existe equipo con id " + idEquipo));
        Usuario solicitante = usuarioRepository.findById(idUsuarioSolicitante)
                .orElseThrow(() -> new TareaServiceException("No existe usuario con id " + idUsuarioSolicitante));
        RolEquipo rolSolicitante = equipo.getRolUsuario(solicitante);
        if (rolSolicitante == null) {
            throw new TareaServiceException("El usuario no pertenece al equipo");
        }

        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new TareaServiceException("No existe tarea con id " + idTarea));
        if (tarea.getEquipo() == null || !idEquipo.equals(tarea.getEquipo().getId())) {
            throw new TareaServiceException("La tarea no pertenece al equipo");
        }

        boolean puedeGestionar = rolSolicitante == RolEquipo.PROPIETARIO
                || rolSolicitante == RolEquipo.COORDINADOR;
        boolean puedeAsignarse = rolSolicitante == RolEquipo.COLABORADOR
                && idUsuarioSolicitante.equals(idUsuarioAsignado)
                && (tarea.getUsuario() == null
                || idUsuarioSolicitante.equals(tarea.getUsuario().getId()));
        boolean puedeDesasignarse = rolSolicitante == RolEquipo.COLABORADOR
                && idUsuarioAsignado == null
                && tarea.getUsuario() != null
                && idUsuarioSolicitante.equals(tarea.getUsuario().getId());
        if (!puedeGestionar && !puedeAsignarse && !puedeDesasignarse) {
            throw new TareaServiceException("Solo puedes asignarte o desasignar tus propias tareas de equipo");
        }

        Usuario usuarioAsignado = null;
        if (idUsuarioAsignado != null) {
            usuarioAsignado = usuarioRepository.findById(idUsuarioAsignado)
                    .orElseThrow(() -> new TareaServiceException(
                            "No existe usuario con id " + idUsuarioAsignado));
            boolean esMiembro = equipo.getUsuarios().stream()
                    .anyMatch(miembro -> idUsuarioAsignado.equals(miembro.getId()));
            if (!esMiembro) {
                throw new TareaServiceException("El usuario asignado no pertenece al equipo");
            }
        }

        tarea.setUsuario(usuarioAsignado);
        tareaRepository.save(tarea);
        return tareaData(tarea);
    }

    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario) {
        logger.debug("Devolviendo todas las tareas del usuario " + idUsuario);
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new TareaServiceException("Usuario " + idUsuario + " no existe al listar tareas ");
        }
        // Hacemos uso de Java Stream API para mapear la lista de entidades a DTOs.
        List<TareaData> tareas = usuario.getTareas().stream()
                .filter(tarea -> tarea.getEquipo() == null)
                .map(tarea -> modelMapper.map(tarea, TareaData.class))
                .collect(Collectors.toList());
        // Ordenamos la lista por id de tarea
        Collections.sort(tareas, (a, b) -> a.getId() < b.getId() ? -1 : a.getId() == b.getId() ? 0 : 1);
        return tareas;
    }

    @Transactional(readOnly = true)
    public Map<String, List<TareaData>> tareasUsuarioPorEstado(Long idUsuario) {
        if (idUsuario == null) {
            throw new TareaServiceException("El identificador del usuario es obligatorio");
        }
        return agruparTareasPorEstado(allTareasUsuario(idUsuario));
    }

    private Map<String, List<TareaData>> agruparTareasPorEstado(List<TareaData> tareas) {
        Map<String, List<TareaData>> tablero = new LinkedHashMap<>();
        for (String estado : Tarea.ESTADOS_TABLERO) {
            tablero.put(estado, new ArrayList<>());
        }
        for (TareaData tarea : tareas) {
            String estado = Tarea.esEstadoValido(tarea.getEstado())
                    ? tarea.getEstado()
                    : Tarea.ESTADO_PENDIENTE;
            tablero.get(estado).add(tarea);
        }
        return tablero;
    }

    @Transactional(readOnly = true)
    public List<TareaData> tareasEquipo(Long idEquipo, Long idUsuario) {
        if (idEquipo == null || idUsuario == null) {
            throw new TareaServiceException("Los identificadores del equipo y del usuario son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new TareaServiceException("No existe equipo con id " + idEquipo));
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new TareaServiceException("No existe usuario con id " + idUsuario));
        if (equipo.getRolUsuario(usuario) == null) {
            throw new TareaServiceException("El usuario no pertenece al equipo");
        }

        return tareaRepository.findByEquipo_Id(idEquipo).stream()
                .map(this::tareaData)
                .sorted((a, b) -> a.getId().compareTo(b.getId()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Map<String, List<TareaData>> tareasEquipoPorEstado(Long idEquipo, Long idUsuario) {
        return agruparTareasPorEstado(tareasEquipo(idEquipo, idUsuario));
    }

    @Transactional(readOnly = true)
    public Map<String, Long> resumenEstadosTareasEquipo(Long idEquipo, Long idUsuario) {
        Map<String, Long> resumen = new LinkedHashMap<>();
        tareasEquipoPorEstado(idEquipo, idUsuario)
                .forEach((estado, tareas) -> resumen.put(estado, (long) tareas.size()));
        return resumen;
    }

    @Transactional(readOnly = true)
    public Map<String, Long> resumenPrioridadesTareasEquipo(Long idEquipo, Long idUsuario) {
        Map<String, Long> resumen = new LinkedHashMap<>();
        for (String prioridad : Arrays.asList("Low", "Medium", "High", "Critical")) {
            resumen.put(prioridad, 0L);
        }
        for (TareaData tarea : tareasEquipo(idEquipo, idUsuario)) {
            resumen.merge(tarea.getPrioridad(), 1L, Long::sum);
        }
        return resumen;
    }

    @Transactional(readOnly = true)
    public Map<EquipoData, List<TareaData>> tareasEquipoAsignadasPorEquipo(Long idUsuario) {
        if (idUsuario == null) {
            throw new TareaServiceException("El identificador del usuario es obligatorio");
        }
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new TareaServiceException("Usuario " + idUsuario + " no existe al listar tareas de equipo"));

        List<Tarea> tareasAsignadas = tareaRepository.findByUsuario_IdAndEquipoIsNotNull(idUsuario).stream()
                .filter(tarea -> tarea.getEquipo() != null && tarea.getEquipo().getRolUsuario(usuario) != null)
                .sorted(Comparator
                        .comparing((Tarea tarea) -> tarea.getEquipo().getNombre(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(tarea -> tarea.getEquipo().getId())
                        .thenComparing(Tarea::getId))
                .collect(Collectors.toList());

        Map<EquipoData, List<TareaData>> tareasPorEquipo = new LinkedHashMap<>();
        for (Tarea tarea : tareasAsignadas) {
            EquipoData equipoData = modelMapper.map(tarea.getEquipo(), EquipoData.class);
            tareasPorEquipo.computeIfAbsent(equipoData, k -> new ArrayList<>())
                    .add(tareaData(tarea));
        }
        return tareasPorEquipo;
    }

    @Transactional(readOnly = true)
    public Map<EquipoData, List<TareaData>> buscarTareasEquipoAsignadasPorEquipo(Long idUsuario, String termino) {
        if (termino == null) {
            throw new TareaServiceException("La consulta no puede ser nula");
        }
        String terminoNormalizado = termino.trim().toLowerCase(Locale.ROOT);
        Map<EquipoData, List<TareaData>> resultado = new LinkedHashMap<>();
        for (Map.Entry<EquipoData, List<TareaData>> entry : tareasEquipoAsignadasPorEquipo(idUsuario).entrySet()) {
            List<TareaData> coincidentes = entry.getValue().stream()
                    .filter(tarea -> tarea.getTitulo().toLowerCase(Locale.ROOT).contains(terminoNormalizado))
                    .collect(Collectors.toList());
            if (!coincidentes.isEmpty()) {
                resultado.put(entry.getKey(), coincidentes);
            }
        }
        return resultado;
    }

    @Transactional(readOnly = true)
    public List<TareaData> buscarTareasUsuario(Long idUsuario, String termino) {
        if (termino == null) {
            throw new TareaServiceException("La consulta no puede ser nula");
        }
        String terminoNormalizado = termino.trim().toLowerCase(Locale.ROOT);
        return allTareasUsuario(idUsuario).stream()
                .filter(tarea -> tarea.getTitulo().toLowerCase(Locale.ROOT).contains(terminoNormalizado))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Map<String, List<TareaData>> buscarTareasUsuarioPorEstado(Long idUsuario, String termino) {
        if (idUsuario == null) {
            throw new TareaServiceException("El identificador del usuario es obligatorio");
        }
        return agruparTareasPorEstado(buscarTareasUsuario(idUsuario, termino));
    }

    // Tareas personales del usuario y de sus equipos con fecha límite en el mes indicado, agrupadas por día
    @Transactional(readOnly = true)
    public Map<LocalDate, List<TareaData>> tareasCalendarioUsuario(Long idUsuario, YearMonth mes) {
        if (idUsuario == null) {
            throw new TareaServiceException("El identificador del usuario es obligatorio");
        }
        if (mes == null) {
            throw new TareaServiceException("El mes del calendario es obligatorio");
        }
        List<TareaData> tareas = new ArrayList<>(allTareasUsuario(idUsuario));
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        for (Equipo equipo : usuario.getEquipos()) {
            for (Tarea tareaEquipo : tareaRepository.findByEquipo_Id(equipo.getId())) {
                tareas.add(tareaData(tareaEquipo));
            }
        }
        Map<LocalDate, List<TareaData>> calendario = new TreeMap<>();
        for (TareaData tarea : tareas) {
            if (tarea.getFechaLimite() != null && YearMonth.from(tarea.getFechaLimite()).equals(mes)) {
                calendario.computeIfAbsent(tarea.getFechaLimite(), dia -> new ArrayList<>()).add(tarea);
            }
        }
        return calendario;
    }

    // Tareas personales del usuario sin fecha límite, para mostrarlas aparte del calendario
    @Transactional(readOnly = true)
    public List<TareaData> tareasSinFechaUsuario(Long idUsuario) {
        return allTareasUsuario(idUsuario).stream()
                .filter(tarea -> tarea.getFechaLimite() == null)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public TareaData findById(Long tareaId) {
        logger.debug("Buscando tarea " + tareaId);
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        if (tarea == null) return null;
        else return tareaData(tarea);
    }

    @Transactional(readOnly = true)
    public TareaData obtenerTareaUsuario(Long idUsuario, Long idTarea) {
        if (idUsuario == null || idTarea == null) {
            throw new TareaServiceException("Los identificadores del usuario y de la tarea son obligatorios");
        }
        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new TareaServiceException("No existe tarea con id " + idTarea));
        if (tarea.getEquipo() != null) {
            throw new TareaServiceException("La tarea pertenece a un equipo");
        }
        if (tarea.getUsuario() == null || !idUsuario.equals(tarea.getUsuario().getId())) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }
        return tareaData(tarea);
    }

    private TareaData tareaData(Tarea tarea) {
        TareaData tareaData = modelMapper.map(tarea, TareaData.class);
        tareaData.setEquipoId(tarea.getEquipo() == null ? null : tarea.getEquipo().getId());
        return tareaData;
    }

    private void comprobarPermisoGestionarTareasEquipo(Equipo equipo, Usuario usuario, String accion) {
        RolEquipo rol = equipo.getRolUsuario(usuario);
        if (rol != RolEquipo.PROPIETARIO && rol != RolEquipo.COORDINADOR) {
            throw new TareaServiceException("Solo el propietario o el coordinador puede " + accion + " tareas de equipo");
        }
    }

    @Transactional
    public TareaData modificaTarea(Long idTarea, String nuevoTitulo, String nuevoEstado, String nuevaDificultad, String nuevaPrioridad, Integer nuevaDuracion) {
        // Sin fecha límite nueva, se conserva la que ya tuviera la tarea
        Tarea tareaActual = tareaRepository.findById(idTarea).orElse(null);
        LocalDate fechaLimiteActual = tareaActual == null ? null : tareaActual.getFechaLimite();
        return modificaTarea(idTarea, nuevoTitulo, nuevoEstado, nuevaDificultad, nuevaPrioridad, nuevaDuracion,
                fechaLimiteActual);
    }

    @Transactional
    public TareaData modificaTarea(Long idTarea, String nuevoTitulo, String nuevoEstado, String nuevaDificultad,
                                   String nuevaPrioridad, Integer nuevaDuracion, LocalDate nuevaFechaLimite) {
        // Sin descripción nueva, se conserva la que ya tuviera la tarea
        Tarea tareaActual = tareaRepository.findById(idTarea).orElse(null);
        String descripcionActual = tareaActual == null ? null : tareaActual.getDescripcion();
        return modificaTarea(idTarea, nuevoTitulo, nuevoEstado, nuevaDificultad, nuevaPrioridad, nuevaDuracion,
                nuevaFechaLimite, descripcionActual);
    }

    @Transactional
    public TareaData modificaTarea(Long idTarea, String nuevoTitulo, String nuevoEstado, String nuevaDificultad,
                                   String nuevaPrioridad, Integer nuevaDuracion, LocalDate nuevaFechaLimite,
                                   String nuevaDescripcion) {
        logger.debug("Modificando tarea " + idTarea + " - " + nuevoTitulo);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        tarea.setFechaLimite(nuevaFechaLimite);
        tarea.setTitulo(nuevoTitulo);
        tarea.setDescripcion(normalizarDescripcion(nuevaDescripcion));
        tarea.setEstado((nuevoEstado == null || nuevoEstado.trim().isEmpty()) ? "Pendiente" : nuevoEstado);
        tarea.setDificultad((nuevaDificultad == null || nuevaDificultad.trim().isEmpty()) ? "Trivial" : nuevaDificultad);
        tarea.setPrioridad((nuevaPrioridad == null || nuevaPrioridad.trim().isEmpty()) ? "Low" : nuevaPrioridad);
        tarea.setDuracion((nuevaDuracion == null) ? 0 : nuevaDuracion);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public TareaData actualizarDescripcionTarea(Long idUsuario, Long idTarea, String nuevaDescripcion) {
        if (idUsuario == null || idTarea == null) {
            throw new TareaServiceException("Los identificadores del usuario y de la tarea son obligatorios");
        }
        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new TareaServiceException("No existe tarea con id " + idTarea));
        if (tarea.getEquipo() != null) {
            throw new TareaServiceException("La tarea pertenece a un equipo");
        }
        if (tarea.getUsuario() == null || !idUsuario.equals(tarea.getUsuario().getId())) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }
        tarea.setDescripcion(normalizarDescripcion(nuevaDescripcion));
        tarea = tareaRepository.save(tarea);
        return tareaData(tarea);
    }

    @Transactional
    public TareaData cambiarEstadoTarea(Long idUsuario, Long idTarea, String nuevoEstado) {
        if (idUsuario == null || idTarea == null) {
            throw new TareaServiceException("Los identificadores del usuario y de la tarea son obligatorios");
        }
        if (!Tarea.esEstadoValido(nuevoEstado)) {
            throw new TareaServiceException("Estado de tarea no válido: " + nuevoEstado);
        }
        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new TareaServiceException("No existe tarea con id " + idTarea));
        if (tarea.getEquipo() != null) {
            throw new TareaServiceException("La tarea pertenece a un equipo");
        }
        if (tarea.getUsuario() == null || !idUsuario.equals(tarea.getUsuario().getId())) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }
        tarea.setEstado(nuevoEstado);
        tarea = tareaRepository.save(tarea);
        return tareaData(tarea);
    }

    @Transactional
    public TareaData cambiarEstadoTareaEquipo(Long idEquipo, Long idUsuario, Long idTarea, String nuevoEstado) {
        if (idEquipo == null || idUsuario == null || idTarea == null) {
            throw new TareaServiceException("Los identificadores del equipo, usuario y tarea son obligatorios");
        }
        if (!Tarea.esEstadoValido(nuevoEstado)) {
            throw new TareaServiceException("Estado de tarea no válido: " + nuevoEstado);
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new TareaServiceException("No existe equipo con id " + idEquipo));
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new TareaServiceException("No existe usuario con id " + idUsuario));
        RolEquipo rol = equipo.getRolUsuario(usuario);
        if (rol == null) {
            throw new TareaServiceException("El usuario no pertenece al equipo");
        }
        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new TareaServiceException("No existe tarea con id " + idTarea));
        if (tarea.getEquipo() == null || !idEquipo.equals(tarea.getEquipo().getId())) {
            throw new TareaServiceException("La tarea no pertenece al equipo");
        }
        boolean puedeGestionar = rol == RolEquipo.PROPIETARIO || rol == RolEquipo.COORDINADOR;
        boolean esTareaPropia = rol == RolEquipo.COLABORADOR
                && tarea.getUsuario() != null
                && idUsuario.equals(tarea.getUsuario().getId());
        if (!puedeGestionar && !esTareaPropia) {
            throw new TareaServiceException("Solo puedes cambiar el estado de tus propias tareas de equipo");
        }
        tarea.setEstado(nuevoEstado);
        tarea = tareaRepository.save(tarea);
        return tareaData(tarea);
    }

    @Transactional
    public TareaData modificarTareaEquipo(Long idEquipo, Long idUsuario, Long idTarea, String nuevoTitulo) {
        if (idEquipo == null || idUsuario == null || idTarea == null) {
            throw new TareaServiceException("Los identificadores del equipo, usuario y tarea son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new TareaServiceException("No existe equipo con id " + idEquipo));
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new TareaServiceException("No existe usuario con id " + idUsuario));
        comprobarPermisoGestionarTareasEquipo(equipo, usuario, "modificar");

        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new TareaServiceException("No existe tarea con id " + idTarea));
        if (tarea.getEquipo() == null || !idEquipo.equals(tarea.getEquipo().getId())) {
            throw new TareaServiceException("La tarea no pertenece al equipo");
        }
        tarea.setTitulo(nuevoTitulo);
        tareaRepository.save(tarea);
        return tareaData(tarea);
    }

    @Transactional
    public TareaData modificarTareaEquipo(Long idEquipo, Long idUsuario, Long idTarea, String nuevoTitulo,
                                          String nuevoEstado, String nuevaDificultad, String nuevaPrioridad,
                                          Integer nuevaDuracion, Long idUsuarioAsignado) {
        // Sin fecha límite nueva, se conserva la que ya tuviera la tarea
        Tarea tareaActual = idTarea == null ? null : tareaRepository.findById(idTarea).orElse(null);
        LocalDate fechaLimiteActual = tareaActual == null ? null : tareaActual.getFechaLimite();
        return modificarTareaEquipo(idEquipo, idUsuario, idTarea, nuevoTitulo, nuevoEstado, nuevaDificultad,
                nuevaPrioridad, nuevaDuracion, idUsuarioAsignado, fechaLimiteActual);
    }

    @Transactional
    public TareaData modificarTareaEquipo(Long idEquipo, Long idUsuario, Long idTarea, String nuevoTitulo,
                                          String nuevoEstado, String nuevaDificultad, String nuevaPrioridad,
                                          Integer nuevaDuracion, Long idUsuarioAsignado,
                                          LocalDate nuevaFechaLimite) {
        // Sin descripción nueva, se conserva la que ya tuviera la tarea
        Tarea tareaActual = idTarea == null ? null : tareaRepository.findById(idTarea).orElse(null);
        String descripcionActual = tareaActual == null ? null : tareaActual.getDescripcion();
        return modificarTareaEquipo(idEquipo, idUsuario, idTarea, nuevoTitulo, nuevoEstado, nuevaDificultad,
                nuevaPrioridad, nuevaDuracion, idUsuarioAsignado, nuevaFechaLimite, descripcionActual);
    }

    @Transactional
    public TareaData modificarTareaEquipo(Long idEquipo, Long idUsuario, Long idTarea, String nuevoTitulo,
                                          String nuevoEstado, String nuevaDificultad, String nuevaPrioridad,
                                          Integer nuevaDuracion, Long idUsuarioAsignado,
                                          LocalDate nuevaFechaLimite, String nuevaDescripcion) {
        if (idEquipo == null || idUsuario == null || idTarea == null) {
            throw new TareaServiceException("Los identificadores del equipo, usuario y tarea son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new TareaServiceException("No existe equipo con id " + idEquipo));
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new TareaServiceException("No existe usuario con id " + idUsuario));
        comprobarPermisoGestionarTareasEquipo(equipo, usuario, "modificar");

        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new TareaServiceException("No existe tarea con id " + idTarea));
        if (tarea.getEquipo() == null || !idEquipo.equals(tarea.getEquipo().getId())) {
            throw new TareaServiceException("La tarea no pertenece al equipo");
        }

        Usuario responsable = null;
        if (idUsuarioAsignado != null) {
            responsable = usuarioRepository.findById(idUsuarioAsignado)
                    .orElseThrow(() -> new TareaServiceException(
                            "No existe usuario con id " + idUsuarioAsignado));
            if (equipo.getUsuarios().stream().noneMatch(miembro -> idUsuarioAsignado.equals(miembro.getId()))) {
                throw new TareaServiceException("El usuario asignado no pertenece al equipo");
            }
        }

        tarea.setTitulo(nuevoTitulo);
        tarea.setDescripcion(normalizarDescripcion(nuevaDescripcion));
        tarea.setEstado((nuevoEstado == null || nuevoEstado.trim().isEmpty()) ? "Pendiente" : nuevoEstado);
        tarea.setDificultad((nuevaDificultad == null || nuevaDificultad.trim().isEmpty())
                ? "Trivial" : nuevaDificultad);
        tarea.setPrioridad((nuevaPrioridad == null || nuevaPrioridad.trim().isEmpty())
                ? "Low" : nuevaPrioridad);
        tarea.setDuracion(nuevaDuracion == null || nuevaDuracion < 0 ? 0 : nuevaDuracion);
        tarea.setUsuario(responsable);
        tarea.setFechaLimite(nuevaFechaLimite);
        tareaRepository.save(tarea);
        return tareaData(tarea);
    }

    @Transactional
    public void eliminarTareaEquipo(Long idEquipo, Long idUsuario, Long idTarea) {
        if (idEquipo == null || idUsuario == null || idTarea == null) {
            throw new TareaServiceException("Los identificadores del equipo, usuario y tarea son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new TareaServiceException("No existe equipo con id " + idEquipo));
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new TareaServiceException("No existe usuario con id " + idUsuario));
        if (equipo.getRolUsuario(usuario) != RolEquipo.PROPIETARIO) {
            throw new TareaServiceException("Solo el propietario puede eliminar tareas de equipo");
        }

        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new TareaServiceException("No existe tarea con id " + idTarea));
        if (tarea.getEquipo() == null || !idEquipo.equals(tarea.getEquipo().getId())) {
            throw new TareaServiceException("La tarea no pertenece al equipo");
        }
        tareaRepository.delete(tarea);
    }

        // Al borrar una tarea vinculada a una cita aceptada, la cita se cancela
    private void cancelarCitasVinculadas(Tarea tarea) {
        for (Cita cita : citaRepository.findByTarea_IdOrTareaRemitente_Id(tarea.getId(), tarea.getId())) {
            boolean eraDelDestinatario = cita.getTarea() != null && tarea.getId().equals(cita.getTarea().getId());
            Tarea otraTarea;
            Usuario quienBorra;
            Usuario aviso;
            if (eraDelDestinatario) {
                cita.setTarea(null);
                otraTarea = cita.getTareaRemitente();
                quienBorra = cita.getDestinatario();
                aviso = cita.getRemitente();
            } else {
                cita.setTareaRemitente(null);
                otraTarea = cita.getTarea();
                quienBorra = cita.getRemitente();
                aviso = cita.getDestinatario();
            }
            if (Cita.ESTADO_ACEPTADA.equals(cita.getEstado())) {
                cita.setEstado(Cita.ESTADO_CANCELADA);
                if (otraTarea != null) {
                    otraTarea.setEstado(Tarea.ESTADO_CANCELADA);
                    tareaRepository.save(otraTarea);
                }
                notificacionRepository.save(new Notificacion(aviso,
                        quienBorra.getEmail() + " ha cancelado la cita: " + cita.getMotivo()));
            }
            citaRepository.save(cita);
        }
    }

    @Transactional
    public void borraTarea(Long idTarea) {
        logger.debug("Borrando tarea " + idTarea);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        cancelarCitasVinculadas(tarea);
        tareaRepository.delete(tarea);
    }

    @Transactional
    public boolean usuarioContieneTarea(Long usuarioId, Long tareaId) {
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (tarea == null || usuario == null) {
            throw new TareaServiceException("No existe tarea o usuario id");
        }
        return usuario.getTareas().contains(tarea);
    }

    // Utilidad para recuperar una tarea por su título en la BD
    @Transactional(readOnly = true)
    public TareaData buscarTareaPorTitulo(Long usuarioId, String titulo) {
        return allTareasUsuario(usuarioId).stream()
                .filter(t -> t.getTitulo().equals(titulo))
                .findFirst()
                .orElse(null);
    }
}
