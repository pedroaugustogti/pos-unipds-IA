package com.acme.ecommerce.mcp.email.support.shared.format;

import java.text.NumberFormat;
import java.util.Locale;

public final class OrderMoneyFormat {

  private OrderMoneyFormat() {}

  public static String format(long cents, String currency) {
    String cur =
        currency != null
            ? currency.trim().toUpperCase(Locale.ROOT)
            : MoneyFormatConstants.DEFAULT_CURRENCY;
    if (MoneyFormatConstants.DEFAULT_CURRENCY.equals(cur) || cur.isEmpty()) {
      return NumberFormat.getCurrencyInstance(
              Locale.forLanguageTag(MoneyFormatConstants.LOCALE_PT_BR))
          .format(cents / MoneyFormatConstants.CENTS_PER_UNIT);
    }
    return cur
        + MoneyFormatConstants.CURRENCY_AMOUNT_SEPARATOR
        + String.format(
            Locale.ROOT,
            MoneyFormatConstants.NON_BRL_AMOUNT,
            cents / MoneyFormatConstants.CENTS_PER_UNIT);
  }
}
