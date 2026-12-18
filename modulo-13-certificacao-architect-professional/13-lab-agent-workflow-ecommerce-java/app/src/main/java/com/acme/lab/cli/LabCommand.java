package com.acme.lab.cli;

/** Um modo de execução exposto na CLI do módulo app. */
public interface LabCommand {

  /** Nome curto para logs (ex.: {@code case}, {@code harness}). */
  String name();

  boolean supports(CliArguments arguments);

  int execute(CliArguments arguments) throws Exception;
}