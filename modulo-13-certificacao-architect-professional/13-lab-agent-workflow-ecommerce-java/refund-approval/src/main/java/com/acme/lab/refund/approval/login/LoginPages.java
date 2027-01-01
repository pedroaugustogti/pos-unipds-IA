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

  /**
   * Layout responsivo: coluna única que acompanha a largura do celular, alvos de toque de 48px e campo do código
   * com fonte grande (16px ou mais evita o zoom automático do iOS). Só apresentação; os campos e a ação não mudam.
   */
  private static String page(String title, String body) {
    return "<!DOCTYPE html><html lang=\"pt-BR\"><head><meta charset=\"utf-8\">"
        + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
        + "<title>"
        + esc(title)
        + "</title><style>"
        + "*{box-sizing:border-box}"
        + "body{margin:0;padding:16px;background:#f3f4f6;color:#111827;"
        + "font-family:system-ui,-apple-system,Segoe UI,Roboto,Helvetica,Arial,sans-serif;"
        + "font-size:16px;line-height:1.5;-webkit-text-size-adjust:100%}"
        + ".card{max-width:480px;margin:24px auto;background:#fff;border:1px solid #e5e7eb;border-radius:8px;"
        + "padding:24px 20px}"
        + "h1{font-size:22px;line-height:1.25;margin:0 0 12px;color:#9f1239;overflow-wrap:anywhere}"
        + "p{margin:0 0 16px;color:#374151;overflow-wrap:anywhere}"
        + ".notice{background:#fff1f2;border:1px solid #fecdd3;color:#9f1239;border-radius:6px;padding:12px}"
        + "form{margin:0 0 12px}"
        + "label{display:block;font-size:15px;color:#374151;margin-bottom:16px}"
        + "input[name=code]{display:block;width:100%;margin-top:8px;padding:14px;font-size:24px;"
        + "letter-spacing:.3em;text-align:center;border:1px solid #9ca3af;border-radius:6px;background:#fff}"
        + "button{display:block;width:100%;min-height:48px;padding:12px 16px;border:0;border-radius:6px;"
        + "background:#9f1239;color:#fff;font:inherit;font-weight:600;cursor:pointer}"
        + "button:focus-visible,input:focus-visible{outline:3px solid #fb7185;outline-offset:2px}"
        + "form+form button{background:#fff;color:#9f1239;border:1px solid #9f1239}"
        + "@media (min-width:600px){body{padding:24px}.card{padding:32px}}"
        + "</style></head><body><main class=\"card\">"
        + "<h1>"
        + esc(title)
        + "</h1>"
        + body
        + "</main></body></html>";
  }

  private static String esc(String value) {
    return HtmlUtils.htmlEscape(value == null ? "" : value);
  }
}
