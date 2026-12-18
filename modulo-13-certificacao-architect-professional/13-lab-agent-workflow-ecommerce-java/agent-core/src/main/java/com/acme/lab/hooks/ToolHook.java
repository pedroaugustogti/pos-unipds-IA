package com.acme.lab.hooks;

import java.util.Optional;

public interface ToolHook {

  default Optional<String> beforeCall(
      String toolName, String toolInputJson, ToolExecutionContext context) {
    return Optional.empty();
  }

  default String afterCall(
      String toolName, String toolInputJson, String result, ToolExecutionContext context) {
    return result;
  }
}