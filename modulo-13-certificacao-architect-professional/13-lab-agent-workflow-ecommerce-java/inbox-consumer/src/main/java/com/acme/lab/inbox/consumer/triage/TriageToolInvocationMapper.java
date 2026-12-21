package com.acme.lab.inbox.consumer.triage;

import com.acme.lab.eval.reliability.RouterToolCall;
import com.acme.lab.hooks.model.ToolInvocationRecord;
import com.acme.lab.inbox.domain.triage.TriageToolInvocation;
import java.util.List;

public final class TriageToolInvocationMapper {

  private TriageToolInvocationMapper() {}

  public static TriageToolInvocation from(ToolInvocationRecord record) {
    RouterToolCall call = RouterToolCall.fromTrace(record);
    return new TriageToolInvocation(call.name(), call.ok(), call.input(), call.result());
  }

  public static List<RouterToolCall> toRouterToolCalls(List<TriageToolInvocation> tools) {
    return tools.stream()
        .map(
            t ->
                new RouterToolCall(
                    RouterToolCall.shortTool(t.name()), t.ok(), t.input(), t.result()))
        .toList();
  }
}