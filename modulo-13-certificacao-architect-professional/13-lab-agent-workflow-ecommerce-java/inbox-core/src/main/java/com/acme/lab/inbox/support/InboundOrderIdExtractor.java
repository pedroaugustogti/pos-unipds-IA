package com.acme.lab.inbox.support;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Paridade {@code apps/inbox-pipeline/src/domain/classify.mjs} {@code extractOrderId}. */
public final class InboundOrderIdExtractor {

  private static final Pattern ORD_PREFIX = Pattern.compile("\\b(ORD-\\d+)\\b", Pattern.CASE_INSENSITIVE);
  private static final Pattern PEDIDO_NUM =
      Pattern.compile("\\bpedido\\s+(\\d{4,})\\b", Pattern.CASE_INSENSITIVE);
  private static final Pattern ORDER_ID_LABEL =
      Pattern.compile("\\border[_\\s-]?id[:\\s]+(\\d{4,})\\b", Pattern.CASE_INSENSITIVE);

  private InboundOrderIdExtractor() {}

  /**
   * {@code order_number} EverShop (ex. {@code 10001}) ou legado de fixture {@code ORD-1001}.
   */
  public static String extract(String text) {
    List<String> all = extractAll(text);
    return all.isEmpty() ? null : all.get(0);
  }

  public static List<String> extractAll(String text) {
    if (text == null || text.isBlank()) {
      return List.of();
    }
    Set<String> ids = new LinkedHashSet<>();
    Matcher ord = ORD_PREFIX.matcher(text);
    while (ord.find()) {
      ids.add(ord.group(1).toUpperCase());
    }
    Matcher pedido = PEDIDO_NUM.matcher(text);
    while (pedido.find()) {
      ids.add(pedido.group(1));
    }
    Matcher labeled = ORDER_ID_LABEL.matcher(text);
    while (labeled.find()) {
      ids.add(labeled.group(1));
    }
    return new ArrayList<>(ids);
  }
}