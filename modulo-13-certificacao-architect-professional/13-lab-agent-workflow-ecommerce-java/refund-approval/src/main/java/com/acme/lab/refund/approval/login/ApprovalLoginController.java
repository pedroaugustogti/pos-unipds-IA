package com.acme.lab.refund.approval.login;

import com.acme.lab.refund.approval.ApprovalProperties;
import com.acme.lab.refund.approval.ApprovalService;
import com.acme.lab.refund.approval.login.LoginCodeService.SendOutcome;
import com.acme.lab.refund.approval.login.LoginCodeService.VerifyOutcome;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login do aprovador por código de 6 dígitos. Abrir um link de aprovação válido sem sessão cai em
 * {@code GET /login?next=...}: se o link estiver aberto e não houver código válido, o código é enviado ao e-mail
 * do aprovador e a tela já pede o código. Recarregar a página não reenvia enquanto o código valer.
 * {@code POST /login/code} é só o reenvio explícito, também exigindo link válido. {@code POST /login/verify}
 * confere o código e abre a sessão.
 */
@RestController
public class ApprovalLoginController {

  private static final String TITLE = "Entrar na aprovação";

  /** Destino depois do login: só a página de uma aprovação, sem redirecionar para outro site. */
  private static final Pattern SAFE_NEXT =
      Pattern.compile("^/approvals/[0-9a-fA-F-]{36}(\\?[A-Za-z0-9._~%=&+-]{0,2048})?$");

  /** Link de aprovação exato, como o e-mail o monta: {@code /approvals/{id}?a=...&r=...}. */
  private static final Pattern LINK =
      Pattern.compile("^/approvals/([0-9a-fA-F-]{36})\\?a=([^&]*)&r=([^&]*)$");

  private final LoginCodeService codes;
  private final ApprovalService approvals;
  private final ApprovalProperties approval;
  private final ApprovalLoginProperties loginProps;

  public ApprovalLoginController(
      LoginCodeService codes,
      ApprovalService approvals,
      ApprovalProperties approval,
      ApprovalLoginProperties loginProps) {
    this.codes = codes;
    this.approvals = approvals;
    this.approval = approval;
    this.loginProps = loginProps;
  }

  @GetMapping(value = "/login", produces = MediaType.TEXT_HTML_VALUE)
  public ResponseEntity<String> start(@RequestParam(value = "next", required = false) String next) {
    Optional<String> target = safeNext(next);
    if (target.isEmpty()) {
      return html(HttpStatus.OK, LoginPages.plain(TITLE, "Abra o link de aprovação enviado por e-mail para entrar."));
    }
    if (!linkOpen(target.get())) {
      return html(HttpStatus.NOT_FOUND, LoginPages.plain(TITLE, "Este link de aprovação não está mais disponível."));
    }
    Instant now = Instant.now();
    if (codes.hasActiveCode(now)) {
      return html(
          HttpStatus.OK,
          LoginPages.codeEntry(
              target.get(),
              "Já enviamos um código para o e-mail do aprovador. Ele vale por "
                  + loginProps.codeTtl().toMinutes()
                  + " minutos. Se não chegou, peça um novo abaixo."));
    }
    return sendAndShow(target.get(), now);
  }

  @PostMapping(
      value = "/login/code",
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  public ResponseEntity<String> resendCode(@RequestParam(value = "next", required = false) String next) {
    Optional<String> target = safeNext(next);
    if (target.isEmpty() || !linkOpen(target.get())) {
      return html(HttpStatus.NOT_FOUND, LoginPages.plain(TITLE, "Este link de aprovação não está mais disponível."));
    }
    return sendAndShow(target.get(), Instant.now());
  }

  @PostMapping(
      value = "/login/verify",
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  public ResponseEntity<String> verify(
      @RequestParam(value = "code", required = false) String code,
      @RequestParam(value = "next", required = false) String next,
      HttpServletRequest request,
      HttpServletResponse response) {
    Optional<String> target = safeNext(next);
    VerifyOutcome outcome = codes.verify(code == null ? null : code.trim(), Instant.now());
    return switch (outcome) {
      case OK -> {
        if (target.isEmpty()) {
          yield html(
              HttpStatus.OK,
              LoginPages.plain("Login confirmado", "Abra a página de aprovação pelo link do e-mail de aprovação."));
        }
        openSession(request, response);
        yield redirect(target.get());
      }
      case LOCKED ->
          html(
              HttpStatus.FORBIDDEN,
              LoginPages.plain(
                  TITLE, "Código bloqueado por excesso de erros. Abra o link de aprovação de novo para receber outro."));
      case INVALID ->
          html(
              HttpStatus.UNAUTHORIZED,
              LoginPages.codeEntry(target.orElse(null), "Código inválido ou expirado."));
    };
  }

  private ResponseEntity<String> sendAndShow(String target, Instant now) {
    try {
      return switch (codes.sendCode(now)) {
        case SENT ->
            html(
                HttpStatus.OK,
                LoginPages.codeEntry(
                    target,
                    "Código enviado para o e-mail do aprovador. Ele vale por "
                        + loginProps.codeTtl().toMinutes()
                        + " minutos."));
        case THROTTLED ->
            html(
                HttpStatus.TOO_MANY_REQUESTS,
                LoginPages.plain(TITLE, "Muitos códigos pedidos. Aguarde alguns minutos e atualize esta página."));
        case FAILED ->
            html(
                HttpStatus.SERVICE_UNAVAILABLE,
                LoginPages.plain(TITLE, "Não foi possível enviar o código agora. Atualize esta página para tentar de novo."));
      };
    } catch (IllegalStateException e) {
      // Sem e-mail de login configurado (ACME_APPROVAL_LOGIN_EMAIL): página de erro, não 500.
      return html(
          HttpStatus.SERVICE_UNAVAILABLE,
          LoginPages.plain(TITLE, "Login indisponível: o e-mail do aprovador não está configurado no servidor."));
    }
  }

  /** O link do destino ainda está aberto (token válido, não usado, solicitação pendente). Só leitura. */
  private boolean linkOpen(String target) {
    Matcher m = LINK.matcher(target);
    if (!m.matches()) {
      return false;
    }
    return approvals.linkOpen(UUID.fromString(m.group(1)), m.group(2), m.group(3));
  }

  /** Abre a sessão do aprovador. Troca o id da sessão para não reaproveitar um cookie anterior. */
  private void openSession(HttpServletRequest request, HttpServletResponse response) {
    if (request.getSession(false) != null) {
      request.changeSessionId();
    }
    request.getSession(true);
    String name = approval.username() == null || approval.username().isBlank() ? "aprovador" : approval.username();
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(
            name, null, AuthorityUtils.createAuthorityList("ROLE_APPROVER")));
    new HttpSessionSecurityContextRepository().saveContext(context, request, response);
  }

  /** Só aceita {@code /approvals/{uuid}} com token na query. Qualquer outra coisa é descartada. */
  static Optional<String> safeNext(String next) {
    if (next == null || next.isBlank()) {
      return Optional.empty();
    }
    String decoded = next.trim();
    return SAFE_NEXT.matcher(decoded).matches() ? Optional.of(decoded) : Optional.empty();
  }

  private static ResponseEntity<String> redirect(String location) {
    return ResponseEntity.status(HttpStatus.SEE_OTHER).header("Location", location).build();
  }

  private static ResponseEntity<String> html(HttpStatus status, String body) {
    return ResponseEntity.status(status)
        .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
        .body(body);
  }
}
