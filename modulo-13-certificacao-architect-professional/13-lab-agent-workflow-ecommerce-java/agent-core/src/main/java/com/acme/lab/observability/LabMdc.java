package com.acme.lab.observability;

import org.slf4j.MDC;

/** Correlação de logs com {@code trace_id} / {@code case_id} (filtre no IDE ou {@code grep}). */
public final class LabMdc {

  public static final String TRACE_ID = "lab.trace_id";
  public static final String CASE_ID = "lab.case_id";
  public static final String CHANNEL = "lab.channel";

  private LabMdc() {}

  public static void startCase(String caseId, String traceId) {
    MDC.put(CASE_ID, caseId);
    MDC.put(TRACE_ID, traceId);
  }

  public static void channel(String channel) {
    if (channel == null || channel.isBlank()) {
      MDC.remove(CHANNEL);
    } else {
      MDC.put(CHANNEL, channel);
    }
  }

  public static void clear() {
    MDC.remove(CASE_ID);
    MDC.remove(TRACE_ID);
    MDC.remove(CHANNEL);
  }
}