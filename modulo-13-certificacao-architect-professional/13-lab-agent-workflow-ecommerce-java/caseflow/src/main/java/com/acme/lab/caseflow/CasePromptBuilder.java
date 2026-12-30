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

  /**
   * Prompt do lead com o conteúdo do e-mail inline. O lead não tem ferramenta para abrir arquivo:
   * passar só o caminho faz o modelo inventar remetente e pedido.
   */
  public String monolithicLeadPrompt(String emlPath, String emailId) throws IOException {
    String mime = java.nio.file.Files.readString(java.nio.file.Path.of(emlPath), StandardCharsets.UTF_8);
    String template =
        new ClassPathResource("prompts/lead.md").getContentAsString(StandardCharsets.UTF_8);
    String eid = emailId != null ? emailId : "(não informado)";
    return template
        .replace("{{EMAIL_ID}}", eid)
        .replace("{{EML}}", "\n<email>\n" + mime + "\n</email>\n");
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