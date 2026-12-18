package com.acme.lab.cli;

import java.util.Arrays;
import java.util.Optional;

/** Parser de flags da linha de comando. */
public final class CliArguments {

  private final String[] args;

  public CliArguments(String[] args) {
    this.args = args != null ? args : new String[0];
  }

  public String[] raw() {
    return args;
  }

  public boolean isEmpty() {
    return args.length == 0;
  }

  public boolean hasFlag(String flag) {
    return flagValue(flag).isPresent();
  }

  /** `--flag` seguido de valor ou `--flag=valor`. */
  public Optional<String> flagValue(String flag) {
    String prefix = flag + "=";
    for (int i = 0; i < args.length; i++) {
      if (args[i].equals(flag) && i + 1 < args.length) {
        return Optional.of(args[i + 1]);
      }
      if (args[i].startsWith(prefix)) {
        return Optional.of(args[i].substring(prefix.length()));
      }
    }
    return Optional.empty();
  }

  public Optional<String> casePath() {
    return flagValue("--case").or(() -> prefixedValue("--case="));
  }

  public int intOption(String flag, int defaultValue) {
    return flagValue(flag).map(Integer::parseInt).orElse(defaultValue);
  }

  public String requireFlag(String flag) {
    return flagValue(flag)
        .filter(value -> !value.isBlank())
        .orElseThrow(() -> new IllegalArgumentException("flag obrigatória: " + flag));
  }

  public static boolean harnessDryRunEnabled(String[] args) {
    CliArguments cli = new CliArguments(args);
    if (cli.hasFlag("--live")) {
      return true;
    }
    String env = System.getenv("HARNESS_DRY_RUN");
    return "1".equals(env) || "true".equalsIgnoreCase(env);
  }

  @Override
  public String toString() {
    return Arrays.toString(args);
  }

  private Optional<String> prefixedValue(String prefix) {
    for (String arg : args) {
      if (arg.startsWith(prefix)) {
        return Optional.of(arg.substring(prefix.length()));
      }
    }
    return Optional.empty();
  }
}