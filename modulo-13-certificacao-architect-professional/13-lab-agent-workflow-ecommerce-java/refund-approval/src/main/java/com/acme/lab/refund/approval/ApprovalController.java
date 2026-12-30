package com.acme.lab.refund.approval;

import com.acme.lab.refund.approval.ApprovalService.Client;
import com.acme.lab.refund.approval.ApprovalService.Outcome;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Página de aprovação. GET {@code /approvals/{id}?t=}: confirmação com o resumo, sem mudar estado. POST
 * {@code /approvals/{id}/approve} (só formulário): aprova. Login do aprovador em todas as rotas.
 */
@RestController
public class ApprovalController {

  private final ApprovalService service;
  private final String storeName;

  public ApprovalController(
      ApprovalService service, @Value("${acme.refund-approval.store-name:Acme Commerce}") String storeName) {
    this.service = service;
    this.storeName = storeName;
  }

  @GetMapping(value = "/approvals/{id}", produces = MediaType.TEXT_HTML_VALUE)
  public ResponseEntity<String> review(
      @PathVariable UUID id,
      @RequestParam(value = "t", required = false) String token,
      HttpServletRequest request,
      Authentication auth) {
    ApprovalService.Review review = service.review(id, token, client(request, auth));
    return switch (review.outcome()) {
      case OK, PAYMENT_NOT_CAPTURED -> html(HttpStatus.OK, ApprovalPages.confirm(id, token, review, storeName));
      case INVALID -> html(HttpStatus.NOT_FOUND, ApprovalPages.notFound(storeName));
      default -> html(HttpStatus.CONFLICT, ApprovalPages.result(review.outcome(), storeName));
    };
  }

  @PostMapping(
      value = "/approvals/{id}/approve",
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  public ResponseEntity<String> approve(
      @PathVariable UUID id,
      @RequestParam(value = "t", required = false) String token,
      HttpServletRequest request,
      Authentication auth) {
    Outcome outcome = service.approve(id, token, client(request, auth));
    HttpStatus status =
        switch (outcome) {
          case APPROVED -> HttpStatus.OK;
          case INVALID -> HttpStatus.NOT_FOUND;
          default -> HttpStatus.CONFLICT;
        };
    return html(status, ApprovalPages.result(outcome, storeName));
  }

  private static Client client(HttpServletRequest request, Authentication auth) {
    String forwarded = request.getHeader("CF-Connecting-IP");
    if (forwarded == null || forwarded.isBlank()) {
      forwarded = request.getHeader("X-Forwarded-For");
    }
    return new Client(
        auth == null ? "anonimo" : auth.getName(),
        request.getRemoteAddr(),
        forwarded,
        request.getHeader(HttpHeaders.USER_AGENT));
  }

  private static ResponseEntity<String> html(HttpStatus status, String body) {
    return ResponseEntity.status(status)
        .contentType(new MediaType("text", "html", java.nio.charset.StandardCharsets.UTF_8))
        .body(body);
  }
}
