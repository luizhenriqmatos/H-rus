package com.horus.config;

import com.horus.identity.service.Autoridades;
import com.horus.identity.service.TentativasLogin;
import com.horus.identity.web.FiltroDeBloqueio;
import com.horus.shared.tenant.FiltroDeEmpresa;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

@Configuration
class SegurancaConfig {

    /** Rotas abertas sem login. Todo o resto exige usuário autenticado. */
    private static final String[] PUBLICAS = {
        "/entrar",
        "/cadastro",
        "/senha/**",
        "/convite",
        "/conta/email/confirmar",
        "/error",
        "/css/**",
        "/img/**",
        "/actuator/health/**"
    };

    @Bean
    SecurityFilterChain cadeia(
            HttpSecurity http,
            Clock relogio,
            AuthenticationSuccessHandler loginSucesso,
            AccessDeniedHandler acessoNegado,
            TentativasLogin tentativas)
            throws Exception {
        return http.authorizeHttpRequests(regras -> regras.requestMatchers(PUBLICAS)
                        .permitAll()
                        .requestMatchers("/entrar/codigo")
                        .hasAuthority(Autoridades.FATOR_PENDENTE)
                        .requestMatchers("/usuarios/**", "/configuracoes/**")
                        .hasRole("DONO")
                        .requestMatchers("/2fa/configurar")
                        .hasAnyAuthority(Autoridades.CONFIGURAR_2FA, "ROLE_DONO", "ROLE_OPERADOR", "ROLE_CLIENTE")
                        // Painel: só com login completo (senha + código, quando exigido)
                        .anyRequest()
                        .hasAnyRole("DONO", "OPERADOR", "CLIENTE"))
                .formLogin(form -> form.loginPage("/entrar")
                        .loginProcessingUrl("/entrar")
                        .usernameParameter("email")
                        .passwordParameter("senha")
                        .successHandler(loginSucesso)
                        .failureUrl("/entrar?erro")
                        .permitAll())
                .logout(sair -> sair.logoutUrl("/sair").logoutSuccessUrl("/entrar?saiu"))
                .exceptionHandling(erros -> erros.accessDeniedHandler(acessoNegado))
                .securityContext(contexto -> contexto.securityContextRepository(repositorioDeContexto()))
                .headers(cabecalhos -> cabecalhos
                        .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; "
                                + "style-src 'self' https://fonts.googleapis.com; "
                                + "font-src https://fonts.gstatic.com; img-src 'self' data:; "
                                + "frame-ancestors 'none'; form-action 'self'; base-uri 'self'"))
                        .referrerPolicy(ref -> ref.policy(ReferrerPolicy.SAME_ORIGIN)))
                .addFilterBefore(new FiltroDeSessaoMaxima(relogio), SecurityContextHolderFilter.class)
                .addFilterBefore(new FiltroDeBloqueio(tentativas), UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new FiltroDeEmpresa(), AnonymousAuthenticationFilter.class)
                .build();
    }

    @Bean
    SecurityContextRepository repositorioDeContexto() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    PasswordEncoder codificadorDeSenha() {
        return new BCryptPasswordEncoder(12);
    }
}
