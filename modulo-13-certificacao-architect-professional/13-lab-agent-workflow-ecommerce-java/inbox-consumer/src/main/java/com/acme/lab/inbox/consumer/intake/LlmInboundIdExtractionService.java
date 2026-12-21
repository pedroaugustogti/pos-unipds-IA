package com.acme.lab.inbox.consumer.intake;

import com.acme.lab.inbox.intake.InboundIdExtractionPort;
import com.acme.lab.inbox.intake.InboundIdExtractionRequest;
import com.acme.lab.inbox.intake.InboundIdExtractionResult;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

@Service
public class LlmInboundIdExtractionService implements InboundIdExtractionPort {

  private static final Logger log = LoggerFactory.getLogger(LlmInboundIdExtractionService.class);

  private final ChatModel chatModel;
  private final ObjectMapper objectMapper;
  private final String systemPrompt;

  public LlmInboundIdExtractionService(ChatModel chatModel, ObjectMapper objectMapper) {
    this.chatModel = chatModel;
    this.objectMapper = objectMapper;
    this.systemPrompt = loadSystemPrompt();
  }

  @Override
  public InboundIdExtractionResult extract(InboundIdExtractionRequest request) {
    try {
      String user = buildUserPrompt(request);
      if (user.isBlank()) {
        return InboundIdExtractionResult.EMPTY;
      }
      ChatOptions chatOptions = ToolCallingChatOptions.builder().maxTokens(384).build();
      Prompt prompt =
          new Prompt(
              List.of(new SystemMessage(systemPrompt), new UserMessage(user)), chatOptions);
      ChatResponse response = chatModel.call(prompt);
      String text =
          response.getResult() != null && response.getResult().getOutput() != null
              ? response.getResult().getOutput().getText()
              : null;
      InboundIdExtractionResult result = parseModelJson(text);
      log.info(
          "inbound_id_extract orderId={} customerId={} notes={}",
          result.orderId(),
          result.customerId(),
          result.notes());
      return result;
    } catch (Exception e) {
      log.warn("inbound_id_extract_failed err={}", e.toString());
      return InboundIdExtractionResult.EMPTY;
    }
  }

  static String buildUserPrompt(InboundIdExtractionRequest request) {
    List<String> parts = new ArrayList<>();
    if (request.fromEmail() != null) {
      parts.add("from_email: " + request.fromEmail());
    }
    if (request.subject() != null) {
      parts.add("subject: " + request.subject());
    }
    if (request.focusText() != null) {
      parts.add("focus_text:\n" + request.focusText());
    }
    if (request.initialText() != null
        && !request.initialText().equals(request.focusText())) {
      parts.add("initial_thread:\n" + request.initialText());
    }
    if (request.contentExtract() != null) {
      parts.add("content_extract:\n" + request.contentExtract());
    }
    return String.join("\n\n", parts);
  }

  InboundIdExtractionResult parseModelJson(String raw) throws Exception {
    if (raw == null || raw.isBlank()) {
      return InboundIdExtractionResult.EMPTY;
    }
    String json = stripCodeFence(raw.trim());
    ModelPayload payload = objectMapper.readValue(json, ModelPayload.class);
    return new InboundIdExtractionResult(
        payload.orderId(), payload.customerId(), payload.notes());
  }

  private static String stripCodeFence(String text) {
    if (text.startsWith("```")) {
      int firstNl = text.indexOf('\n');
      int lastFence = text.lastIndexOf("```");
      if (firstNl > 0 && lastFence > firstNl) {
        return text.substring(firstNl + 1, lastFence).trim();
      }
    }
    return text;
  }

  private String loadSystemPrompt() {
    try {
      return new ClassPathResource("prompts/inbound-id-extract-system.md")
          .getContentAsString(StandardCharsets.UTF_8);
    } catch (Exception e) {
      throw new IllegalStateException("prompts/inbound-id-extract-system.md missing", e);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ModelPayload(
      @JsonProperty("order_id") String orderId,
      @JsonProperty("customer_id") String customerId,
      String notes) {}
}