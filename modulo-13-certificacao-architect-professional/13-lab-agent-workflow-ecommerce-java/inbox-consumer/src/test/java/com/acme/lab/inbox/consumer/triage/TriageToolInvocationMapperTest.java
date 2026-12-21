package com.acme.lab.inbox.consumer.triage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.acme.lab.hooks.model.ToolInvocationRecord;
import org.junit.jupiter.api.Test;

class TriageToolInvocationMapperTest {

  @Test
  void stripsMcpPrefix() {
    var invocation =
        TriageToolInvocationMapper.from(
            new ToolInvocationRecord("mcp__ecommerce__lookup_order", true, "{}", "ok"));

    assertEquals("lookup_order", invocation.name());
    assertEquals(true, invocation.ok());
  }
}