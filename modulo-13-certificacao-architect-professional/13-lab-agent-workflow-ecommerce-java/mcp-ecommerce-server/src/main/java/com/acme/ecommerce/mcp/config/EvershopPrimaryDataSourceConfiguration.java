package com.acme.ecommerce.mcp.config;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * {@link InboxDataSourceConfiguration} registra {@code inboxDataSource} — sem {@link Primary}, o
 * auto-config do {@code spring.datasource} some e o JPA herdava inbox ({@code ecommerce_inbox}).
 */
@Configuration
public class EvershopPrimaryDataSourceConfiguration {

  @Bean
  @Primary
  @Qualifier("evershop")
  @ConfigurationProperties("spring.datasource")
  DataSourceProperties evershopDataSourceProperties() {
    return new DataSourceProperties();
  }

  @Bean
  @Primary
  @Qualifier("evershopDataSource")
  DataSource evershopDataSource(@Qualifier("evershop") DataSourceProperties properties) {
    return properties.initializeDataSourceBuilder().build();
  }
}