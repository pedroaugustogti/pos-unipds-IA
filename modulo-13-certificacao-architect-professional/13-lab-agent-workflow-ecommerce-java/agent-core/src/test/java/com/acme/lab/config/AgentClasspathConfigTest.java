package com.acme.lab.config;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class AgentClasspathConfigTest {

  @Test
  void modelsAndPolicyOnClasspath() throws Exception {
    assertTrue(new ClassPathResource("config/models.json").exists());
    assertTrue(new ClassPathResource("policy/hitl-refund.json").exists());
  }
}