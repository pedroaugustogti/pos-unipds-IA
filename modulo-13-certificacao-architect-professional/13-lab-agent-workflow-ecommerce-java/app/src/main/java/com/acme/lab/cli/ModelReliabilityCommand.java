package com.acme.lab.cli;

import com.acme.lab.eval.reliability.ModelReliabilityService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(30)
public class ModelReliabilityCommand implements LabCommand {

  private final ModelReliabilityService reliabilityService;
  private final ObjectMapper objectMapper;

  public ModelReliabilityCommand(
      ModelReliabilityService reliabilityService, ObjectMapper objectMapper) {
    this.reliabilityService = reliabilityService;
    this.objectMapper = objectMapper;
  }

  @Override
  public String name() {
    return "model-reliability";
  }

  @Override
  public boolean supports(CliArguments arguments) {
    return arguments.hasFlag("--model-reliability");
  }

  @Override
  public int execute(CliArguments arguments) throws Exception {
    var summary = reliabilityService.evaluateAndPersistSummary();
    System.out.println(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(summary));
    return summary.path("recommend_upgrade").asBoolean() ? 1 : 0;
  }
}