package madstodolist.service;

import madstodolist.dto.EquipoData;
import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.time.LocalDate;

@Service
// Se ejecuta solo si el perfil activo es 'dev'
@Profile("dev")
public class InitDbService {

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private EquipoService equipoService;
    @Autowired
    private TareaService tareaService;

    // Se ejecuta tras crear el contexto de la aplicación
    // para inicializar la base de datos
    @PostConstruct
    public void initDatabase() {
        Usuario usuario = new Usuario("user@ua");
        usuario.setNombre("Usuario Ejemplo");
        usuario.setPassword("123");
        usuarioRepository.save(usuario);

        Usuario ana = new Usuario("ana@ua");
        ana.setNombre("Ana García");
        ana.setPassword("123");
        usuarioRepository.save(ana);

        Usuario carlos = new Usuario("carlos@ua");
        carlos.setNombre("Carlos Ruiz");
        carlos.setPassword("123");
        usuarioRepository.save(carlos);

        Usuario laura = new Usuario("laura@ua");
        laura.setNombre("Laura Martín");
        laura.setPassword("123");
        usuarioRepository.save(laura);

        LocalDate hoy = LocalDate.now();

        // Tareas personales del usuario de pruebas
        tareaService.nuevaTareaUsuario(usuario.getId(), "Lavar coche", "Pendiente", "Trivial", "Low", 60, hoy.plusDays(2));
        tareaService.nuevaTareaUsuario(usuario.getId(), "Renovar DNI", "Pendiente", "Baja", "Medium", 45, hoy.plusDays(5));
        tareaService.nuevaTareaUsuario(usuario.getId(), "Preparar presentación MADS", "En progreso", "Moderada", "High", 90, hoy.plusDays(1));
        tareaService.nuevaTareaUsuario(usuario.getId(), "Comprar billetes de tren", "Completada", "Trivial", "Low", 15, hoy.minusDays(1));
        tareaService.nuevaTareaUsuario(usuario.getId(), "Revisar apuntes de Spring", "En progreso", "Alta", "High", 120, hoy.plusDays(3));
        tareaService.nuevaTareaUsuario(usuario.getId(), "Cancelar suscripción antigua", "Cancelada", "Trivial", "Low", 10, null);

        // Equipo 1: user@ua es PROPIETARIO
        EquipoData equipoBackend = equipoService.crearEquipo("Equipo Backend", usuario.getId());
        equipoService.añadirUsuarioAEquipo(equipoBackend.getId(), ana.getId());
        equipoService.asignarRolCoordinador(equipoBackend.getId(), usuario.getId(), ana.getId());
        equipoService.añadirUsuarioAEquipo(equipoBackend.getId(), carlos.getId());

        tareaService.nuevaTareaEquipo(equipoBackend.getId(), usuario.getId(),
                "Diseñar endpoints de tareas", "En progreso", "Alta", "High", 90, usuario.getId(), hoy.plusDays(2));
        tareaService.nuevaTareaEquipo(equipoBackend.getId(), usuario.getId(),
                "Optimizar consultas JPA", "Pendiente", "Moderada", "Medium", 60, usuario.getId(), hoy.plusDays(4));
        tareaService.nuevaTareaEquipo(equipoBackend.getId(), usuario.getId(),
                "Configurar migraciones SQL", "Completada", "Alta", "High", 45, ana.getId(), hoy.minusDays(1));
        tareaService.nuevaTareaEquipo(equipoBackend.getId(), usuario.getId(),
                "Añadir tests de integración", "Pendiente", "Moderada", "Medium", 75, carlos.getId(), hoy.plusDays(6));
        tareaService.nuevaTareaEquipo(equipoBackend.getId(), usuario.getId(),
                "Documentar API REST", "Pendiente", "Baja", "Low", 30, null, hoy.plusDays(7));

        // Equipo 2: user@ua es COORDINADOR
        EquipoData equipoFrontend = equipoService.crearEquipo("Equipo Frontend", ana.getId());
        equipoService.añadirUsuarioAEquipo(equipoFrontend.getId(), usuario.getId());
        equipoService.asignarRolCoordinador(equipoFrontend.getId(), ana.getId(), usuario.getId());
        equipoService.añadirUsuarioAEquipo(equipoFrontend.getId(), laura.getId());

        tareaService.nuevaTareaEquipo(equipoFrontend.getId(), ana.getId(),
                "Maquetar sección de tareas de equipo", "En progreso", "Moderada", "High", 60, usuario.getId(), hoy.plusDays(1));
        tareaService.nuevaTareaEquipo(equipoFrontend.getId(), ana.getId(),
                "Ajustar estilos en modo oscuro", "Pendiente", "Baja", "Medium", 40, usuario.getId(), hoy.plusDays(3));
        tareaService.nuevaTareaEquipo(equipoFrontend.getId(), ana.getId(),
                "Mejorar accesibilidad de formularios", "En progreso", "Moderada", "Medium", 50, laura.getId(), hoy.plusDays(5));
        tareaService.nuevaTareaEquipo(equipoFrontend.getId(), ana.getId(),
                "Revisar diseño responsive en móvil", "Pendiente", "Baja", "Low", 35, null, hoy.plusDays(8));

        // Equipo 3: user@ua es COLABORADOR
        EquipoData equipoDevOps = equipoService.crearEquipo("Equipo DevOps", carlos.getId());
        equipoService.añadirUsuarioAEquipo(equipoDevOps.getId(), usuario.getId());
        equipoService.añadirUsuarioAEquipo(equipoDevOps.getId(), laura.getId());

        tareaService.nuevaTareaEquipo(equipoDevOps.getId(), carlos.getId(),
                "Preparar script de despliegue", "Pendiente", "Alta", "Critical", 90, usuario.getId(), hoy.plusDays(2));
        tareaService.nuevaTareaEquipo(equipoDevOps.getId(), carlos.getId(),
                "Configurar pipeline CI en GitHub Actions", "Completada", "Alta", "High", 60, carlos.getId(), hoy.minusDays(2));
        tareaService.nuevaTareaEquipo(equipoDevOps.getId(), carlos.getId(),
                "Monitorizar logs de producción", "En progreso", "Moderada", "Medium", 45, laura.getId(), hoy.plusDays(4));
        tareaService.nuevaTareaEquipo(equipoDevOps.getId(), carlos.getId(),
                "Revisar copias de seguridad", "Pendiente", "Baja", "Low", 25, null, hoy.plusDays(9));
    }

}
