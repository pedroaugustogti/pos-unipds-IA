package com.acme.ecommerce.mcp.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Envia as respostas JSON do endpoint MCP em {@code Transfer-Encoding: chunked} real.
 *
 * <p>Contorno local: a verificação de servidor MCP do Norton reescreve respostas com {@code
 * Content-Length} em tráfego MCP (caminho {@code /mcp} ou cabeçalhos {@code MCP-Protocol-Version}
 * / {@code Mcp-Session-Id}) para {@code transfer-encoding: chunked} sem dividir o corpo. O
 * cliente HTTP do JDK então falha no {@code initialize} com "Illegal character in chunk size".
 * Resposta já chunked passa intacta. Para isso basta comitar a resposta antes do fim da
 * requisição, enquanto o Tomcat ainda não sabe o tamanho do corpo.
 *
 * <p>Não toca em streams SSE (requisição assíncrona) nem em respostas já comitadas ou com
 * tamanho definido pela aplicação.
 */
@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class McpChunkedResponseFilter extends OncePerRequestFilter {

  private final String mcpEndpoint;

  public McpChunkedResponseFilter(
      @Value("${spring.ai.mcp.server.streamable-http.mcp-endpoint:/mcp}") String mcpEndpoint) {
    this.mcpEndpoint = mcpEndpoint;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !mcpEndpoint.equals(request.getRequestURI());
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    chain.doFilter(request, response);
    if (shouldFlushAsChunked(request, response)) {
      response.flushBuffer();
    }
  }

  static boolean shouldFlushAsChunked(HttpServletRequest request, HttpServletResponse response) {
    return !request.isAsyncStarted()
        && !response.isCommitted()
        && response.getHeader("Content-Length") == null;
  }
}
