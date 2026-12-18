package com.acme.ecommerce.mcp.config;

import com.acme.ecommerce.mcp.tools.EcommerceMcpTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpToolConfiguration {

  @Bean
  ToolCallbackProvider ecommerceMcpTools(EcommerceMcpTools tools) {
    return MethodToolCallbackProvider.builder().toolObjects(tools).build();
  }
}