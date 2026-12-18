package com.acme.lab.caseflow;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Wave 7 — comparar outcome monolítico vs {@code --orchestrated} (profile {@code live-llm}). */
@SpringBootTest
@ActiveProfiles("live-llm")
@Disabled("Requer ANTHROPIC_API_KEY e MCP; rodar manualmente")
class OrchestratedParityIT {

  @Test
  void placeholderForLiveParity() {
    // Implementação futura: 10001/10002/10005 mesmo outcome JSON.
  }
}