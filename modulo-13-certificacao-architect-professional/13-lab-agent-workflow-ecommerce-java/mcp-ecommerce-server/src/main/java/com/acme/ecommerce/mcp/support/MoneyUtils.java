package com.acme.ecommerce.mcp.support;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MoneyUtils {

  private MoneyUtils() {}

  public static long toCents(Object amount) {
    if (amount == null) {
      return 0L;
    }
    BigDecimal dec =
        amount instanceof BigDecimal bd
            ? bd
            : new BigDecimal(amount.toString());
    return dec.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).longValue();
  }

  public static BigDecimal fromCents(long cents) {
    return BigDecimal.valueOf(cents, 2);
  }
}