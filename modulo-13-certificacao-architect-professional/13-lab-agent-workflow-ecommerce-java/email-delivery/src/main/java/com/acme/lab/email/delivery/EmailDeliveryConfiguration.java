package com.acme.lab.email.delivery;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Beans singleton do transporte de e-mail. O serviço importa com {@code @Import} e carrega {@code
 * classpath:acme-email-delivery-defaults.yml} em {@code spring.config.import}; a configuração é a
 * mesma para MCP e inbox-consumer.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EmailDeliveryProperties.class)
public class EmailDeliveryConfiguration {

  @Bean
  @ConditionalOnMissingBean
  EmailDeliverySettingsProvider emailDeliverySettingsProvider(EmailDeliveryProperties properties) {
    return properties::toSettings;
  }

  @Bean
  CloudflareEmailSender cloudflareEmailSender(ObjectProvider<JsonMapper> jsonMapper) {
    return new CloudflareEmailSender(jsonMapper.getIfAvailable(() -> JsonMapper.builder().build()));
  }

  @Bean
  FileEmailSender fileEmailSender() {
    return new FileEmailSender();
  }

  @Bean
  EmailDeliveryGateway emailDeliveryGateway(
      EmailDeliverySettingsProvider settingsProvider,
      CloudflareEmailSender cloudflareEmailSender,
      FileEmailSender fileEmailSender) {
    return new EmailDeliveryGateway(settingsProvider, cloudflareEmailSender, fileEmailSender);
  }
}
