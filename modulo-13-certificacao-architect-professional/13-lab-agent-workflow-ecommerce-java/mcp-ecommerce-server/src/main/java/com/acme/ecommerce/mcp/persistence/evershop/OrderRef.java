package com.acme.ecommerce.mcp.persistence.evershop;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record OrderRef(String raw, List<String> orderNumbers, Integer numericOrderId) {

  private static final Pattern ORD_NUM = Pattern.compile("^(?:ORD-)?(\\d+)$", Pattern.CASE_INSENSITIVE);

  public static OrderRef parse(String orderRef) {
    String raw = orderRef == null ? "" : orderRef.trim();
    List<String> numbers = new ArrayList<>();
    if (!raw.isEmpty()) {
      numbers.add(raw);
      Matcher m = ORD_NUM.matcher(raw);
      if (m.matches()) {
        numbers.add(m.group(1));
      }
    }
    Integer numericId = raw.matches("\\d+") ? Integer.parseInt(raw) : null;
    return new OrderRef(raw, numbers, numericId);
  }

  public boolean isBlank() {
    return raw.isEmpty();
  }
}