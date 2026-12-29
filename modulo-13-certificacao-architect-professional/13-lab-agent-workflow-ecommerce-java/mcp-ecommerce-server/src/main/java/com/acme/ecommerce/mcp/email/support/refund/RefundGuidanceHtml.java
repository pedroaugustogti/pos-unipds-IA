package com.acme.ecommerce.mcp.email.support.refund;

import com.acme.ecommerce.mcp.email.support.shared.html.HtmlEscaper;
import java.util.List;

/** Blocos HTML (texto escapado) do aviso de estado do pedido e dos próximos passos. */
final class RefundGuidanceHtml {

  private static final String NOTICE_OPEN =
      "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\""
          + " bgcolor=\"#fffbeb\" style=\"background:#fffbeb;border:1px solid #fde68a;"
          + "margin:0 0 24px;\"><tr><td style=\"padding:12px 14px;font-size:14px;"
          + "line-height:1.5;color:#78350f;\"><strong>Atenção:</strong> ";
  private static final String NOTICE_CLOSE = "</td></tr></table>";
  private static final String LIST_OPEN =
      "<ol style=\"margin:0 0 20px;padding-left:20px;font-size:14px;line-height:1.6;"
          + "color:#374151;\">";
  private static final String ITEM_OPEN = "<li style=\"margin:0 0 6px;\">";
  private static final String ITEM_CLOSE = "</li>";
  private static final String LIST_CLOSE = "</ol>";

  private RefundGuidanceHtml() {}

  static String notice(String text) {
    return NOTICE_OPEN + HtmlEscaper.escape(text) + NOTICE_CLOSE;
  }

  static String steps(List<String> steps) {
    StringBuilder html = new StringBuilder(LIST_OPEN);
    for (String step : steps) {
      html.append(ITEM_OPEN).append(HtmlEscaper.escape(step)).append(ITEM_CLOSE);
    }
    return html.append(LIST_CLOSE).toString();
  }
}
