package com.acme.ecommerce.mcp.email.common.delivery;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.lab.email.delivery.MimeHeaders;
import org.springframework.stereotype.Component;

@Component
@LabSingletonBean
public class ReplyMimeHeadersBuilder {

  public MimeHeaders build(String inReplyTo, String emailId, String template) {
    String references = inReplyTo;
    return new MimeHeaders(inReplyTo, references, emailId, template);
  }
}