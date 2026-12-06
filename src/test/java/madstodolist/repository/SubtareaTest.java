package madstodolist.repository;

import madstodolist.model.Subtarea;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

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
}