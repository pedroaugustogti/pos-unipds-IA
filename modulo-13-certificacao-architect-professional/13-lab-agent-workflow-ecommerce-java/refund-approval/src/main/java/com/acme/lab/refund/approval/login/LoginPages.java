package com.acme.lab.refund.approval.login;

import org.springframework.web.util.HtmlUtils;

/** Páginas do login por código. Todo valor vindo da requisição é escapado. */
final class LoginPages {

  private LoginPages() {}

  /** Primeiro passo: pedir o código ao e-mail do aprovador. */
  static String start(String next, String message) {
    return page(
        "Entrar na aprovação",
        (message == null ? "" : notice(message))
            + "<p>Enviaremos um código de 6 dígitos para o e-mail do aprovador.</p>"
            + "<form method=\"post\" action=\"/login/code\">"
            + hiddenNext(next)
            + "<button type=\"submit\">Enviar código</button></form>");
  }

  /** Segundo passo: digitar o código recebido. */
  static String codeEntry(String next, String message) {
    return page(
        "Digite o código",
        (message == null ? "" : notice(message))
            + "<form method=\"post\" action=\"/login/verify\">"
            + hiddenNext(next)
            + "<label>Código de 6 dígitos <input name=\"code\" inputmode=\"numeric\" pattern=\"[0-9]{6}\""
            + " maxlength=\"6\" autocomplete=\"one-time-code\" required autofocus></label>"
            + "<button type=\"submit\">Entrar</button></form>"
            + "<form method=\"post\" action=\"/login/code\">"
            + hiddenNext(next)
            + "<button type=\"submit\">Enviar um novo código</button></form>");
  }

  /** Mensagem simples, sem formulário (por exemplo, acesso sem link de aprovação). */
  static String notice(String message) {
    return "<p class=\"notice\">" + esc(message) + "</p>";
  }

  static String plain(String title, String message) {
    return page(title, notice(message));
  }

  private static String hiddenNext(String next) {
    if (next == null || next.isBlank()) {
      return "";
    }
    return "<input type=\"hidden\" name=\"next\" value=\"" + esc(next) + "\">";
  }

  private static String page(String title, String body) {
    return "<!DOCTYPE html><html lang=\"pt-BR\"><head><meta charset=\"utf-8\">"
        + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
        + "<title>"
        + esc(title)
        + "</title></head><body style=\"font-family:system-ui,sans-serif;max-width:420px;margin:40px auto;"
        + "padding:0 16px\"><h1 style=\"font-size:20px\">"
        + esc(title)
        + "</h1>"
        + body
        + "</body></html>";
  }

  private static String esc(String value) {
    return HtmlUtils.htmlEscape(value == null ? "" : value);
  }
}
