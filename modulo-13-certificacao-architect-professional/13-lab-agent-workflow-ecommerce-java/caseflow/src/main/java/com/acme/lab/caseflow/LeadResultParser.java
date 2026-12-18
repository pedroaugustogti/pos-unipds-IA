package com.acme.lab.caseflow;

import com.acme.lab.caseflow.dto.LeadCaseResultDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class LeadResultParser {

  private static final Pattern JSON_BLOCK =
      Pattern.compile("```json\\s*([\\s\\S]*?)```", Pattern.MULTILINE);

  private final ObjectMapper objectMapper;

  public LeadResultParser(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public LeadResult parse(String text) {
    String json = extractLastJsonBlock(text);
    if (json == null) {
      return null;
    }
    try {
      LeadCaseResultDto dto = objectMapper.readValue(json, LeadCaseResultDto.class);
      return dto.toLeadResult();
    } catch (Exception e) {
      return null;
    }
  }

  private static String extractLastJsonBlock(String text) {
    if (text == null || text.isBlank()) {
      return null;
    }
    Matcher matcher = JSON_BLOCK.matcher(text);
    String lastJson = null;
    while (matcher.find()) {
      lastJson = matcher.group(1).trim();
    }
    return lastJson;
  }
}