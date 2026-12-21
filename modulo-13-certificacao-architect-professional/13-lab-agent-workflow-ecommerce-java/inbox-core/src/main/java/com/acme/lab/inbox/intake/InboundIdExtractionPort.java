package com.acme.lab.inbox.intake;

/** Extrai order_id / customer_id do inbound com LLM (implementação no consumer). */
public interface InboundIdExtractionPort {

  InboundIdExtractionResult extract(InboundIdExtractionRequest request);
}