package com.acme.lab.agent.toolloop.model;

import com.acme.lab.agent.toolloop.llm.ToolLoopLlmCaller;
import org.springframework.ai.chat.model.ChatResponse;


/** Resultado bruto do {@link ToolLoopLlmCaller#call} — antes de métricas/audit. */
public record ToolLoopLlmCallOutcome(ChatResponse response, long latencyMs) {}