package com.acme.lab.inbox.support;

import java.util.regex.Pattern;

/** Paridade {@code mcp/src/lib/email-inbound.mjs} (live vs sintético). */
public final class InboundEmailFlags {

  private static final Pattern LAB_LOCAL_E2E =
      Pattern.compile("@lab\\.local>?", Pattern.CASE_INSENSITIVE);
  private static final Pattern E2E_RUN_DELAY =
      Pattern.compile("E2E[_-]?(RUN|DELAY)", Pattern.CASE_INSENSITIVE);
  private static final Pattern E2E_DELAY = Pattern.compile("e2edelay", Pattern.CASE_INSENSITIVE);
  private static final Pattern RECEIVED = Pattern.compile("^Received:", Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
  private static final Pattern X_LAB_SYNTHETIC =
      Pattern.compile("X-Lab-Synthetic:\\s*true", Pattern.CASE_INSENSITIVE);
  private static final Pattern DKIM_GMAIL =
      Pattern.compile("DKIM-Signature:", Pattern.CASE_INSENSITIVE);
  private static final Pattern GMAIL = Pattern.compile("@gmail\\.com", Pattern.CASE_INSENSITIVE);
  private static final Pattern CF_ROUTING =
      Pattern.compile("cloudflare|cf\\.email|email\\.cloudflare", Pattern.CASE_INSENSITIVE);

  private InboundEmailFlags() {}

  public static boolean isSyntheticInbound(String raw) {
    String s = raw != null ? raw : "";
    if (LAB_LOCAL_E2E.matcher(s).find() && E2E_RUN_DELAY.matcher(s).find()) {
      return true;
    }
    if (E2E_DELAY.matcher(s).find() && !RECEIVED.matcher(s).find()) {
      return true;
    }
    return X_LAB_SYNTHETIC.matcher(s).find();
  }

  public static boolean isLiveInbound(String raw) {
    String s = raw != null ? raw : "";
    if (isSyntheticInbound(s)) {
      return false;
    }
    if (RECEIVED.matcher(s).find()) {
      return true;
    }
    if (DKIM_GMAIL.matcher(s).find() && GMAIL.matcher(s).find()) {
      return true;
    }
    return CF_ROUTING.matcher(s).find();
  }
}