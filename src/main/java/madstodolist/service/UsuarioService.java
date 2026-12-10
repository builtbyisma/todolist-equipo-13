package madstodolist.service;

import madstodolist.dto.UsuarioData;
import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import madstodolist.model.Tarea;
import madstodolist.repository.TareaRepository;
import java.util.stream.Collectors;
import madstodolist.model.Equipo;
import madstodolist.model.RolEquipo;

@Service
public class UsuarioService {

    Logger logger = LoggerFactory.getLogger(UsuarioService.class);

    public enum LoginStatus {LOGIN_OK, USER_NOT_FOUND, ERROR_PASSWORD, USER_BLOCKED}

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private ModelMapper modelMapper;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private FotoPerfilService fotoPerfilService;

    @Transactional(readOnly = true)
    public LoginStatus login(String eMail, String password) {
        Optional<Usuario> usuario = usuarioRepository.findByEmail(eMail);
        if (!usuario.isPresent()) {
            return LoginStatus.USER_NOT_FOUND;
        } else if (!usuario.get().getPassword().equals(password)) {
            return LoginStatus.ERROR_PASSWORD;
        } else if (usuario.get().isBloqueado()) {
            return LoginStatus.USER_BLOCKED;
        } else {
            return LoginStatus.LOGIN_OK;
        }
    }

    // Se añade un usuario en la aplicación.
    // El email y password del usuario deben ser distinto de null
    // El email no debe estar registrado en la base de datos
    @Transactional
    public UsuarioData registrar(UsuarioData usuario) {
        Optional<Usuario> usuarioBD = usuarioRepository.findByEmail(usuario.getEmail());
        if (usuarioBD.isPresent())
            throw new UsuarioServiceException("El usuario " + usuario.getEmail() + " ya está registrado");
        else if (usuario.getEmail() == null)
            throw new UsuarioServiceException("El usuario no tiene email");
        else if (usuario.getPassword() == null)
            throw new UsuarioServiceException("El usuario no tiene password");
        else if (usuario.isAdministrador() && existeAdministrador())
            throw new UsuarioServiceException("Ya existe un usuario administrador");
        else {
            Usuario usuarioNuevo = modelMapper.map(usuario, Usuario.class);
            try {
                usuarioNuevo = usuarioRepository.save(usuarioNuevo);
            } catch (DataIntegrityViolationException ex) {
                // Cubre otra alta de administrador entre la consulta y el INSERT.
                if (usuario.isAdministrador())
                    throw new UsuarioServiceException("Ya existe un usuario administrador");
                throw ex;
            }
            return modelMapper.map(usuarioNuevo, UsuarioData.class);
        }
    }

    @Transactional(readOnly = true)
    public boolean existeAdministrador() {
        return usuarioRepository.existsByAdministradorTrue();
    }

    @Transactional
    public UsuarioData cambiarBloqueo(Long usuarioId, boolean bloqueado) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new UsuarioServiceException("El usuario no existe"));
        usuario.setBloqueado(bloqueado);
        return modelMapper.map(usuario, UsuarioData.class);
    }

    @Transactional(readOnly = true)
    public UsuarioData findByEmail(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email).orElse(null);
        if (usuario == null) return null;
        else {
            return modelMapper.map(usuario, UsuarioData.class);
        }
    }

    @Transactional(readOnly = true)
    public List<UsuarioData> findAll() {
        List<UsuarioData> usuarios = new ArrayList<>();
        usuarioRepository.findAll().forEach(usuario ->
                usuarios.add(modelMapper.map(usuario, UsuarioData.class)));
        return usuarios;
    }

    @Transactional(readOnly = true)
    public UsuarioData findById(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (usuario == null) return null;
        else {
            return modelMapper.map(usuario, UsuarioData.class);
        }
    }

    //AM
    @Transactional(readOnly = true)
    public UsuarioData consultarPerfil(Long usuarioId) {
        UsuarioData usuario = findById(usuarioId);

        if (usuario != null) {
            usuario.setPassword(null);
        }

        return usuario;
    }
    
    @Transactional
    public UsuarioData modificarDatosUsuario(Long usuarioId,
                                            UsuarioData cambios) {

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() ->
                        new UsuarioServiceException("El usuario no existe"));
        
        if (cambios == null || cambios.getEmail() == null
                || cambios.getEmail().trim().isEmpty()) {
            throw new UsuarioServiceException("El usuario no tiene email");
        }

        Optional<Usuario> usuarioConEmail =
                usuarioRepository.findByEmail(cambios.getEmail());

        if (usuarioConEmail.isPresent() &&
                !usuarioConEmail.get().getId().equals(usuario.getId())) {
            throw new UsuarioServiceException(
                    "El usuario " + cambios.getEmail() + " ya está registrado");
        }

        usuario.setNombre(cambios.getNombre());
        usuario.setFechaNacimiento(cambios.getFechaNacimiento());
        usuario.setEmail(cambios.getEmail());

        UsuarioData resultado = modelMapper.map(usuario, UsuarioData.class);
        resultado.setPassword(null);

        return resultado;
    }

    @Transactional
    public void eliminarCuenta(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() ->
                        new UsuarioServiceException("El usuario no existe"));

        List<Equipo> equipos = new ArrayList<>(usuario.getEquipos());

        // Comprobar que no es propietario de ningún equipo
        for (Equipo equipo : equipos) {
            if (equipo.getRolUsuario(usuario) == RolEquipo.PROPIETARIO) {
                throw new UsuarioServiceException(
                        "No se puede eliminar la cuenta mientras sea propietario de un equipo");
            }
        }

        // Impedir eliminar cuentas con tareas de equipo
        boolean tieneTareasEquipo = usuario.getTareas()
                .stream()
                .anyMatch(tarea -> tarea.getEquipo() != null);

        if (tieneTareasEquipo) {
            throw new UsuarioServiceException(
                    "No se puede eliminar la cuenta mientras tenga tareas de equipo");
        }

        // Desvincular al usuario de sus equipos
        for (Equipo equipo : equipos) {
            equipo.removeUsuario(usuario);
        }

        // Recuperar únicamente las tareas personales
        List<Tarea> tareasPersonales = usuario.getTareas()
                .stream()
                .filter(tarea -> tarea.getEquipo() == null)
                .collect(Collectors.toList());

        // Eliminar las tareas personales
        tareaRepository.deleteAll(tareasPersonales);

        // Eliminar la foto de perfil
        fotoPerfilService.eliminarFoto(usuarioId);

        // Eliminar la cuenta
        usuarioRepository.delete(usuario);
    }
}
