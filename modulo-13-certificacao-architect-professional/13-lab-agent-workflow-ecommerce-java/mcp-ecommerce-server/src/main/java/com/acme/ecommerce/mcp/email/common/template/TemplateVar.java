package com.acme.ecommerce.mcp.email.common.template;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Chaves de {@code template_vars} compartilhadas por todos os templates. */
public enum TemplateVar {
  STORE_NAME("store_name"),
  SUPPORT_EMAIL("support_email"),
  CASE_ID("case_id"),
  ORDER_NUMBER("order_number"),
  CUSTOMER_NAME("customer_name"),
  CUSTOMER_EMAIL("customer_email"),
  SUPPORT_MESSAGE("support_message");

  private static final Map<String, TemplateVar> BY_KEY =
      Arrays.stream(values())
          .collect(Collectors.toUnmodifiableMap(TemplateVar::key, Function.identity()));

  private final String key;

  TemplateVar(String key) {
    this.key = key;
  }

  public String key() {
    return key;
  }

  public static TemplateVar fromKey(String key) {
    return key == null ? null : BY_KEY.get(key);
  }
}
