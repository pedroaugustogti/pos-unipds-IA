package com.acme.lab.inbox.intake;

/** IDs inferidos pelo modelo (podem estar errados — router valida com lookup_order). */
public record InboundIdExtractionResult(String orderId, String customerId, String notes) {

  public static final InboundIdExtractionResult EMPTY = new InboundIdExtractionResult(null, null, null);

  public InboundIdExtractionResult {
    orderId = normalize(orderId);
    customerId = normalize(customerId);
    notes = notes != null && !notes.isBlank() ? notes.trim() : null;
  }

  private static String normalize(String s) {
    return s != null && !s.isBlank() ? s.trim() : null;
  }

  public boolean isEmpty() {
    return orderId == null && customerId == null;
  }
}