package com.acme.lab.refund.approval.login;

import com.acme.lab.refund.approval.ApprovalProperties;
import com.acme.lab.refund.approval.login.LoginCodeService.SendOutcome;
import com.acme.lab.refund.approval.login.LoginCodeService.VerifyOutcome;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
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
 * Login do aprovador por código de 6 dígitos enviado ao e-mail configurado. GET {@code /login} mostra o pedido
 * de código; POST {@code /login/code} envia; POST {@code /login/verify} confere e abre a sessão. O link de
 * aprovação ({@code /approvals/{id}?a=&r=}) continua obrigatório: o login só libera a página.
 */
@RestController
public class ApprovalLoginController {

  /** Destino depois do login: só a página de uma aprovação, sem redirecionar para outro site. */
  private static final Pattern SAFE_NEXT =
      Pattern.compile("^/approvals/[0-9a-fA-F-]{36}(\\?[A-Za-z0-9._~%=&+-]{0,512})?$");

  private final LoginCodeService codes;
  private final ApprovalProperties approval;
  private final ApprovalLoginProperties loginProps;

  public ApprovalLoginController(
      LoginCodeService codes, ApprovalProperties approval, ApprovalLoginProperties loginProps) {
    this.codes = codes;
    this.approval = approval;
    this.loginProps = loginProps;
  }

  @GetMapping(value = "/login", produces = MediaType.TEXT_HTML_VALUE)
  public ResponseEntity<String> start(@RequestParam(value = "next", required = false) String next) {
    return html(HttpStatus.OK, LoginPages.start(safeNext(next).orElse(null), null));
  }

  @PostMapping(
      value = "/login/code",
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  public ResponseEntity<String> sendCode(
      @RequestParam(value = "next", required = false) String next) {
    String target = safeNext(next).orElse(null);
    SendOutcome outcome = codes.sendCode(Instant.now());
    return switch (outcome) {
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
              LoginPages.start(target, "Muitos códigos pedidos. Aguarde alguns minutos e tente de novo."));
      case FAILED ->
          html(
              HttpStatus.SERVICE_UNAVAILABLE,
              LoginPages.start(target, "Não foi possível enviar o código agora. Tente de novo."));
    };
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
              LoginPages.plain(
                  "Login confirmado",
                  "Abra a página de aprovação pelo link do e-mail de aprovação."));
        }
        openSession(request, response);
        yield redirect(target.get());
      }
      case LOCKED ->
          html(
              HttpStatus.FORBIDDEN,
              LoginPages.start(
                  target.orElse(null), "Código bloqueado por excesso de erros. Peça um novo código."));
      case INVALID ->
          html(
              HttpStatus.UNAUTHORIZED,
              LoginPages.codeEntry(target.orElse(null), "Código inválido ou expirado."));
    };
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
