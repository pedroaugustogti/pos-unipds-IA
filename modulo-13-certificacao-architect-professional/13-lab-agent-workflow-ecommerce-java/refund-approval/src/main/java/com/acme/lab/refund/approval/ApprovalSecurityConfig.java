package com.acme.lab.refund.approval;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

/**
 * Acesso à página de aprovação por sessão aberta com o código de 6 dígitos enviado ao e-mail do aprovador
 * (ver {@code login.ApprovalLoginController}). Sem usuário e senha: a sessão só é criada depois do código
 * certo. Quem não tem sessão é mandado para {@code /login}, com o destino original em {@code next}.
 *
 * <p>CSRF desligado: os POSTs de decisão aceitam só formulário (ver ApprovalController), o token de cada ação
 * é de uso único e a sessão é de cookie, sem CORS.
 */
@Configuration
@EnableWebSecurity
public class ApprovalSecurityConfig {

  @Bean
  SecurityFilterChain approvalFilterChain(HttpSecurity http) throws Exception {
    http.csrf(csrf -> csrf.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
        .securityContext(sc -> sc.securityContextRepository(new HttpSessionSecurityContextRepository()))
        .authorizeHttpRequests(
            a ->
                a.dispatcherTypeMatchers(DispatcherType.ERROR)
                    .permitAll()
                    .requestMatchers("/login", "/login/**")
                    .permitAll()
                    .requestMatchers("/approvals/**")
                    .authenticated()
                    .anyRequest()
                    .denyAll())
        .exceptionHandling(e -> e.authenticationEntryPoint(ApprovalSecurityConfig::redirectToLogin));
    return http.build();
  }

  private static void redirectToLogin(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
      throws IOException {
    String target = request.getRequestURI();
    if (request.getQueryString() != null) {
      target = target + "?" + request.getQueryString();
    }
    response.sendRedirect(
        request.getContextPath() + "/login?next=" + URLEncoder.encode(target, StandardCharsets.UTF_8));
  }
}
