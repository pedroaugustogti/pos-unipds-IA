package com.acme.lab.caseflow;

import com.acme.lab.agent.AgentPromptLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class CasePromptBuilder {

  private final AgentPromptLoader promptLoader;

  public CasePromptBuilder(AgentPromptLoader promptLoader) {
    this.promptLoader = promptLoader;
  }

  public String monolithicLeadPrompt(String emlPath) throws IOException {
    String normalized = emlPath.replace("\\", "/");
    String template =
        new ClassPathResource("prompts/lead.md").getContentAsString(StandardCharsets.UTF_8);
    return template.replace("{{EML}}", normalized);
  }

  public String orchestratedLeadPrompt(
      String emlPath, String lookupSummary, String paymentSummary) throws IOException {
    String template = promptLoader.load("prompts/lead-orchestrated.md");
    String normalized = emlPath.replace("\\", "/");
    return template
        .replace("{{EML}}", normalized)
        .replace("{{LOOKUP_SUMMARY}}", lookupSummary)
        .replace("{{PAYMENT_SUMMARY}}", paymentSummary);
  }

  public String subagentBrief(String emlPath) {
    return "Processe o e-mail em: " + emlPath.replace("\\", "/");
  }
}