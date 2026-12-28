package com.acme.ecommerce.mcp.delivery.service;

import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Registro de atraso de entrega (lab, sem persistência ainda). Subgrupo delivery. */
@Service
public class DeliveryReportService {

  private static final Logger log = LoggerFactory.getLogger(DeliveryReportService.class);

  public Map<String, Object> recordDelay(String orderId, String claimantEmail, String notes) {
    Map<String, Object> out = new HashMap<>();
    out.put("ok", true);
    out.put("order_id", orderId);
    out.put("case_id", "LAB-DELAY-" + orderId);
    out.put("status", "recorded");
    out.put("notes", notes != null ? notes : "");
    log.info("report_delivery_delay order_id={}", orderId);
    return out;
  }
}
