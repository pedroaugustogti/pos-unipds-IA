package com.acme.lab.hooks.callback;

import com.acme.lab.hooks.chain.ToolHookChain;
import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.hooks.observe.ToolInvocationTraceHook;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.ToolCallback;


public final class HookedToolCallbacks {

  private HookedToolCallbacks() {}

  public static ToolCallback[] wrap(
      ToolCallback[] inner, ToolHookChain hookChain, ToolExecutionContext context) {
    if (inner == null || inner.length == 0) {
      return new ToolCallback[0];
    }
    ToolExecutionContext ctx = context != null ? context : ToolExecutionContext.defaults();
    List<ToolCallback> out = new ArrayList<>(inner.length);
    for (ToolCallback delegate : inner) {
      out.add(new HookedToolCallback(delegate, hookChain, ctx));
    }
    return out.toArray(ToolCallback[]::new);
  }

  private static final class HookedToolCallback implements ToolCallback {

    private static final Logger log = LoggerFactory.getLogger(HookedToolCallback.class);

    private final ToolCallback delegate;
    private final ToolHookChain hookChain;
    private final ToolExecutionContext context;

    private HookedToolCallback(
        ToolCallback delegate, ToolHookChain hookChain, ToolExecutionContext context) {
      this.delegate = delegate;
      this.hookChain = hookChain;
      this.context = context;
    }

    @Override
    public ToolDefinition getToolDefinition() {
      return delegate.getToolDefinition();
    }

    @Override
    public String call(String toolInput) {
      String name = getToolDefinition().name();
      var denied = hookChain.runBefore(name, toolInput, context);
      if (denied.isPresent()) {
        if (context.toolTraces().isCollecting()) {
          context.toolTraces().record(name, toolInput, denied.get());
        }
        log.warn(
            "tool_hook_denied emailId={} name={} reason={}",
            context.emailId() != null ? context.emailId() : "-",
            ToolInvocationTraceHook.shortName(name),
            ToolInvocationTraceHook.shortName(denied.get()));
        return denied.get();
      }
      log.debug(
          "tool_hook_invoke emailId={} name={}",
          context.emailId() != null ? context.emailId() : "-",
          ToolInvocationTraceHook.shortName(name));
      String result = delegate.call(toolInput);
      return hookChain.runAfter(name, toolInput, result, context);
    }
  }
}