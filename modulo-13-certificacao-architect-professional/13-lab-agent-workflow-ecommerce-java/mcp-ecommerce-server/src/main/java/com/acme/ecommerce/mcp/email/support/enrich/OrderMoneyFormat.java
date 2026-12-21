package com.acme.ecommerce.mcp.email.support.enrich;

import com.acme.ecommerce.mcp.support.MoneyUtils;
import java.text.NumberFormat;
import java.util.Locale;

final class OrderMoneyFormat {

  private OrderMoneyFormat() {}

  static String format(Object centsOrTotal, String currency) {
    long cents =
        centsOrTotal instanceof Number n ? n.longValue() : MoneyUtils.toCents(centsOrTotal);
    String cur = currency != null ? currency.trim().toUpperCase(Locale.ROOT) : "BRL";
    if ("BRL".equals(cur) || cur.isEmpty()) {
      return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(cents / 100.0);
    }
    return cur + " " + String.format(Locale.ROOT, "%.2f", cents / 100.0);
  }
}