package com.acme.lab.eval.reliability;

/** Port tipada para scorer — sem acoplar ao módulo inbox. */
public record ReliabilityTriageBrief(
    String emailId,
    String intent,
    String orderId,
    String fromEmail,
    String focusPreview,
    boolean inboundLive) {}