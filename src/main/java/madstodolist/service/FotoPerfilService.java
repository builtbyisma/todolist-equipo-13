package madstodolist.service;

import madstodolist.model.FotoPerfil;
import madstodolist.model.Usuario;
import madstodolist.repository.FotoPerfilRepository;
import madstodolist.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FotoPerfilService {

    @Autowired
    private FotoPerfilRepository fotoPerfilRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;

    @Transactional
    public void guardarFoto(Long usuarioId, byte[] contenido) {
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        fotoPerfilRepository.save(new FotoPerfil(usuario, contenido));
    }
}
