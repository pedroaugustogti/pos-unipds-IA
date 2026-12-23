package com.acme.ecommerce.mcp.email.support;

import com.acme.ecommerce.mcp.email.common.template.EmailTemplateCatalog;
import java.util.Set;

/** Constantes só do reply de suporte (threading MIME). */
public final class SupportEmailConstants {

  public static final String DEFAULT_REPLY_SUBJECT = "Re: seu contato";
  public static final String RE_SUBJECT_PREFIX = "Re: ";
  public static final String RE_SUBJECT_PATTERN = "(?i)^re\\s*:";

  public static final String SYNTHETIC_MESSAGE_ID_DOMAIN = "@lab.inbound>";
  public static final String SYNTHETIC_MESSAGE_ID_PREFIX = "<";

  public static final Set<String> SUPPORT_REPLY_TEMPLATES = EmailTemplateCatalog.supportReplyIds();

  private SupportEmailConstants() {}
}
