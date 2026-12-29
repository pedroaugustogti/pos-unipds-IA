package com.acme.lab.inbox.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SupportReplyTemplatePolicyTest {

  @Test
  void refundRequiresSupportRefund() {
    assertThat(SupportReplyTemplatePolicy.requiredTemplate("refund")).hasValue("support-refund");
  }

  @Test
  void otherIntentsDoNotForceTemplate() {
    assertThat(SupportReplyTemplatePolicy.requiredTemplate("order_inquiry")).isEmpty();
    assertThat(SupportReplyTemplatePolicy.requiredTemplate(null)).isEmpty();
  }
}
