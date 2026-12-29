package com.acme.ecommerce.mcp.refund.dto;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import java.util.Map;
import java.util.Objects;

/** Blocos HTML montados em Java para o support-refund: aviso de estado e próximos passos. */
public record RefundGuidanceParams(String noticeHtml, String nextStepsHtml) {

  public RefundGuidanceParams {
    noticeHtml = Objects.toString(noticeHtml, "");
    nextStepsHtml = Objects.toString(nextStepsHtml, "");
  }

  public static RefundGuidanceParams from(Map<String, ?> data) {
    return new RefundGuidanceParams(
        EmailTemplateUtil.text(data, "refund_notice_html"),
        EmailTemplateUtil.text(data, "refund_next_steps_html"));
  }

  public void putRawPlaceholders(Map<String, String> target) {
    target.put("refund_notice_html", noticeHtml);
    target.put("refund_next_steps_html", nextStepsHtml);
  }
}
