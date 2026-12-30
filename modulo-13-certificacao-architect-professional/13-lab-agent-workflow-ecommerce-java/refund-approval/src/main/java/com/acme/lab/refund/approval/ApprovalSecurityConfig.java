package com.acme.lab.refund.approval;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Login HTTP Basic do aprovador, sem sessão. A senha é lida da variável de ambiente e guardada só como
 * hash BCrypt em memória. CSRF desligado porque a API só aceita JSON (formulário de navegador não envia
 * application/json) e não há cookie de sessão.
 */
@Configuration
@EnableWebSecurity
public class ApprovalSecurityConfig {

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  UserDetailsService approverUsers(ApprovalProperties props, PasswordEncoder encoder) {
    if (props.password() == null || props.password().isBlank()) {
      throw new IllegalStateException(
          "ACME_APPROVAL_PASSWORD não definida: defina a variável de ambiente no PC antes de subir o módulo");
    }
    String username = props.username() == null || props.username().isBlank() ? "aprovador" : props.username();
    return new InMemoryUserDetailsManager(
        User.withUsername(username).password(encoder.encode(props.password())).roles("APPROVER").build());
  }

  @Bean
  SecurityFilterChain approvalFilterChain(HttpSecurity http) throws Exception {
    // Sem CSRF e sem sessão: a proteção contra aprovação de fora é o token assinado de uso único, a página de
    // confirmação antes do POST e o login. O POST aceita só formulário de navegador (ver ApprovalController).
    http.csrf(csrf -> csrf.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(a -> a.requestMatchers("/approvals/**").authenticated().anyRequest().denyAll())
        .httpBasic(Customizer.withDefaults());
    return http.build();
  }
}
