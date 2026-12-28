package com.acme.ecommerce.mcp.config;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InboxDataSourceConfiguration {

  @Bean
  @Qualifier("inbox")
  @ConfigurationProperties(prefix = "acme.mcp.inbox")
  DataSourceProperties inboxDataSourceProperties() {
    return new DataSourceProperties();
  }

  @Bean
  @Qualifier("inbox")
  DataSource inboxDataSource(@Qualifier("inbox") DataSourceProperties properties) {
    return properties.initializeDataSourceBuilder().build();
  }
}
