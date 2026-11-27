package br.com.mscn.componentes.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Configuração do Spring Security: define criptografia de senhas (BCrypt),
 * permissões de cada rota por perfil (ADMIN, OPERADOR, COMPRAS) e tela de login.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/css/**", "/js/**", "/img/**", "/error").permitAll()
                .requestMatchers("/componentes/novo", "/componentes/salvar",
                                 "/componentes/editar/**", "/componentes/excluir/**").hasRole("ADMIN")
                .requestMatchers("/componentes/exportar").hasAnyRole("ADMIN", "COMPRAS")
                .requestMatchers("/movimentacoes", "/movimentacoes/**").hasAnyRole("ADMIN", "OPERADOR")
                .requestMatchers("/kitting", "/kitting/**").hasAnyRole("ADMIN", "OPERADOR")
                .requestMatchers("/estacao-operacao", "/estacao-operacao/**").hasAnyRole("ADMIN", "OPERADOR")
                .requestMatchers("/cenario-mscn/**").hasAnyRole("ADMIN", "OPERADOR")
                .requestMatchers("/reposicao", "/reposicao/**").hasAnyRole("ADMIN", "COMPRAS")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/", true)
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .permitAll()
            )
            .exceptionHandling(ex -> ex
                .accessDeniedPage("/acesso-negado")
            );

        return http.build();
    }
}
