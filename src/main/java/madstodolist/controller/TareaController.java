package madstodolist.controller;

import madstodolist.service.SubtareaService;
import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.EquipoNotFoundException;
import madstodolist.controller.exception.UsuarioAsignadoNoMiembroEquipoException;
import madstodolist.controller.exception.UsuarioNoMiembroEquipoException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.UsuarioSinPermisoTareasEquipoException;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.dto.ProgresoSubtareasData;
import madstodolist.dto.TareaData;
import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.RolEquipo;
import madstodolist.model.Tarea;
import madstodolist.service.EquipoService;
import madstodolist.service.EquipoServiceException;
import madstodolist.service.TareaService;
import madstodolist.service.TareaServiceException;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpSession;
import java.net.URI;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Controller
public class TareaController {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    ManagerUserSession managerUserSession;

    @Autowired 
    SubtareaService subtareaService;

    private static final List<String> DIAS_SEMANA = Arrays.asList(
            "Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo");

    private void comprobarUsuarioLogeado(Long idUsuario) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (!idUsuario.equals(idUsuarioLogeado))
            throw new UsuarioNoLogeadoException();
    }

    private UsuarioData usuarioActual() {
        Long idUsuario = managerUserSession.usuarioLogeado();
        UsuarioData usuario = idUsuario == null ? null : usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        return usuario;
    }

    private EquipoData equipoExistente(Long idEquipo) {
        try {
            return equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException ex) {
            throw new EquipoNotFoundException();
        }
    }

    private RolEquipo rolDelUsuarioEnEquipo(Long idEquipo, Long idUsuario) {
        try {
            return equipoService.obtenerRolUsuario(idEquipo, idUsuario);
        } catch (EquipoServiceException ex) {
            if ("El usuario no pertenece al equipo".equals(ex.getMessage())) {
                throw new UsuarioNoMiembroEquipoException();
            }
            throw ex;
        }
    }

    private boolean puedeGestionarTareas(RolEquipo rol) {
        return rol == RolEquipo.PROPIETARIO || rol == RolEquipo.COORDINADOR;
    }

    private String normalizarVista(String vista) {
        return "tablero".equalsIgnoreCase(vista) ? "tablero" : "lista";
    }

    private String redireccionVista(String rutaBase, String vista) {
        return "redirect:" + rutaBase + ("tablero".equalsIgnoreCase(vista) ? "?vista=tablero" : "");
    }

    private void comprobarPermisoEliminarTareaEquipo(RolEquipo rol) {
        if (rol != RolEquipo.PROPIETARIO) {
            throw new UsuarioSinPermisoTareasEquipoException();
        }
    }

    private Map<Long, String> nombresMiembrosEquipo(Long idEquipo) {
        Map<Long, String> nombresMiembros = new HashMap<>();
        for (UsuarioData miembro : equipoService.usuariosEquipo(idEquipo)) {
            String nombreVisible = miembro.getNombre() == null || miembro.getNombre().trim().isEmpty()
                    ? miembro.getEmail() : miembro.getNombre();
            nombresMiembros.put(miembro.getId(), nombreVisible);
        }
        return nombresMiembros;
    }

    private TareaData tareaDeEquipo(Long idEquipo, Long idTarea) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null || !idEquipo.equals(tarea.getEquipoId())) {
            throw new TareaNotFoundException();
        }
        return tarea;
    }

    private void comprobarPermisoGestionarTareas(RolEquipo rol) {
        if (!puedeGestionarTareas(rol)) {
            throw new UsuarioSinPermisoTareasEquipoException();
        }
    }

    private void comprobarPermisoAsignarTarea(RolEquipo rol, TareaData tarea,
                                               Long idUsuarioSolicitante, Long idUsuarioAsignado) {
        if (puedeGestionarTareas(rol)) {
            return;
        }
        boolean puedeAsignarse = rol == RolEquipo.COLABORADOR
                && idUsuarioSolicitante.equals(idUsuarioAsignado)
                && (tarea.getUsuarioId() == null || idUsuarioSolicitante.equals(tarea.getUsuarioId()));
        boolean puedeDesasignarse = rol == RolEquipo.COLABORADOR
                && idUsuarioAsignado == null
                && idUsuarioSolicitante.equals(tarea.getUsuarioId());
        if (!puedeAsignarse && !puedeDesasignarse) {
            throw new UsuarioSinPermisoTareasEquipoException();
        }
    }

    @GetMapping("/usuarios/{id}/tareas/nueva")
    public String formNuevaTarea(@PathVariable(value="id") Long idUsuario,
                                 @ModelAttribute TareaData tareaData, Model model,
                                 HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        model.addAttribute("usuario", usuario);
        return "formNuevaTarea";
    }

    @PostMapping("/usuarios/{id}/tareas/nueva")
    public String nuevaTarea(@PathVariable(value="id") Long idUsuario, @ModelAttribute TareaData tareaData,
                             @RequestParam(value="vista", required=false) String vista,
                             Model model, RedirectAttributes flash,
                             HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        tareaService.nuevaTareaUsuario(idUsuario, tareaData.getTitulo(), tareaData.getEstado(), tareaData.getDificultad(),
                tareaData.getPrioridad(), tareaData.getDuracion(), tareaData.getFechaLimite(), tareaData.getDescripcion());
        flash.addFlashAttribute("mensaje", "Tarea creada correctamente");
        return redireccionVista("/usuarios/" + idUsuario + "/tareas", vista);
     }

    @GetMapping("/tareas/{id}")
    public String descripcionTarea(@PathVariable(value="id") Long idTarea,
                                   @RequestParam(value="origen", required=false) String origen,
                                   @RequestParam(value="mes", required=false) String mes,
                                   Model model, HttpSession session) {

        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        UsuarioData usuario = usuarioActual();
        if (tarea.getEquipoId() != null) {
            // Tarea de equipo: cualquier miembro puede consultarla, solo editan propietario y coordinador
            RolEquipo rol = rolDelUsuarioEnEquipo(tarea.getEquipoId(), usuario.getId());
            model.addAttribute("puedeEditarTarea", puedeGestionarTareas(rol));
        } else {
            // Tarea personal: solo su dueño
            comprobarUsuarioLogeado(tarea.getUsuarioId());
            model.addAttribute("puedeEditarTarea", true);
        }

        model.addAttribute("usuario", usuario);
        model.addAttribute("tareaDescripcion", tarea);
        model.addAttribute("mesCalendario", mesCalendarioOrigen(origen, mes));
        model.addAttribute("origenMisTareas", "mis-tareas".equals(origen));
        model.addAttribute("subtareas", subtareaService.subtareasTarea(idTarea));
        model.addAttribute("progresoSubtareas", subtareaService.progresoSubtareas(idTarea));
        model.addAttribute("puedeModificarSubtareas", subtareaService.puedeModificarSubtareas(usuario.getId(), idTarea));
        return "descripcionTarea";
    }

    @GetMapping("/usuarios/{id}/tareas")
    public String listadoTareas(@PathVariable(value="id") Long idUsuario,
                                @RequestParam(value="busqueda", required=false) String busqueda,
                                @RequestParam(value="vista", required=false) String vista,
                                @RequestHeader(value="X-Requested-With", required=false) String requestedWith,
                                Model model, HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        String vistaActual = normalizarVista(vista);
        List<TareaData> tareas = (busqueda == null)
                ? tareaService.allTareasUsuario(idUsuario)
                : tareaService.buscarTareasUsuario(idUsuario, busqueda);
        Map<String, List<TareaData>> tableroTareas = (busqueda == null)
                ? tareaService.tareasUsuarioPorEstado(idUsuario)
                : tareaService.buscarTareasUsuarioPorEstado(idUsuario, busqueda);
        Map<EquipoData, List<TareaData>> tareasEquipoPorEquipo = (busqueda == null)
                ? tareaService.tareasEquipoAsignadasPorEquipo(idUsuario)
                : tareaService.buscarTareasEquipoAsignadasPorEquipo(idUsuario, busqueda);
        Map<Long, RolEquipo> rolesEquipos = equipoService.rolesEquiposUsuario(idUsuario);
        Map<Long, ProgresoSubtareasData> progresoSubtareasPorTarea = new HashMap<>();
        for (TareaData tarea : tareas) {
            progresoSubtareasPorTarea.put(tarea.getId(), subtareaService.progresoSubtareas(tarea.getId()));
        }
        model.addAttribute("usuario", usuario);
        model.addAttribute("tareas", tareas);
        model.addAttribute("tableroTareas", tableroTareas);
        model.addAttribute("tareasEquipoPorEquipo", tareasEquipoPorEquipo);
        model.addAttribute("rolesEquipos", rolesEquipos);
        model.addAttribute("progresoSubtareasPorTarea", progresoSubtareasPorTarea);
        model.addAttribute("estadosTablero", Tarea.ESTADOS_TABLERO);
        model.addAttribute("vista", vistaActual);
        model.addAttribute("busqueda", busqueda != null ? busqueda : "");
        if ("XMLHttpRequest".equals(requestedWith)) {
            return "listaTareas :: contenedorTareas";
        }
        return "listaTareas";
    }

    @GetMapping("/usuarios/{id}/tareas/calendario")
    public String calendarioTareas(@PathVariable(value="id") Long idUsuario,
                                   @RequestParam(value="mes", required=false) String mes,
                                   Model model) {

        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        LocalDate hoy = LocalDate.now();
        YearMonth mesActual = YearMonth.from(hoy);
        YearMonth mesMostrado = parsearMes(mes, mesActual);

        Map<Long, String> nombresEquipos = new HashMap<>();
        for (EquipoData equipo : equipoService.equiposUsuario(idUsuario)) {
            nombresEquipos.put(equipo.getId(), equipo.getNombre());
        }

        String nombreMes = mesMostrado.getMonth().getDisplayName(TextStyle.FULL, new Locale("es", "ES"));
        model.addAttribute("usuario", usuario);
        model.addAttribute("tituloMes", nombreMes.substring(0, 1).toUpperCase() + nombreMes.substring(1)
                + " " + mesMostrado.getYear());
        model.addAttribute("mes", mesMostrado);
        model.addAttribute("mesAnterior", mesMostrado.minusMonths(1).toString());
        model.addAttribute("mesSiguiente", mesMostrado.plusMonths(1).toString());
        model.addAttribute("esMesActual", mesMostrado.equals(mesActual));
        model.addAttribute("hoy", hoy);
        model.addAttribute("diasSemana", DIAS_SEMANA);
        model.addAttribute("semanas", semanasDelCalendario(mesMostrado));
        model.addAttribute("tareasPorDia", tareaService.tareasCalendarioUsuario(idUsuario, mesMostrado));
        model.addAttribute("tareasSinFecha", tareaService.tareasSinFechaUsuario(idUsuario));
        model.addAttribute("nombresEquipos", nombresEquipos);
        return "calendarioTareas";
    }

    // Un mes inválido o ausente en la URL muestra el mes actual
    private YearMonth parsearMes(String mes, YearMonth porDefecto) {
        if (mes == null || mes.trim().isEmpty()) {
            return porDefecto;
        }
        try {
            return YearMonth.parse(mes.trim());
        } catch (DateTimeParseException ex) {
            return porDefecto;
        }
    }

    // Mes del calendario al que volver cuando se llega a una tarea desde la vista de calendario,
    // o null si se llegó desde otra vista
    private String mesCalendarioOrigen(String origen, String mes) {
        if (!"calendario".equals(origen)) {
            return null;
        }
        return parsearMes(mes, YearMonth.now()).toString();
    }

    // Semanas (de lunes a domingo) que cubren completamente el mes indicado
    private List<List<LocalDate>> semanasDelCalendario(YearMonth mes) {
        LocalDate primerDia = mes.atDay(1);
        LocalDate ultimoDia = mes.atEndOfMonth();
        LocalDate inicio = primerDia.minusDays(primerDia.getDayOfWeek().getValue() - 1L);
        LocalDate fin = ultimoDia.plusDays(7L - ultimoDia.getDayOfWeek().getValue());

        List<List<LocalDate>> semanas = new ArrayList<>();
        for (LocalDate dia = inicio; !dia.isAfter(fin); dia = dia.plusDays(7)) {
            List<LocalDate> semana = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                semana.add(dia.plusDays(i));
            }
            semanas.add(semana);
        }
        return semanas;
    }

    @PostMapping("/tareas/{id}/estado")
    public ResponseEntity<?> cambiarEstadoTarea(@PathVariable("id") Long idTarea,
                                                @RequestParam("estado") String nuevoEstado,
                                                @RequestParam(value = "vista", required = false) String vista,
                                                @RequestHeader(value = "X-Requested-With", required = false) String requestedWith) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null || tarea.getEquipoId() != null) {
            throw new TareaNotFoundException();
        }
        comprobarUsuarioLogeado(tarea.getUsuarioId());

        TareaData actualizada;
        try {
            actualizada = tareaService.cambiarEstadoTarea(tarea.getUsuarioId(), idTarea, nuevoEstado);
        } catch (TareaServiceException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }

        if ("XMLHttpRequest".equals(requestedWith)) {
            return ResponseEntity.ok(actualizada);
        }
        String destino = "/usuarios/" + tarea.getUsuarioId() + "/tareas"
                + ("tablero".equalsIgnoreCase(vista) ? "?vista=tablero" : "");
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(destino)).build();
    }

    @GetMapping("/equipos/{id}/tareas")
    public String listadoTareasEquipo(@PathVariable("id") Long idEquipo,
                                      @RequestParam(value = "vista", required = false) String vista,
                                      Model model) {
        UsuarioData usuario = usuarioActual();
        EquipoData equipo = equipoExistente(idEquipo);
        RolEquipo rol = rolDelUsuarioEnEquipo(idEquipo, usuario.getId());
        String vistaActual = normalizarVista(vista);
        List<TareaData> tareas = tareaService.tareasEquipo(idEquipo, usuario.getId());
        Map<String, List<TareaData>> tableroTareas = tareaService.tareasEquipoPorEstado(idEquipo, usuario.getId());
        Map<Long, String> nombresMiembros = new HashMap<>();
        for (UsuarioData miembro : equipoService.usuariosEquipo(idEquipo)) {
            String nombreVisible = miembro.getNombre() == null || miembro.getNombre().trim().isEmpty()
                    ? miembro.getEmail() : miembro.getNombre();
            nombresMiembros.put(miembro.getId(), nombreVisible);
        }
        model.addAttribute("usuario", usuario);
        model.addAttribute("equipo", equipo);
        model.addAttribute("tareas", tareas);
        model.addAttribute("tableroTareas", tableroTareas);
        model.addAttribute("estadosTablero", Tarea.ESTADOS_TABLERO);
        model.addAttribute("vista", vistaActual);
        model.addAttribute("puedeGestionarTareas", puedeGestionarTareas(rol));
        model.addAttribute("puedeEliminarTareas", rol == RolEquipo.PROPIETARIO);
        model.addAttribute("puedeAsignarsePropio", rol == RolEquipo.COLABORADOR);
        model.addAttribute("puedeEliminarTareas", rol == RolEquipo.PROPIETARIO);
        model.addAttribute("nombresMiembros", nombresMiembrosEquipo(idEquipo));
        return "listaTareasEquipo";
    }

    @PostMapping("/equipos/{id}/tareas/{idTarea}/estado")
    public ResponseEntity<?> cambiarEstadoTareaEquipo(@PathVariable("id") Long idEquipo,
                                                      @PathVariable("idTarea") Long idTarea,
                                                      @RequestParam("estado") String nuevoEstado,
                                                      @RequestParam(value = "vista", required = false) String vista,
                                                      @RequestHeader(value = "X-Requested-With", required = false) String requestedWith) {
        UsuarioData usuario = usuarioActual();
        equipoExistente(idEquipo);
        RolEquipo rol = rolDelUsuarioEnEquipo(idEquipo, usuario.getId());
        TareaData tarea = tareaDeEquipo(idEquipo, idTarea);

        boolean puedeCambiarEstado = puedeGestionarTareas(rol)
                || (rol == RolEquipo.COLABORADOR && usuario.getId().equals(tarea.getUsuarioId()));
        if (!puedeCambiarEstado) {
            throw new UsuarioSinPermisoTareasEquipoException();
        }

        TareaData actualizada;
        try {
            actualizada = tareaService.cambiarEstadoTareaEquipo(idEquipo, usuario.getId(), idTarea, nuevoEstado);
        } catch (TareaServiceException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }

        if ("XMLHttpRequest".equals(requestedWith)) {
            return ResponseEntity.ok(actualizada);
        }
        String destino = "/equipos/" + idEquipo + "/tareas"
                + ("tablero".equalsIgnoreCase(vista) ? "?vista=tablero" : "");
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(destino)).build();
    }

    @DeleteMapping("/equipos/{id}/tareas/{idTarea}")
    @ResponseBody
    public String eliminarTareaEquipo(@PathVariable("id") Long idEquipo,
                                      @PathVariable("idTarea") Long idTarea) {
        UsuarioData usuario = usuarioActual();
        equipoExistente(idEquipo);
        RolEquipo rol = rolDelUsuarioEnEquipo(idEquipo, usuario.getId());
        if (rol != RolEquipo.PROPIETARIO) {
            throw new UsuarioSinPermisoTareasEquipoException();
        }
        tareaDeEquipo(idEquipo, idTarea);
        tareaService.eliminarTareaEquipo(idEquipo, usuario.getId(), idTarea);
        return "";
    }

    @PostMapping("/equipos/{id}/tareas/{idTarea}/asignar")
    public String asignarTareaEquipo(@PathVariable("id") Long idEquipo,
                                     @PathVariable("idTarea") Long idTarea,
                                     @RequestParam(value = "idUsuarioAsignado", required = false)
                                             Long idUsuarioAsignado,
                                     @RequestParam(value = "vista", required = false) String vista,
                                     RedirectAttributes flash) {
        UsuarioData usuario = usuarioActual();
        equipoExistente(idEquipo);
        RolEquipo rol = rolDelUsuarioEnEquipo(idEquipo, usuario.getId());
        TareaData tarea = tareaDeEquipo(idEquipo, idTarea);
        comprobarPermisoAsignarTarea(rol, tarea, usuario.getId(), idUsuarioAsignado);
        if (idUsuarioAsignado != null && equipoService.usuariosEquipo(idEquipo).stream()
                .noneMatch(miembro -> idUsuarioAsignado.equals(miembro.getId()))) {
            throw new UsuarioAsignadoNoMiembroEquipoException();
        }

        tareaService.asignarTareaEquipo(idEquipo, usuario.getId(), idTarea, idUsuarioAsignado);
        flash.addFlashAttribute("mensaje", idUsuarioAsignado == null
                ? "Tarea desasignada correctamente" : "Tarea asignada correctamente");
        return redireccionVista("/equipos/" + idEquipo + "/tareas", vista);
    }

    @GetMapping("/equipos/{id}/tareas/nueva")
    public String formNuevaTareaEquipo(@PathVariable("id") Long idEquipo, Model model) {
        UsuarioData usuario = usuarioActual();
        EquipoData equipo = equipoExistente(idEquipo);
        comprobarPermisoGestionarTareas(rolDelUsuarioEnEquipo(idEquipo, usuario.getId()));

        model.addAttribute("usuario", usuario);
        model.addAttribute("equipo", equipo);
        model.addAttribute("tareaData", new TareaData());
        return "formNuevaTareaEquipo";
    }

    @PostMapping("/equipos/{id}/tareas/nueva")
    public String nuevaTareaEquipo(@PathVariable("id") Long idEquipo,
                                   @ModelAttribute("tareaData") TareaData tareaData,
                                   @RequestParam(value = "vista", required = false) String vista,
                                   RedirectAttributes flash) {
        UsuarioData usuario = usuarioActual();
        equipoExistente(idEquipo);
        comprobarPermisoGestionarTareas(rolDelUsuarioEnEquipo(idEquipo, usuario.getId()));

        tareaService.nuevaTareaEquipo(idEquipo, usuario.getId(), tareaData.getTitulo(), tareaData.getEstado(),
                tareaData.getDificultad(), tareaData.getPrioridad(), tareaData.getDuracion(), usuario.getId(),
                tareaData.getFechaLimite(), tareaData.getDescripcion());
        flash.addFlashAttribute("mensaje", "Tarea creada correctamente");
        return redireccionVista("/equipos/" + idEquipo + "/tareas", vista);
    }

    @GetMapping("/equipos/{id}/tareas/{idTarea}/editar")
    public String formEditarTareaEquipo(@PathVariable("id") Long idEquipo,
                                        @PathVariable("idTarea") Long idTarea,
                                        Model model) {
        UsuarioData usuario = usuarioActual();
        EquipoData equipo = equipoExistente(idEquipo);
        comprobarPermisoGestionarTareas(rolDelUsuarioEnEquipo(idEquipo, usuario.getId()));
        TareaData tarea = tareaDeEquipo(idEquipo, idTarea);
        TareaData tareaData = new TareaData();
        tareaData.setTitulo(tarea.getTitulo());
        tareaData.setDescripcion(tarea.getDescripcion());
        tareaData.setEstado(tarea.getEstado());
        tareaData.setDificultad(tarea.getDificultad());
        tareaData.setPrioridad(tarea.getPrioridad());
        tareaData.setDuracion(tarea.getDuracion());
        tareaData.setFechaLimite(tarea.getFechaLimite());
        tareaData.setUsuarioId(tarea.getUsuarioId());

        Map<Long, String> nombresMiembros = new HashMap<>();
        for (UsuarioData miembro : equipoService.usuariosEquipo(idEquipo)) {
            String nombreVisible = miembro.getNombre() == null || miembro.getNombre().trim().isEmpty()
                    ? miembro.getEmail() : miembro.getNombre();
            nombresMiembros.put(miembro.getId(), nombreVisible);
        }

        model.addAttribute("usuario", usuario);
        model.addAttribute("equipo", equipo);
        model.addAttribute("tarea", tarea);
        model.addAttribute("tareaData", tareaData);
        model.addAttribute("nombresMiembros", nombresMiembros);
        return "formEditarTareaEquipo";
    }

    @PostMapping("/equipos/{id}/tareas/{idTarea}/editar")
    public String editarTareaEquipo(@PathVariable("id") Long idEquipo,
                                    @PathVariable("idTarea") Long idTarea,
                                    @ModelAttribute("tareaData") TareaData tareaData,
                                    @RequestParam(value = "idUsuarioAsignado", required = false) Long idUsuarioAsignado,
                                    @RequestParam(value = "actualizarAsignacion", required = false, defaultValue = "false") boolean actualizarAsignacion,
                                    @RequestParam(value = "fechaLimite", required = false) String fechaLimiteEnviada,
                                    @RequestParam(value = "descripcion", required = false) String descripcionEnviada,
                                    @RequestParam(value = "vista", required = false) String vista,
                                    RedirectAttributes flash) {
        UsuarioData usuario = usuarioActual();
        equipoExistente(idEquipo);
        comprobarPermisoGestionarTareas(rolDelUsuarioEnEquipo(idEquipo, usuario.getId()));
        TareaData tareaActual = tareaDeEquipo(idEquipo, idTarea);

        if (actualizarAsignacion && idUsuarioAsignado != null && equipoService.usuariosEquipo(idEquipo).stream()
                .noneMatch(miembro -> idUsuarioAsignado.equals(miembro.getId()))) {
            throw new UsuarioAsignadoNoMiembroEquipoException();
        }

        boolean actualizaAtributos = actualizarAsignacion
                || tareaData.getEstado() != null
                || tareaData.getDificultad() != null
                || tareaData.getPrioridad() != null
                || tareaData.getDuracion() != null
                || fechaLimiteEnviada != null
                || descripcionEnviada != null;
        if (actualizaAtributos) {
            String estadoFinal = tareaData.getEstado() != null ? tareaData.getEstado() : tareaActual.getEstado();
            String dificultadFinal = tareaData.getDificultad() != null ? tareaData.getDificultad() : tareaActual.getDificultad();
            String prioridadFinal = tareaData.getPrioridad() != null ? tareaData.getPrioridad() : tareaActual.getPrioridad();
            Integer duracionFinal = tareaData.getDuracion() != null ? tareaData.getDuracion() : tareaActual.getDuracion();
            Long responsableFinal = actualizarAsignacion ? idUsuarioAsignado : tareaActual.getUsuarioId();
            // Si el formulario no envía la fecha límite se conserva la actual; si la envía vacía, se elimina
            LocalDate fechaLimiteFinal = fechaLimiteEnviada != null ? tareaData.getFechaLimite() : tareaActual.getFechaLimite();
            // Si el formulario no envía la descripción se conserva la actual; si la envía vacía, se elimina
            String descripcionFinal = descripcionEnviada != null ? tareaData.getDescripcion() : tareaActual.getDescripcion();
            tareaService.modificarTareaEquipo(idEquipo, usuario.getId(), idTarea, tareaData.getTitulo(),
                    estadoFinal, dificultadFinal, prioridadFinal, duracionFinal, responsableFinal,
                    fechaLimiteFinal, descripcionFinal);
        } else {
            tareaService.modificarTareaEquipo(idEquipo, usuario.getId(), idTarea, tareaData.getTitulo());
        }
        flash.addFlashAttribute("mensaje", "Tarea modificada correctamente");
        return redireccionVista("/equipos/" + idEquipo + "/tareas", vista);
    }

    @PostMapping("/equipos/{id}/tareas/{idTarea}/eliminar")
    public String eliminarTareaEquipo(@PathVariable("id") Long idEquipo,
                                      @PathVariable("idTarea") Long idTarea,
                                      RedirectAttributes flash) {
        UsuarioData usuario = usuarioActual();
        equipoExistente(idEquipo);
        comprobarPermisoEliminarTareaEquipo(rolDelUsuarioEnEquipo(idEquipo, usuario.getId()));
        tareaDeEquipo(idEquipo, idTarea);

        tareaService.eliminarTareaEquipo(idEquipo, usuario.getId(), idTarea);
        flash.addFlashAttribute("mensaje", "Tarea eliminada correctamente");
        return "redirect:/equipos/" + idEquipo + "/tareas";
    }

    @GetMapping("/tareas/{id}/editar")
    public String formEditaTarea(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                                 @RequestParam(value="origen", required=false) String origen,
                                 @RequestParam(value="mes", required=false) String mes,
                                 Model model, HttpSession session) {

        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        UsuarioData usuario = usuarioService.findById(tarea.getUsuarioId());
        model.addAttribute("usuario", usuario);
        model.addAttribute("tarea", tarea);
        tareaData.setTitulo(tarea.getTitulo());
        tareaData.setDescripcion(tarea.getDescripcion());
        tareaData.setEstado(tarea.getEstado());
        tareaData.setDificultad(tarea.getDificultad());
        tareaData.setPrioridad(tarea.getPrioridad());
        tareaData.setDuracion(tarea.getDuracion());
        tareaData.setFechaLimite(tarea.getFechaLimite());
        model.addAttribute("mesCalendario", mesCalendarioOrigen(origen, mes));
        return "formEditarTarea";
    }

    @PostMapping("/tareas/{id}/editar")
    public String grabaTareaModificada(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                                       @RequestParam(value="fechaLimite", required=false) String fechaLimiteEnviada,
                                       @RequestParam(value="descripcion", required=false) String descripcionEnviada,
                                       @RequestParam(value="vista", required=false) String vista,
                                       @RequestParam(value="origen", required=false) String origen,
                                       @RequestParam(value="mes", required=false) String mes,
                                       Model model, RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        Long idUsuario = tarea.getUsuarioId();

        comprobarUsuarioLogeado(idUsuario);

        // Si el formulario no envía la fecha límite se conserva la actual; si la envía vacía, se elimina
        LocalDate fechaLimite = fechaLimiteEnviada != null ? tareaData.getFechaLimite() : tarea.getFechaLimite();
        // Si el formulario no envía la descripción se conserva la actual; si la envía vacía, se elimina
        String descripcion = descripcionEnviada != null ? tareaData.getDescripcion() : tarea.getDescripcion();
        tareaService.modificaTarea(idTarea, tareaData.getTitulo(), tareaData.getEstado(), tareaData.getDificultad(),
                tareaData.getPrioridad(), tareaData.getDuracion(), fechaLimite, descripcion);
        flash.addFlashAttribute("mensaje", "Tarea modificada correctamente");
        String mesCalendario = mesCalendarioOrigen(origen, mes);
        if (mesCalendario != null) {
            // Si se editó desde el calendario, se vuelve al mes de la nueva fecha límite
            // (o al mes que se estaba viendo si la tarea se queda sin fecha)
            String mesDestino = fechaLimite != null ? YearMonth.from(fechaLimite).toString() : mesCalendario;
            return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas/calendario?mes=" + mesDestino;
        }
        return redireccionVista("/usuarios/" + tarea.getUsuarioId() + "/tareas", vista);
    }

    @DeleteMapping("/tareas/{id}")
    @ResponseBody
    // La anotación @ResponseBody sirve para que la cadena devuelta sea la resupuesta
    // de la petición HTTP, en lugar de una plantilla thymeleaf
    public String borrarTarea(@PathVariable(value="id") Long idTarea, RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        tareaService.borraTarea(idTarea);
        return "";
    }
}
