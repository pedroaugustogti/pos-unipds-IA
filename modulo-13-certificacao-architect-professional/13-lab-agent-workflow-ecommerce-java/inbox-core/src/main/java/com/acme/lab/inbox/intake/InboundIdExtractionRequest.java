package com.acme.lab.inbox.intake;

/** Texto disponível na triagem (subject/body/foco) — IDs via LLM, não regex. */
public record InboundIdExtractionRequest(
    String subject,
    String focusText,
    String initialText,
    String fromEmail,
    String contentExtract) {

  public static InboundIdExtractionRequest of(
      String subject,
      String focusText,
      String initialText,
      String fromEmail,
      String contentExtract) {
    return new InboundIdExtractionRequest(
        blankToNull(subject),
        blankToNull(focusText),
        blankToNull(initialText),
        blankToNull(fromEmail),
        blankToNull(contentExtract));
  }

  private static String blankToNull(String s) {
    return s != null && !s.isBlank() ? s.trim() : null;
  }
}