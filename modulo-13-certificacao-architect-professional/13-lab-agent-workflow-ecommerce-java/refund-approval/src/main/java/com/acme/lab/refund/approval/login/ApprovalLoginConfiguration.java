package com.acme.lab.refund.approval.login;

import com.acme.lab.email.delivery.EmailDeliveryConfiguration;
import com.acme.lab.email.delivery.EmailDeliveryGateway;
import com.acme.lab.refund.approval.ApprovalProperties;
import java.security.SecureRandom;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** Montagem do login por código (composition root do módulo de aprovação). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ApprovalLoginProperties.class)
@Import(EmailDeliveryConfiguration.class)
public class ApprovalLoginConfiguration {

  @Bean
  LoginCodeService loginCodeService(
      @Qualifier("inboxJdbc") JdbcTemplate inboxJdbc,
      EmailDeliveryGateway gateway,
      ApprovalProperties approval,
      ApprovalLoginProperties props) {
    SecureRandom random = new SecureRandom();
    return new LoginCodeService(
        new JdbcLoginCodeRepository(inboxJdbc),
        new LoginCodeHasher(approval.tokenSecret()),
        random::nextInt,
        new LoginCodeMailer.Email(gateway),
        props);
  }
}
