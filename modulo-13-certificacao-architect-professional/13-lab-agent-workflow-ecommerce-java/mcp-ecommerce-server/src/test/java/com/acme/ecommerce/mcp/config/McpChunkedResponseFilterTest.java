package com.acme.ecommerce.mcp.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class McpChunkedResponseFilterTest {

  private final McpChunkedResponseFilter filter = new McpChunkedResponseFilter("/acme-mcp");

  @Test
  void commitsJsonResponseOfMcpEndpointBeforeRequestEnds() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/acme-mcp");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain(new JsonServlet()));

    assertThat(response.isCommitted()).isTrue();
    assertThat(response.getContentAsString()).startsWith("{\"jsonrpc\"");
  }

  @Test
  void leavesOtherPathsUntouched() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/outro");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain(new JsonServlet()));

    assertThat(response.isCommitted()).isFalse();
  }

  @Test
  void keepsResponsesWithExplicitContentLength() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/acme-mcp");
    MockHttpServletResponse response = new MockHttpServletResponse();
    response.setContentLength(2);

    assertThat(McpChunkedResponseFilter.shouldFlushAsChunked(request, response)).isFalse();
  }

  @Test
  void skipsAsyncSseStreams() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/acme-mcp");
    request.setAsyncSupported(true);
    request.startAsync();

    assertThat(McpChunkedResponseFilter.shouldFlushAsChunked(request, new MockHttpServletResponse()))
        .isFalse();
  }

  private static final class JsonServlet extends jakarta.servlet.http.HttpServlet {
    @Override
    protected void service(
        jakarta.servlet.http.HttpServletRequest req, HttpServletResponse resp)
        throws java.io.IOException {
      resp.setContentType("application/json");
      resp.getWriter().write("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{}}");
    }
  }
}
