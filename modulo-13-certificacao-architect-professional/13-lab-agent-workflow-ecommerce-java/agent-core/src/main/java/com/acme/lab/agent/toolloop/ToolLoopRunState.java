package com.acme.lab.agent.toolloop;

import com.acme.lab.observability.llm.LlmTurnUsage;
import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;

/** Estado mutável de uma execução — útil em debug (watch / conditional breakpoints). */
public final class ToolLoopRunState {

  private final int maxToolRounds;
  private final String channel;

  private Prompt prompt;
  private ChatResponse response;
  private int toolRounds;
  private int llmTurn;
  private final List<String> problems = new ArrayList<>();
  private final List<LlmTurnUsage> turnUsage = new ArrayList<>();
  private final List<String> flow = new ArrayList<>();
  private boolean stoppedByReturnDirect;

  public ToolLoopRunState(String channel, int maxToolRounds, Prompt initialPrompt) {
    this.channel = channel;
    this.maxToolRounds = maxToolRounds;
    this.prompt = initialPrompt;
  }

  public String channel() {
    return channel;
  }

  public int maxToolRounds() {
    return maxToolRounds;
  }

  public Prompt prompt() {
    return prompt;
  }

  public void prompt(Prompt prompt) {
    this.prompt = prompt;
  }

  public ChatResponse response() {
    return response;
  }

  public void response(ChatResponse response) {
    this.response = response;
  }

  public int toolRounds() {
    return toolRounds;
  }

  public int incrementToolRound() {
    return ++toolRounds;
  }

  public int nextLlmTurn() {
    return ++llmTurn;
  }

  public List<String> problems() {
    return problems;
  }

  public List<LlmTurnUsage> turnUsage() {
    return turnUsage;
  }

  public void addTurnUsage(LlmTurnUsage row) {
    turnUsage.add(row);
  }

  public boolean stoppedByReturnDirect() {
    return stoppedByReturnDirect;
  }

  public void markReturnDirect() {
    stoppedByReturnDirect = true;
  }

  public boolean hasToolCalls() {
    return response != null && response.hasToolCalls();
  }

  public List<String> flow() {
    return flow;
  }

  public int llmTurnCount() {
    return llmTurn;
  }
}