package com.eventtix.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class SchemaInitializer implements ApplicationRunner {
  private final JdbcTemplate jdbcTemplate;

  public SchemaInitializer(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public void run(ApplicationArguments args) {
    jdbcTemplate.execute(
        """
        CREATE TABLE IF NOT EXISTS ticket_order_history (
          id BIGINT AUTO_INCREMENT PRIMARY KEY,
          order_id BIGINT NOT NULL,
          quantity_before INT NOT NULL,
          quantity_after INT NOT NULL,
          added_tickets INT NOT NULL,
          fee INT NOT NULL,
          added_date DATE NOT NULL,
          CONSTRAINT fk_ticket_order_history_order FOREIGN KEY (order_id) REFERENCES ticket_orders(id)
        )
        """);
  }
}
