package com.acme.lab.agent;

/** Overrides por canal no {@link ToolLoopEngine} (custo/latência). */
public record ToolLoopLlmOptions(String model, Integer maxTokens) {

  public static ToolLoopLlmOptions of(String model, int maxTokens) {
    return new ToolLoopLlmOptions(model, maxTokens > 0 ? maxTokens : null);
  }

  public static ToolLoopLlmOptions maxTokensOnly(int maxTokens) {
    return new ToolLoopLlmOptions(null, maxTokens > 0 ? maxTokens : null);
  }
}