package com.acme.lab.caseflow.report;

import com.acme.lab.eval.reliability.RouterToolCall;
import com.acme.lab.hooks.model.ToolInvocationRecord;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record RefundConfirmed(
    @JsonProperty("refund_id") String refundId,
    @JsonProperty("order_id") String orderId) {

  private static final Pattern REFUND_ID =
      Pattern.compile("\"refund_id\"\\s*:\\s*\"([^\"]+)\"");
  private static final Pattern ORDER_ID = Pattern.compile("\"order_id\"\\s*:\\s*\"([^\"]+)\"");

  public static List<RefundConfirmed> fromToolInvocations(List<ToolInvocationRecord> tools) {
    if (tools == null || tools.isEmpty()) {
      return List.of();
    }
    List<RefundConfirmed> out = new ArrayList<>();
    for (ToolInvocationRecord t : tools) {
      if (!"process_refund".equals(RouterToolCall.shortTool(t.name()))) {
        continue;
      }
      if (!Boolean.TRUE.equals(t.ok())) {
        continue;
      }
      String body = t.result() != null ? t.result() : "";
      Matcher rm = REFUND_ID.matcher(body);
      Matcher om = ORDER_ID.matcher(body);
      if (rm.find()) {
        out.add(new RefundConfirmed(rm.group(1), om.find() ? om.group(1) : null));
      }
    }
    return out;
  }
}