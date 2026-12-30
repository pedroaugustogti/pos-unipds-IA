package com.acme.lab.refund.approval;

import com.acme.lab.refund.approval.ApprovalService.Client;
import com.acme.lab.refund.approval.ApprovalService.Outcome;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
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
 * Página de decisão. GET {@code /approvals/{id}?a=&r=}: mostra o resumo e os dois botões, sem mudar estado.
 * POST {@code /approvals/{id}/approve} e {@code /approvals/{id}/reject} (só formulário, com o token de cada
 * ação): gravam a decisão. Login do aprovador em todas as rotas.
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
      @RequestParam(value = "a", required = false) String approveToken,
      @RequestParam(value = "r", required = false) String rejectToken,
      HttpServletRequest request,
      Authentication auth) {
    ApprovalService.Review review = service.review(id, approveToken, rejectToken, client(request, auth));
    if (review.request() == null) {
      return html(HttpStatus.NOT_FOUND, ApprovalPages.notFound(storeName));
    }
    return html(HttpStatus.OK, ApprovalPages.confirm(id, approveToken, rejectToken, review, storeName));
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
    return decision(service.approve(id, token, client(request, auth)));
  }

  @PostMapping(
      value = "/approvals/{id}/reject",
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  public ResponseEntity<String> reject(
      @PathVariable UUID id,
      @RequestParam(value = "t", required = false) String token,
      @RequestParam(value = "motivo", required = false) String motivo,
      HttpServletRequest request,
      Authentication auth) {
    return decision(service.reject(id, token, motivo, client(request, auth)));
  }

  private ResponseEntity<String> decision(Outcome outcome) {
    HttpStatus status =
        switch (outcome) {
          case APPROVED, REJECTED -> HttpStatus.OK;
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
        .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
        .body(body);
  }
}
