package com.acme.lab.caseflow;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Remetente real (From) do e-mail, lido do cabeçalho MIME. Sem LLM. */
public final class ClaimantEmail {

  private static final Pattern FROM_HEADER =
      Pattern.compile("(?im)^From:[^\\r\\n]*?([A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,})");

  private ClaimantEmail() {}

  /** Endereço do cabeçalho From, ou null se não houver. */
  public static String fromMime(String mime) {
    if (mime == null) {
      return null;
    }
    Matcher m = FROM_HEADER.matcher(mime);
    return m.find() ? m.group(1).toLowerCase(java.util.Locale.ROOT) : null;
  }
}
