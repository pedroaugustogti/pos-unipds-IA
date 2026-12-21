package com.acme.lab.agent;

import com.acme.lab.config.LabProperties;
import org.springframework.stereotype.Component;

/** {@code maxTurns} via {@code acme.lab.router-max-turns} (ex-{@code lab/config/router.json}). */
@Component
public class RouterProfile {

  private final int maxTurns;

  public RouterProfile(LabProperties labProperties) {
    this.maxTurns = labProperties.routerMaxTurns();
  }

  public int maxTurns() {
    return maxTurns;
  }
}