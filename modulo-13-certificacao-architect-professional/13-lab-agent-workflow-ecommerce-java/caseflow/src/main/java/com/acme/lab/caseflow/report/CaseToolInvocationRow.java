package com.acme.lab.caseflow.report;

import com.acme.lab.eval.reliability.RouterToolCall;
import com.acme.lab.hooks.model.ToolInvocationRecord;
import com.fasterxml.jackson.annotation.JsonInclude;

/** Chamada MCP observada no caso (paridade {@code route.tools[]} do inbox). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CaseToolInvocationRow(String name, Boolean ok, String input, String result) {

  public static CaseToolInvocationRow from(ToolInvocationRecord record) {
    RouterToolCall call = RouterToolCall.fromTrace(record);
    return new CaseToolInvocationRow(call.name(), call.ok(), call.input(), call.result());
  }
}