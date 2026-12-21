package com.acme.ecommerce.mcp.email.delivery;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.support.EmailSendConstants;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
@LabSingletonBean
public class ReplyMimeHeadersBuilder {

  public Map<String, String> build(String inReplyTo, String emailId, String template) {
    Map<String, String> headers = new LinkedHashMap<>();
    if (inReplyTo != null) {
      headers.put(EmailSendConstants.HEADER_IN_REPLY_TO, inReplyTo);
      headers.put(EmailSendConstants.HEADER_REFERENCES, inReplyTo);
    }
    if (emailId != null) {
      headers.put(EmailSendConstants.HEADER_X_LAB_EMAIL_ID, emailId);
    }
    if (template != null) {
      headers.put(EmailSendConstants.HEADER_X_LAB_EMAIL_TEMPLATE, template);
    }
    return headers;
  }
}