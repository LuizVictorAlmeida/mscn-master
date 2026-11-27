package br.com.mscn.componentes.config;

import br.com.mscn.componentes.model.PerfilUsuario;
import br.com.mscn.componentes.model.Usuario;
import br.com.mscn.componentes.repository.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Executado automaticamente ao subir a aplicação.
 * Garante apenas a criação dos 3 usuários padrão de demonstração, iniciando o estoque
 * completamente vazio até que o usuário importe dados ou ative o "Cenário MSCN".
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        criarSeNaoExistir("admin", "Carlos Silva (Gestor)", "admin123", PerfilUsuario.ADMIN);
        criarSeNaoExistir("operador", "Mariana Costa (Linha SMD)", "operador123", PerfilUsuario.OPERADOR);
        criarSeNaoExistir("compras", "Rafael Souza (Turn-key)", "compras123", PerfilUsuario.COMPRAS);
    }

    private void criarSeNaoExistir(String username, String nome, String senhaPura, PerfilUsuario perfil) {
        if (!usuarioRepository.existsByUsername(username)) {
            Usuario u = new Usuario();
            u.setUsername(username);
            u.setNome(nome);
            u.setSenha(passwordEncoder.encode(senhaPura));
            u.setPerfil(perfil);
            u.setAtivo(true);
            usuarioRepository.save(u);
        }
    }
}
