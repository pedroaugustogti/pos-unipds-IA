package com.acme.lab.hooks.model;

/** Uma chamada MCP observada (input/result truncados no collector). */
public record ToolInvocationRecord(String name, Boolean ok, String input, String result) {}