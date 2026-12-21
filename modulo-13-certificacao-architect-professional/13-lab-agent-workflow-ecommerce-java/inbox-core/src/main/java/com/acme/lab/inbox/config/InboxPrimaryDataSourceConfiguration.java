package com.acme.lab.inbox.config;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Com {@code obsDataSource} no classpath, o auto-config do {@code spring.datasource} desliga — JPA
 * herdava só o OBS ({@code ecommerce_obs}). Inbox ({@code ecommerce_inbox}) precisa ser {@link Primary}.
 */
@Configuration
@ConditionalOnClass(DataSource.class)
public class InboxPrimaryDataSourceConfiguration {

  @Bean
  @Primary
  @Qualifier("inbox")
  @ConfigurationProperties("spring.datasource")
  DataSourceProperties inboxDataSourceProperties() {
    return new DataSourceProperties();
  }

  @Bean
  @Primary
  @Qualifier("inboxDataSource")
  DataSource inboxDataSource(@Qualifier("inbox") DataSourceProperties properties) {
    return properties.initializeDataSourceBuilder().build();
  }
}