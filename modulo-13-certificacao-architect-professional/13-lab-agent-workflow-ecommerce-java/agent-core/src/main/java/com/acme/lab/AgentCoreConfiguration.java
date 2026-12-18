package com.acme.lab;

import com.acme.lab.config.ChatClientConfig;
import com.acme.lab.config.LabProperties;
import com.acme.lab.config.ToolLoopConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import({ChatClientConfig.class, ToolLoopConfiguration.class})
@EnableConfigurationProperties(LabProperties.class)
@ComponentScan(
    basePackages = {
      "com.acme.lab.agent",
      "com.acme.lab.policy",
      "com.acme.lab.hooks",
      "com.acme.lab.hitl",
      "com.acme.lab.observability"
    })
public class AgentCoreConfiguration {}