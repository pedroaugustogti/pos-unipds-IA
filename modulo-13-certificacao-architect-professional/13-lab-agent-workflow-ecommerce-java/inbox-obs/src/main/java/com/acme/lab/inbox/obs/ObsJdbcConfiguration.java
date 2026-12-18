package com.acme.lab.inbox.obs;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
@ConditionalOnProperty(prefix = "acme.obs", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ObsJdbcConfiguration {

  @Bean
  @Qualifier("obsDataSource")
  DataSource obsDataSource(ObsProperties properties) {
    HikariDataSource ds = new HikariDataSource();
    ds.setJdbcUrl(properties.jdbcUrl());
    ds.setUsername(properties.username());
    ds.setPassword(properties.password());
    ds.setMaximumPoolSize(4);
    return ds;
  }

  @Bean
  @Qualifier("obsJdbcTemplate")
  JdbcTemplate obsJdbcTemplate(@Qualifier("obsDataSource") DataSource dataSource) {
    return new JdbcTemplate(dataSource);
  }
}