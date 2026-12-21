package com.acme.lab.config;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class LabSharedConfigTest {

  @Test
  void harnessCasesOnClasspath() throws Exception {
    assertTrue(new ClassPathResource("harness/acerto-cases.json").exists());
    assertTrue(new ClassPathResource("harness/inbox/10001-r1.eml").exists());
  }
}