package com.acme.lab.caseflow;

import java.io.IOException;

/** Porta: inbox lead mode → runner monolítico sem acoplar consumer ao wiring interno. */
public interface LeadTriagePort {

  CaseRunReport runMimeContent(String mimeContent, String labelForLog) throws IOException;
}