package madstodolist.repository;

import madstodolist.model.Subtarea;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.junit.jupiter.api.Assertions;
import org.springframework.beans.factory.annotation.Autowired; 
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class SubtareaTest {

    //
    // Tests modelo Subtarea en memoria, sin la conexión con la BD
    //

    @Test
    public void crearSubtareaConTituloDescripcionYEstadoPendiente() {
        // GIVEN
        // Una tarea principal creada en memoria,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);

        // WHEN
        // se crea una subtarea asociada a esa tarea,

        Subtarea subtarea = new Subtarea(tarea, "Leer enunciado", "Leer el enunciado completo");

        // THEN
        // tiene el título, la descripción y la tarea principal indicados, y nace pendiente.

        assertThat(subtarea.getTitulo()).isEqualTo("Leer enunciado");
        assertThat(subtarea.getDescripcion()).isEqualTo("Leer el enunciado completo");
        assertThat(subtarea.getTarea()).isEqualTo(tarea);
        assertThat(subtarea.isCompletada()).isFalse();
    }

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    TareaRepository tareaRepository;

    @Autowired
    SubtareaRepository subtareaRepository;

    //
    // Tests modelo Subtarea con la conexión a la BD
    //

    @Test
    @Transactional
    public void guardarSubtareaEnBDYRecuperarlaConSusDatos() {
        // GIVEN
        // Una tarea principal guardada en la BD,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);
        tareaRepository.save(tarea);

        // WHEN
        // se guarda una subtarea asociada a esa tarea,

        Subtarea subtarea = new Subtarea(tarea, "Leer enunciado", "Leer el enunciado completo");
        subtareaRepository.save(subtarea);

        // THEN
        // la subtarea tiene ID y al recuperarla conserva todos sus datos.

        assertThat(subtarea.getId()).isNotNull();
        Subtarea recuperada = subtareaRepository.findById(subtarea.getId()).orElse(null);
        assertThat(recuperada).isNotNull();
        assertThat(recuperada.getTitulo()).isEqualTo("Leer enunciado");
        assertThat(recuperada.getDescripcion()).isEqualTo("Leer el enunciado completo");
        assertThat(recuperada.isCompletada()).isFalse();
        assertThat(recuperada.getTarea().getId()).isEqualTo(tarea.getId());
    }

    @Test
    @Transactional
    public void noSePuedeGuardarSubtareaSinTitulo() {
        // GIVEN
        // Una tarea principal guardada en la BD,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);
        tareaRepository.save(tarea);

        // WHEN
        // se intenta guardar una subtarea con título nulo,

        Subtarea subtarea = new Subtarea(tarea, null, "Sin título");

        // THEN
        // la BD rechaza la operación.

        Assertions.assertThrows(Exception.class, () -> {
            subtareaRepository.save(subtarea);
        });
    }

    @Test
    public void laListaDeSubtareasDeUnaTareaSeActualizaEnMemoriaConUnaNuevaSubtarea() {
        // GIVEN
        // Una tarea principal creada en memoria,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);

        // WHEN
        // se crean dos subtareas asociadas a esa tarea,

        Subtarea subtarea1 = new Subtarea(tarea, "Leer enunciado", null);
        Subtarea subtarea2 = new Subtarea(tarea, "Entregar práctica", "Subir el zip");

        // THEN
        // la lista de subtareas de la tarea contiene ambas, en orden y sin duplicados.

        assertThat(tarea.getSubtareas()).containsExactly(subtarea1, subtarea2);
    }

    @Test
    @Transactional
    public void recuperarSubtareasDeUnaTareaDesdeLaBD() {
        // GIVEN
        // Una tarea principal con dos subtareas guardadas en la BD,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS", "Pendiente", "Trivial", "Low", 0);
        tareaRepository.save(tarea);
        subtareaRepository.save(new Subtarea(tarea, "Leer enunciado", null));
        subtareaRepository.save(new Subtarea(tarea, "Entregar práctica", "Subir el zip"));

        // WHEN
        // se recupera la tarea de la BD,

        Tarea recuperada = tareaRepository.findById(tarea.getId()).orElse(null);

        // THEN
        // sus subtareas están asociadas.

        assertThat(recuperada).isNotNull();
        assertThat(recuperada.getSubtareas()).hasSize(2);
    }

}