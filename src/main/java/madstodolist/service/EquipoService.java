package madstodolist.service;

import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Equipo;
import madstodolist.model.RolEquipo;
import madstodolist.model.Usuario;
import madstodolist.repository.EquipoRepository;
import madstodolist.repository.UsuarioRepository;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class EquipoService {

    @Autowired
    EquipoRepository equipoRepository;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    private ModelMapper modelMapper;

    @Transactional
    public EquipoData crearEquipo(String nombre) {
        return crearEquipo(nombre, null, false);
    }

    @Transactional
    public EquipoData crearEquipo(String nombre, Long idUsuarioCreador) {
        if (idUsuarioCreador == null) {
            throw new EquipoServiceException("El identificador del usuario creador es obligatorio");
        }
        Usuario creador = usuarioRepository.findById(idUsuarioCreador)
                .orElseThrow(() -> new EquipoServiceException("No existe usuario con id " + idUsuarioCreador));
        return crearEquipo(nombre, creador, true);
    }

    private EquipoData crearEquipo(String nombre, Usuario creador, boolean asignarPropietario) {
        if (nombre == null || nombre.trim().isEmpty()) {
            throw new EquipoServiceException("El nombre del equipo no puede estar vacío");
        }
        Equipo equipo = new Equipo(nombre);
        if (asignarPropietario) {
            equipo.addUsuario(creador, RolEquipo.PROPIETARIO);
        }
        equipo = equipoRepository.save(equipo);
        return modelMapper.map(equipo, EquipoData.class);
    }

    @Transactional
    public EquipoData modificarEquipo(Long idEquipo, String nombre) {
        if (idEquipo == null) {
            throw new EquipoServiceException("El identificador del equipo es obligatorio");
        }
        if (nombre == null || nombre.trim().isEmpty()) {
            throw new EquipoServiceException("El nombre del equipo no puede estar vacío");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new EquipoServiceException("No existe equipo con id " + idEquipo));
        if (equipoRepository.existsByNombreAndIdNot(nombre, idEquipo)) {
            throw new EquipoServiceException("Ya existe otro equipo con ese nombre");
        }
        equipo.setNombre(nombre);
        return modelMapper.map(equipo, EquipoData.class);
    }

    @Transactional
    public void eliminarEquipo(Long idEquipo) {
        if (idEquipo == null) {
            throw new EquipoServiceException("El identificador del equipo es obligatorio");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new EquipoServiceException("No existe equipo con id " + idEquipo));
        equipoRepository.delete(equipo);
    }

    @Transactional(readOnly = true)
    public EquipoData recuperarEquipo(Long id) {
        Equipo equipo = equipoRepository.findById(id).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("No existe equipo con id " + id);
        }
        return modelMapper.map(equipo, EquipoData.class);
    }

    @Transactional(readOnly = true)
    public List<EquipoData> findAllOrdenadoPorNombre() {
        return equipoRepository.findAll().stream()
                .map(equipo -> modelMapper.map(equipo, EquipoData.class))
                .sorted(Comparator.comparing(EquipoData::getNombre))
                .collect(Collectors.toList());
    }

    @Transactional
    public void añadirUsuarioAEquipo(Long id, Long id1) {
        if (id == null || id1 == null) {
            throw new EquipoServiceException("Los identificadores del equipo y del usuario son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(id).orElse(null);
        Usuario usuario = usuarioRepository.findById(id1).orElse(null);
        if (equipo == null || usuario == null) {
            throw new EquipoServiceException("No existe equipo o usuario");
        }
        if (equipo.getUsuarios().contains(usuario)) {
            throw new EquipoServiceException("El usuario ya pertenece al equipo");
        }
        equipo.addUsuario(usuario, RolEquipo.COLABORADOR);
    }

    @Transactional
    public void eliminarUsuarioDeEquipo(Long idEquipo, Long idUsuario) {
        if (idEquipo == null || idUsuario == null) {
            throw new EquipoServiceException("Los identificadores del equipo y del usuario son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new EquipoServiceException("No existe equipo con id " + idEquipo));
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new EquipoServiceException("No existe usuario con id " + idUsuario));
        if (!equipo.getUsuarios().contains(usuario)) {
            throw new EquipoServiceException("El usuario no pertenece al equipo");
        }
        equipo.removeUsuario(usuario);
    }

    @Transactional
    public void eliminarMiembroDeEquipo(Long idEquipo, Long idUsuarioPropietario, Long idUsuarioMiembro) {
        if (idEquipo == null || idUsuarioPropietario == null || idUsuarioMiembro == null) {
            throw new EquipoServiceException("Los identificadores del equipo y de los usuarios son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new EquipoServiceException("No existe equipo con id " + idEquipo));
        Usuario propietario = usuarioRepository.findById(idUsuarioPropietario)
                .orElseThrow(() -> new EquipoServiceException("No existe usuario con id " + idUsuarioPropietario));
        Usuario miembro = usuarioRepository.findById(idUsuarioMiembro)
                .orElseThrow(() -> new EquipoServiceException("No existe usuario con id " + idUsuarioMiembro));

        if (equipo.getRolUsuario(propietario) != RolEquipo.PROPIETARIO) {
            throw new EquipoServiceException("Solo el propietario puede eliminar miembros del equipo");
        }
        RolEquipo rolMiembro = equipo.getRolUsuario(miembro);
        if (rolMiembro == null) {
            throw new EquipoServiceException("El usuario no pertenece al equipo");
        }
        if (rolMiembro == RolEquipo.PROPIETARIO) {
            throw new EquipoServiceException("El propietario no puede ser eliminado del equipo");
        }
        equipo.removeUsuario(miembro);
    }

    @Transactional(readOnly = true)
    public RolEquipo obtenerRolUsuario(Long idEquipo, Long idUsuario) {
        if (idEquipo == null || idUsuario == null) {
            throw new EquipoServiceException("Los identificadores del equipo y del usuario son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new EquipoServiceException("No existe equipo con id " + idEquipo));
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new EquipoServiceException("No existe usuario con id " + idUsuario));
        RolEquipo rol = equipo.getRolUsuario(usuario);
        if (rol == null) {
            throw new EquipoServiceException("El usuario no pertenece al equipo");
        }
        return rol;
    }

    @Transactional
    public void asignarRolCoordinador(Long idEquipo, Long idUsuarioSolicitante, Long idUsuarioMiembro) {
        if (idEquipo == null || idUsuarioSolicitante == null || idUsuarioMiembro == null) {
            throw new EquipoServiceException("Los identificadores del equipo y de los usuarios son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new EquipoServiceException("No existe equipo con id " + idEquipo));
        Usuario solicitante = usuarioRepository.findById(idUsuarioSolicitante)
                .orElseThrow(() -> new EquipoServiceException("No existe usuario con id " + idUsuarioSolicitante));
        Usuario miembro = usuarioRepository.findById(idUsuarioMiembro)
                .orElseThrow(() -> new EquipoServiceException("No existe usuario con id " + idUsuarioMiembro));

        if (equipo.getRolUsuario(solicitante) != RolEquipo.PROPIETARIO) {
            throw new EquipoServiceException("Solo el propietario puede asignar el rol de coordinador");
        }
        if (equipo.getRolUsuario(miembro) == null) {
            throw new EquipoServiceException("El usuario no pertenece al equipo");
        }
        if (equipo.getRolUsuario(miembro) == RolEquipo.PROPIETARIO) {
            throw new EquipoServiceException("El propietario no puede ser coordinador");
        }
        equipo.setRolUsuario(miembro, RolEquipo.COORDINADOR);
    }

    @Transactional
    public void transferirPropiedad(Long idEquipo, Long idUsuarioPropietario, Long idNuevoPropietario) {
        if (idEquipo == null || idUsuarioPropietario == null || idNuevoPropietario == null) {
            throw new EquipoServiceException("Los identificadores del equipo y de los usuarios son obligatorios");
        }
        Equipo equipo = equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new EquipoServiceException("No existe equipo con id " + idEquipo));
        Usuario propietario = usuarioRepository.findById(idUsuarioPropietario)
                .orElseThrow(() -> new EquipoServiceException("No existe usuario con id " + idUsuarioPropietario));
        Usuario nuevoPropietario = usuarioRepository.findById(idNuevoPropietario)
                .orElseThrow(() -> new EquipoServiceException("No existe usuario con id " + idNuevoPropietario));

        if (equipo.getRolUsuario(propietario) != RolEquipo.PROPIETARIO) {
            throw new EquipoServiceException("Solo el propietario puede transferir la propiedad");
        }
        if (equipo.getRolUsuario(nuevoPropietario) == null) {
            throw new EquipoServiceException("El nuevo propietario debe pertenecer al equipo");
        }
        if (propietario.equals(nuevoPropietario)) {
            return;
        }

        equipo.setRolUsuario(propietario, RolEquipo.COLABORADOR);
        equipo.setRolUsuario(nuevoPropietario, RolEquipo.PROPIETARIO);
    }

    @Transactional(readOnly = true)
    public List<UsuarioData> usuariosEquipo(Long id) {
        Equipo equipo = equipoRepository.findById(id).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("No existe equipo con id " + id);
        }
        // Hacemos uso de Java Stream API para mapear la lista de entidades a DTOs.
        return equipo.getUsuarios().stream()
                .map(usuario -> modelMapper.map(usuario, UsuarioData.class))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<EquipoData> equiposUsuario(Long idUsuario) {
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new EquipoServiceException("No existe usuario con id " + idUsuario);
        }
        return usuario.getEquipos().stream()
                .map(equipo -> modelMapper.map(equipo, EquipoData.class))
                .sorted(Comparator.comparing(EquipoData::getNombre))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Map<Long, RolEquipo> rolesEquiposUsuario(Long idUsuario) {
        if (idUsuario == null) {
            throw new EquipoServiceException("El identificador del usuario es obligatorio");
        }
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new EquipoServiceException("No existe usuario con id " + idUsuario));
        Map<Long, RolEquipo> rolesPorEquipo = new HashMap<>();
        for (Equipo equipo : usuario.getEquipos()) {
            RolEquipo rol = equipo.getRolUsuario(usuario);
            if (rol != null) {
                rolesPorEquipo.put(equipo.getId(), rol);
            }
        }
        return rolesPorEquipo;
    }
}
