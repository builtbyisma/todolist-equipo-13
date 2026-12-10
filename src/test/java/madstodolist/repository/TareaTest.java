package madstodolist.repository;


import madstodolist.model.Equipo;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaTest {

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    TareaRepository tareaRepository;

    @Autowired
    EquipoRepository equipoRepository;

    //
    // Tests modelo Tarea en memoria, sin la conexión con la BD
    //

    @Test
    public void comprobarEstadosValidosYOrdenDelTablero() {
        assertThat(Tarea.ESTADOS_TABLERO)
                .containsExactly("Pendiente", "En progreso", "Completada", "Cancelada");

        assertThat(Tarea.esEstadoValido("Pendiente")).isTrue();
        assertThat(Tarea.esEstadoValido("En progreso")).isTrue();
        assertThat(Tarea.esEstadoValido("Completada")).isTrue();
        assertThat(Tarea.esEstadoValido("Cancelada")).isTrue();

        assertThat(Tarea.esEstadoValido("En revisión")).isFalse();
        assertThat(Tarea.esEstadoValido("")).isFalse();
        assertThat(Tarea.esEstadoValido("   ")).isFalse();
        assertThat(Tarea.esEstadoValido(null)).isFalse();
    }

    @Test
    public void crearTarea() {
        // GIVEN
        // Un usuario nuevo creado en memoria, sin conexión con la BD,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");

        // WHEN
        // se crea una nueva tarea con ese usuario,

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);

        // THEN
        // el título y el usuario de la tarea son los correctos.

        assertThat(tarea.getTitulo()).isEqualTo("Práctica 1 de MADS");
        assertThat(tarea.getUsuario()).isEqualTo(usuario);
    }

    @Test
    public void laListaDeTareasDeUnUsuarioSeActualizaEnMemoriaConUnaNuevaTarea() {
        // GIVEN
        // Un usuario nuevo creado en memoria, sin conexión con la BD,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");

        // WHEN
        // se crea una tarea de ese usuario,

        Set<Tarea> tareas = usuario.getTareas();
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Prioridad", 0);

        // THEN
        // la tarea creada se ha añadido a la lista de tareas del usuario.

        assertThat(usuario.getTareas()).contains(tarea);
        assertThat(tareas).contains(tarea);
    }

    @Test
    public void comprobarIgualdadTareasSinId() {
        // GIVEN
        // Creadas tres tareas sin identificador, y dos de ellas con
        // la misma descripción

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea1 = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);
        Tarea tarea2 = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);
        Tarea tarea3 = new Tarea(usuario, "Pagar el alquiler", "Completada", "Trivial", "Low", 0);

        // THEN
        // son iguales (Equal) las tareas que tienen la misma descripción.

        assertThat(tarea1).isEqualTo(tarea2);
        assertThat(tarea1).isNotEqualTo(tarea3);
    }

    @Test
    public void comprobarIgualdadTareasConId() {
        // GIVEN
        // Creadas tres tareas con distintas descripciones y dos de ellas
        // con el mismo identificador,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea1 = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);
        Tarea tarea2 = new Tarea(usuario, "Lavar la ropa", "Pendiente", "Trivial", "Low", 0);
        Tarea tarea3 = new Tarea(usuario, "Pagar el alquiler", "Pendiente", "Trivial", "Low", 0);
        tarea1.setId(1L);
        tarea2.setId(2L);
        tarea3.setId(1L);

        // THEN
        // son iguales (Equal) las tareas que tienen el mismo identificador.

        assertThat(tarea1).isEqualTo(tarea3);
        assertThat(tarea1).isNotEqualTo(tarea2);
    }

    //
    // Tests TareaRepository.
    // El código que trabaja con repositorios debe
    // estar en un entorno transactional, para que todas las peticiones
    // estén en la misma conexión a la base de datos, las entidades estén
    // conectadas y sea posible acceder a colecciones LAZY.
    //

    @Test
    @Transactional
    public void guardarTareaEnBaseDatos() {
        // GIVEN
        // Un usuario en la base de datos.

        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);

        // WHEN
        // salvamos la tarea en la BD,

        tareaRepository.save(tarea);

        // THEN
        // se actualiza el id de la tarea,

        assertThat(tarea.getId()).isNotNull();

        // y con ese identificador se recupera de la base de datos la tarea
        // con los valores correctos de las propiedades y la relación con
        // el usuario actualizado también correctamente (la relación entre tarea
        // y usuario es EAGER).

        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getTitulo()).isEqualTo(tarea.getTitulo());
        assertThat(tareaBD.getEstado()).isEqualTo(tarea.getEstado());
        assertThat(tareaBD.getUsuario()).isEqualTo(usuario);
    }

    @Test
    @Transactional
    public void salvarTareaEnBaseDatosConUsuarioNoBDLanzaExcepcion() {
        // GIVEN
        // Un usuario nuevo que no está en la BD
        // y una tarea asociada a ese usuario,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);

        // WHEN // THEN
        // se lanza una excepción al intentar salvar la tarea en la BD

        Assertions.assertThrows(Exception.class, () -> {
            tareaRepository.save(tarea);
        });
    }

    @Test
    @Transactional
    public void unUsuarioTieneUnaListaDeTareas() {
        // GIVEN
        // Un usuario con 2 tareas en la base de datos
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Long usuarioId = usuario.getId();

        Tarea tarea1 = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);
        Tarea tarea2 = new Tarea(usuario, "Renovar el DNI", "Pendiente", "Trivial", "Low", 0);
        tareaRepository.save(tarea1);
        tareaRepository.save(tarea2);

        // WHEN
        // recuperamos el ususario de la base de datos,

        Usuario usuarioRecuperado = usuarioRepository.findById(usuarioId).orElse(null);

        // THEN
        // su lista de tareas también se recupera, porque se ha
        // definido la relación de usuario y tareas como EAGER.

        assertThat(usuarioRecuperado.getTareas()).hasSize(2);
    }

    @Test
    @Transactional
    public void añadirUnaTareaAUnUsuarioEnBD() {
        // GIVEN
        // Un usuario en la base de datos
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Long usuarioId = usuario.getId();

        // WHEN
        // Creamos una nueva tarea con el usuario recuperado de la BD
        // y la salvamos,

        Usuario usuarioBD = usuarioRepository.findById(usuarioId).orElse(null);
        Tarea tarea = new Tarea(usuarioBD, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);
        tareaRepository.save(tarea);
        Long tareaId = tarea.getId();

        // THEN
        // la tarea queda guardada en la BD asociada al usuario

        Tarea tareaBD = tareaRepository.findById(tareaId).orElse(null);
        assertThat(tareaBD).isEqualTo(tarea);
        assertThat(tarea.getUsuario()).isEqualTo(usuarioBD);

        // y si recuperamos el usuario se obtiene la nueva tarea
        usuarioBD = usuarioRepository.findById(usuarioId).orElse(null);
        assertThat(usuarioBD.getTareas()).contains(tareaBD);
    }


    @Test
    @Transactional
    public void cambioEnLaEntidadEnTransactionalModificaLaBD() {
        // GIVEN
        // Un usuario y una tarea en la base de datos
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);
        tareaRepository.save(tarea);

        // Recuperamos la tarea
        Long tareaId = tarea.getId();
        tarea = tareaRepository.findById(tareaId).orElse(null);

        // WHEN
        // modificamos la descripción de la tarea

        tarea.setTitulo("Esto es una prueba");
        tarea.setEstado("Completada");

        // THEN
        // la descripción queda actualizada en la BD.

        Tarea tareaBD = tareaRepository.findById(tareaId).orElse(null);
        assertThat(tareaBD.getTitulo()).isEqualTo(tarea.getTitulo());
        assertThat(tareaBD.getEstado()).isEqualTo(tarea.getEstado());
    }

    @Test
    @Transactional
    public void encontrarTareasDeEquipoAsignadasAUsuarioEnRepositorio() {
        // GIVEN: dos usuarios, dos equipos y tareas personales, de equipo asignadas, sin asignar y ajenas
        Usuario usuario = new Usuario("usuario@ua");
        Usuario otroUsuario = new Usuario("otro@ua");
        usuarioRepository.save(usuario);
        usuarioRepository.save(otroUsuario);

        Equipo equipoA = new Equipo("Equipo A");
        Equipo equipoB = new Equipo("Equipo B");
        equipoRepository.save(equipoA);
        equipoRepository.save(equipoB);
        equipoA.addUsuario(usuario);
        equipoA.addUsuario(otroUsuario);
        equipoB.addUsuario(usuario);

        Tarea tareaPersonal = new Tarea(usuario, "Tarea personal", "Pendiente", "Trivial", "Low", 10);
        Tarea tareaEquipoAAsignada = new Tarea(usuario, equipoA, "Tarea Equipo A", "En progreso", "Moderada", "High", 30);
        Tarea tareaEquipoBAsignada = new Tarea(usuario, equipoB, "Tarea Equipo B", "Pendiente", "Baja", "Medium", 20);
        Tarea tareaEquipoSinAsignar = new Tarea(null, equipoA, "Tarea sin asignar", "Pendiente", "Trivial", "Low", 15);
        Tarea tareaEquipoOtro = new Tarea(otroUsuario, equipoA, "Tarea de otro", "Pendiente", "Alta", "High", 45);

        tareaRepository.save(tareaPersonal);
        tareaRepository.save(tareaEquipoAAsignada);
        tareaRepository.save(tareaEquipoBAsignada);
        tareaRepository.save(tareaEquipoSinAsignar);
        tareaRepository.save(tareaEquipoOtro);

        // WHEN: consultamos en el repositorio las tareas de equipo asignadas al usuario
        List<Tarea> tareasAsignadas = tareaRepository.findByUsuario_IdAndEquipoIsNotNull(usuario.getId());

        // THEN: solo se devuelven las tareas de equipo asignadas al usuario actual
        assertThat(tareasAsignadas)
                .containsExactlyInAnyOrder(tareaEquipoAAsignada, tareaEquipoBAsignada);
    }

    @Test
    @Transactional
    public void guardarYRecuperarTareaConYSinDescripcionEnBD() {
        // GIVEN: un usuario persistido y dos tareas, una con descripción y otra sin descripción
        Usuario usuario = new Usuario("desc@ua");
        usuarioRepository.save(usuario);

        Tarea conDescripcion = new Tarea(usuario, "Preparar memoria", "Pendiente", "Moderada", "High", 60);
        conDescripcion.setDescripcion("Incluir capturas de pantalla, diagrama de arquitectura y conclusiones.");
        Tarea sinDescripcion = new Tarea(usuario, "Comprar café", "Pendiente", "Trivial", "Low", 10);

        // WHEN: las guardamos y recuperamos de la BD
        tareaRepository.save(conDescripcion);
        tareaRepository.save(sinDescripcion);

        Tarea conDescBD = tareaRepository.findById(conDescripcion.getId()).orElse(null);
        Tarea sinDescBD = tareaRepository.findById(sinDescripcion.getId()).orElse(null);

        // THEN: la descripción se persiste asociada a su tarea y puede omitirse sin error
        assertThat(conDescBD).isNotNull();
        assertThat(conDescBD.getTitulo()).isEqualTo("Preparar memoria");
        assertThat(conDescBD.getDescripcion())
                .isEqualTo("Incluir capturas de pantalla, diagrama de arquitectura y conclusiones.");

        assertThat(sinDescBD).isNotNull();
        assertThat(sinDescBD.getTitulo()).isEqualTo("Comprar café");
        assertThat(sinDescBD.getDescripcion()).isNull();
    }
}
