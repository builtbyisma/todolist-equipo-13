package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.EquipoNotFoundException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.UsuarioNoAdministradorException;
import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.RolEquipo;
import madstodolist.service.EquipoService;
import madstodolist.service.EquipoServiceException;
import madstodolist.service.UsuarioService;
import madstodolist.service.TareaService;
import madstodolist.model.Tarea;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class EquipoController {

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private ManagerUserSession managerUserSession;

    @Autowired
    private TareaService tareaService;

    private UsuarioData comprobarUsuarioLogeado() {
        Long idUsuario = managerUserSession.usuarioLogeado();
        UsuarioData usuario = idUsuario != null ? usuarioService.findById(idUsuario) : null;
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        return usuario;
    }

    private UsuarioData comprobarAdministrador() {
        UsuarioData usuario = comprobarUsuarioLogeado();
        if (!usuario.isAdministrador()) {
            throw new UsuarioNoAdministradorException();
        }
        return usuario;
    }

    @GetMapping("/equipos")
    public String listadoEquipos(Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        model.addAttribute("usuario", usuario);
        model.addAttribute("equipos", equipoService.findAllOrdenadoPorNombre());
        model.addAttribute("equiposUsuario", equipoService.equiposUsuario(usuario.getId()));
        return "listaEquipos";
    }

    @GetMapping("/equipos/nuevo")
    public String formNuevoEquipo(Model model) {
        model.addAttribute("usuario", comprobarUsuarioLogeado());
        model.addAttribute("equipoData", new EquipoData());
        return "formNuevoEquipo";
    }

    @PostMapping("/equipos/nuevo")
    public String crearEquipo(@ModelAttribute("equipoData") EquipoData equipoData,
                              Model model, RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        model.addAttribute("usuario", usuario);
        try {
            equipoService.crearEquipo(equipoData.getNombre(), usuario.getId());
        } catch (EquipoServiceException ex) {
            model.addAttribute("error", ex.getMessage());
            return "formNuevoEquipo";
        }
        flash.addFlashAttribute("mensaje", "Equipo creado correctamente");
        return "redirect:/equipos";
    }

    @PostMapping("/equipos/{id}/unirse")
    public String unirseEquipo(@PathVariable("id") Long idEquipo, RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        try {
            equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException ex) {
            throw new EquipoNotFoundException();
        }
        try {
            equipoService.añadirUsuarioAEquipo(idEquipo, usuario.getId());
            flash.addFlashAttribute("mensaje", "Te has unido al equipo correctamente");
        } catch (EquipoServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/equipos";
    }

    @PostMapping("/equipos/{id}/salir")
    public String salirEquipo(@PathVariable("id") Long idEquipo, RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        try {
            equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException ex) {
            throw new EquipoNotFoundException();
        }
        try {
            equipoService.eliminarUsuarioDeEquipo(idEquipo, usuario.getId());
            flash.addFlashAttribute("mensaje", "Has salido del equipo correctamente");
        } catch (EquipoServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/equipos";
    }

    @GetMapping("/equipos/{id}/editar")
    public String formEditarEquipo(@PathVariable("id") Long idEquipo, Model model) {
        model.addAttribute("usuario", comprobarAdministrador());
        try {
            model.addAttribute("equipoData", equipoService.recuperarEquipo(idEquipo));
        } catch (EquipoServiceException ex) {
            throw new EquipoNotFoundException();
        }
        return "formEditarEquipo";
    }

    @PostMapping("/equipos/{id}/editar")
    public String guardarEquipo(@PathVariable("id") Long idEquipo,
                                @ModelAttribute("equipoData") EquipoData equipoData,
                                Model model, RedirectAttributes flash) {
        model.addAttribute("usuario", comprobarAdministrador());
        try {
            equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException ex) {
            throw new EquipoNotFoundException();
        }
        equipoData.setId(idEquipo);
        try {
            equipoService.modificarEquipo(idEquipo, equipoData.getNombre());
        } catch (EquipoServiceException ex) {
            model.addAttribute("error", ex.getMessage());
            return "formEditarEquipo";
        }
        flash.addFlashAttribute("mensaje", "Equipo modificado correctamente");
        return "redirect:/equipos";
    }

    @GetMapping("/equipos/{id}/eliminar")
    public String confirmarEliminarEquipo(@PathVariable("id") Long idEquipo, Model model) {
        model.addAttribute("usuario", comprobarAdministrador());
        try {
            model.addAttribute("equipo", equipoService.recuperarEquipo(idEquipo));
        } catch (EquipoServiceException ex) {
            throw new EquipoNotFoundException();
        }
        return "confirmarEliminarEquipo";
    }

    @PostMapping("/equipos/{id}/eliminar")
    public String eliminarEquipo(@PathVariable("id") Long idEquipo,
                                 @RequestParam(defaultValue = "false") boolean confirmar,
                                 RedirectAttributes flash) {
        comprobarAdministrador();
        if (!confirmar) {
            return "redirect:/equipos";
        }
        try {
            equipoService.eliminarEquipo(idEquipo);
        } catch (EquipoServiceException ex) {
            throw new EquipoNotFoundException();
        }
        flash.addFlashAttribute("mensaje", "Equipo eliminado correctamente");
        return "redirect:/equipos";
    }

    @GetMapping("/equipos/{id}")
    public String dashboardEquipo(@PathVariable("id") Long idEquipo, Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException ex) {
            throw new EquipoNotFoundException();
        }
        List<UsuarioData> miembros = equipoService.usuariosEquipo(idEquipo);
        Map<Long, RolEquipo> rolesMiembros = new HashMap<>();
        for (UsuarioData miembro : miembros) {
            rolesMiembros.put(miembro.getId(), equipoService.obtenerRolUsuario(idEquipo, miembro.getId()));
        }
        if (!rolesMiembros.containsKey(usuario.getId())) {
            return "redirect:/equipos/" + idEquipo + "/miembros";
        }
        Map<String, Long> resumenEstados = tareaService.resumenEstadosTareasEquipo(idEquipo, usuario.getId());
        Map<String, Long> resumenPrioridades = tareaService.resumenPrioridadesTareasEquipo(idEquipo, usuario.getId());
        long totalTareas = resumenEstados.values().stream().mapToLong(Long::longValue).sum();
        model.addAttribute("usuario", usuario);
        model.addAttribute("equipo", equipo);
        model.addAttribute("miembros", miembros);
        model.addAttribute("rolesMiembros", rolesMiembros);
        model.addAttribute("resumenEstados", resumenEstados);
        model.addAttribute("resumenPrioridades", resumenPrioridades);
        model.addAttribute("totalTareas", totalTareas);
        return "dashboardEquipo";
    }

    @GetMapping("/equipos/{id}/miembros")
    public String miembrosEquipo(@PathVariable("id") Long idEquipo, Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException ex) {
            throw new EquipoNotFoundException();
        }
        List<UsuarioData> miembros = equipoService.usuariosEquipo(idEquipo);
        Map<Long, RolEquipo> rolesMiembros = new HashMap<>();
        for (UsuarioData miembro : miembros) {
            rolesMiembros.put(miembro.getId(), equipoService.obtenerRolUsuario(idEquipo, miembro.getId()));
        }
        model.addAttribute("usuario", usuario);
        model.addAttribute("equipo", equipo);
        model.addAttribute("miembros", miembros);
        model.addAttribute("rolesMiembros", rolesMiembros);
        model.addAttribute("esMiembro", rolesMiembros.containsKey(usuario.getId()));
        model.addAttribute("puedeGestionarRoles",
                rolesMiembros.get(usuario.getId()) == RolEquipo.PROPIETARIO);
        return "miembrosEquipo";
    }

    @PostMapping("/equipos/{id}/miembros/{idMiembro}/coordinador")
    public String asignarRolCoordinador(@PathVariable("id") Long idEquipo,
                                        @PathVariable("idMiembro") Long idMiembro,
                                        RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarEquipoExiste(idEquipo);
        try {
            equipoService.asignarRolCoordinador(idEquipo, usuario.getId(), idMiembro);
            flash.addFlashAttribute("mensaje", "Rol de coordinador asignado correctamente");
        } catch (EquipoServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/equipos/" + idEquipo + "/miembros";
    }

    @PostMapping("/equipos/{id}/transferir-propiedad")
    public String transferirPropiedad(@PathVariable("id") Long idEquipo,
                                      @RequestParam("idNuevoPropietario") Long idNuevoPropietario,
                                      RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarEquipoExiste(idEquipo);
        try {
            equipoService.transferirPropiedad(idEquipo, usuario.getId(), idNuevoPropietario);
            flash.addFlashAttribute("mensaje", "Propiedad del equipo transferida correctamente");
        } catch (EquipoServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/equipos/" + idEquipo + "/miembros";
    }

    @PostMapping("/equipos/{id}/miembros/{idMiembro}/eliminar")
    public String eliminarMiembro(@PathVariable("id") Long idEquipo,
                                  @PathVariable("idMiembro") Long idMiembro,
                                  RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarEquipoExiste(idEquipo);
        try {
            equipoService.eliminarMiembroDeEquipo(idEquipo, usuario.getId(), idMiembro);
            flash.addFlashAttribute("mensaje", "Miembro eliminado del equipo correctamente");
        } catch (EquipoServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/equipos/" + idEquipo + "/miembros";
    }

    private void comprobarEquipoExiste(Long idEquipo) {
        try {
            equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException ex) {
            throw new EquipoNotFoundException();
        }
    }
}
