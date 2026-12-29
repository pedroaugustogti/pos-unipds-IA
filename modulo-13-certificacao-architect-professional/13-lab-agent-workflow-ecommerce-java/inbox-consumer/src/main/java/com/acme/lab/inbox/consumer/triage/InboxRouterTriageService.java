package com.acme.lab.inbox.consumer.triage;

import com.acme.lab.agent.RouterTriageEngine;
import com.acme.lab.agent.toolloop.model.ToolLoopResult;
import com.acme.lab.config.LabProperties;
import com.acme.lab.eval.reliability.ModelReliabilityService;
import com.acme.lab.eval.reliability.RouterReliabilityScorer;
import com.acme.lab.eval.reliability.RouterToolCall;
import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.inbox.consumer.reliability.ReliabilityTriageBriefMapper;
import com.acme.lab.inbox.domain.triage.RouteReliabilitySnapshot;
import com.acme.lab.inbox.domain.triage.TriageBrief;
import com.acme.lab.inbox.domain.triage.TriageDocument;
import com.acme.lab.inbox.domain.triage.TriageGuardrail;
import com.acme.lab.inbox.domain.triage.TriageToolInvocation;
import com.acme.lab.inbox.domain.TriageAttendanceResolution;
import com.acme.lab.inbox.domain.SupportReplyTemplatePolicy;
import com.acme.lab.inbox.domain.TriageResolutionPolicy;
import com.acme.lab.inbox.domain.triage.TriageOutcome;
import com.acme.lab.inbox.domain.triage.TriageRoutePayload;
import com.acme.lab.inbox.intake.PromptInjectionGuard;
import com.acme.lab.inbox.obs.InboxPipelineEventService;
import com.acme.lab.inbox.obs.events.PipelineEventPayload;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import com.acme.lab.observability.llm.UsageTotals;
import com.acme.lab.policy.AgentRole;
import com.acme.lab.policy.ToolCallbackFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/** Paridade {@code agent-router.mjs} via {@link RouterTriageEngine}. */
@Service
public class InboxRouterTriageService {

  private static final Logger log = LoggerFactory.getLogger(InboxRouterTriageService.class);

  private static final Pattern INTENT_LINE =
      Pattern.compile(
          "(?:^|\\n)\\s*(?:[-*]\\s*)?intent\\s*[:\\-–]\\s*\\*?\\*?(refund|payment_status|order_inquiry|delivery_delay|product_issue|other)\\b",
          Pattern.CASE_INSENSITIVE);
  private static final Pattern RESOLVED_YES =
      Pattern.compile(
          "\\bresolved\\s*[:\\-–]\\s*(?:\\*\\*)?\\s*yes\\b", Pattern.CASE_INSENSITIVE);

  private final RouterTriageEngine routerTriageEngine;
  private final ObjectMapper objectMapper;
  private final LabProperties labProperties;
  private final Optional<SyncMcpToolCallbackProvider> mcpTools;
  private final ToolCallbackFactory toolCallbackFactory;
  private final TriageBriefAssembler triageBriefAssembler;
  private final ModelReliabilityService reliabilityService;
  private final InboxPipelineEventService pipelineEvents;
  private final InboxLeadTriageService leadTriage;

  public InboxRouterTriageService(
      RouterTriageEngine routerTriageEngine,
      ObjectMapper objectMapper,
      LabProperties labProperties,
      Optional<SyncMcpToolCallbackProvider> mcpTools,
      ToolCallbackFactory toolCallbackFactory,
      TriageBriefAssembler triageBriefAssembler,
      ModelReliabilityService reliabilityService,
      InboxPipelineEventService pipelineEvents,
      InboxLeadTriageService leadTriage) {
    this.routerTriageEngine = routerTriageEngine;
    this.objectMapper = objectMapper;
    this.labProperties = labProperties;
    this.mcpTools = mcpTools;
    this.toolCallbackFactory = toolCallbackFactory;
    this.triageBriefAssembler = triageBriefAssembler;
    this.reliabilityService = reliabilityService;
    this.pipelineEvents = pipelineEvents;
    this.leadTriage = leadTriage;
  }

  public TriageOutcome triage(InboxEmailEntity email, PromptInjectionGuard.ScanResult gate)
      throws Exception {
    TriageBrief brief = triageBriefAssembler.build(email);
    // Reembolso não é decidido pelo router: vai ao lead, que passa pelo gate HITL
    // (até R$ 100 executa; acima disso vira AWAITING_APPROVAL).
    if (TriageResolutionPolicy.isRefund(brief.intent())) {
      log.info("router_refund_to_lead emailId={}", email.getId());
      return leadTriage.triage(email, gate);
    }
    String system =
        new ClassPathResource("prompts/router-system.md").getContentAsString(StandardCharsets.UTF_8);
    String user = RouterTriagePrompts.userMessage(brief, objectMapper);

    ToolCallback[] raw =
        mcpTools
            .map(SyncMcpToolCallbackProvider::getToolCallbacks)
            .orElseGet(() -> new ToolCallback[0]);

    ToolExecutionContext ctx = ToolExecutionContext.forRouter(email.getId().toString());
    ToolCallback[] tools =
        SendEmailTemplateGuard.enforce(
            toolCallbackFactory.forRole(AgentRole.ROUTER, raw, ctx),
            SupportReplyTemplatePolicy.requiredTemplate(brief.intent()),
            objectMapper,
            email.getId().toString());
    if (tools.length == 0) {
      log.warn("Router sem MCP; suba lab-ecommerce-mcp-server (profile http) e mcp-remote no consumer");
    }

    String focusKind = brief.focus() != null ? brief.focus().kind() : null;
    String routeModelHint = labProperties.leadModel();
    pipelineEvents.modelRouteStart(
        email.getId(),
        new PipelineEventPayload.ModelRouteStart(
            focusKind, routeModelHint, labProperties.maxToolTurns(), tools.length));

    log.info(
        "model_route_start emailId={} intent={} tools={}",
        email.getId(),
        brief.intent(),
        tools.length);

    long t0 = System.currentTimeMillis();
    ToolLoopResult loop = routerTriageEngine.route(system, user, tools);
    String summary = loop.finalText();
    long durationMs = System.currentTimeMillis() - t0;

    String intent = parseIntent(summary);
    if (intent == null && brief.intent() != null) {
      intent = brief.intent();
    }
    boolean resolved = RESOLVED_YES.matcher(summary != null ? summary : "").find();
    List<TriageToolInvocation> toolInvocations =
        ctx.toolTraces().snapshot().stream().map(TriageToolInvocationMapper::from).toList();
    List<String> toolsCalled =
        toolInvocations.isEmpty()
            ? collectToolsCalled(loop)
            : toolInvocations.stream().map(TriageToolInvocation::name).distinct().toList();
    boolean sendEmailOk = inferSendEmailOk(toolInvocations, toolsCalled, resolved, summary);
    // Status pelo que aconteceu: "resolved: yes" escrito pelo modelo não fecha o caso, e refund
    // (que o router não executa) espera ação humana. Intent de refund vale se o brief OU o modelo
    // classificou assim, para um pedido de reembolso nunca fechar por engano.
    String resolutionIntent = TriageResolutionPolicy.isRefund(brief.intent()) ? "refund" : intent;
    TriageAttendanceResolution resolution =
        TriageResolutionPolicy.forRouter(resolutionIntent, sendEmailOk);
    boolean caseResolved = resolution == TriageAttendanceResolution.RESOLVED;
    String routeModel = RouterTriageRouteBuilder.resolveRouteModel(loop);

    TriageGuardrail guardrail =
        new TriageGuardrail("prompt_injection_gate", false, List.of(), gate.scannedChars());

    TriageRoutePayload route =
        new RouterTriageRouteBuilder()
            .model(routeModel.isBlank() ? labProperties.leadModel() : routeModel)
            .intent(intent)
            .resolved(caseResolved)
            .sendEmailOk(sendEmailOk)
            .toolsCalled(toolsCalled)
            .tools(toolInvocations)
            .loop(loop, durationMs)
            .summary(summary)
            .build();

    TriageDocument document =
        TriageDocument.fromBrief(brief)
            .withIntent(intent)
            .withGuardrail(guardrail)
            .withStatus(resolution.toAttendanceStatus().name())
            .withRoute(route);

    try {
      RouterReliabilityScorer.RouteView routeView =
          new RouterReliabilityScorer.RouteView(
              intent, route.summary(), false, sendEmailOk, caseResolved, route.model(), toolsCalled);
      List<RouterToolCall> toolRows =
          toolInvocations.isEmpty()
              ? toolsCalled.stream().map(RouterToolCall::nameOnly).toList()
              : TriageToolInvocationMapper.toRouterToolCalls(toolInvocations);
      RouterReliabilityScorer.Result reliability =
          reliabilityService.recordRouterConsume(
              ReliabilityTriageBriefMapper.from(brief, intent),
              routeView,
              toolRows,
              labProperties.leadModel());
      route =
          new RouterTriageRouteBuilder()
              .model(route.model())
              .intent(route.intent())
              .resolved(route.resolved())
              .sendEmailOk(route.sendEmailOk())
              .toolsCalled(route.toolsCalled())
              .tools(route.tools())
              .loop(loop, durationMs)
              .summary(route.summary())
              .reliability(
                  new RouteReliabilitySnapshot(
                      reliability.average(), reliability.upgradeFlag(), reliability.channel()))
              .build();
      document = document.withRoute(route);
    } catch (Exception e) {
      log.warn("model_reliability_failed emailId={}", email.getId(), e);
    }

    UsageTotals usage =
        loop.usageTotals() != null ? loop.usageTotals() : UsageTotals.fromTurns(loop.turnUsage());
    pipelineEvents.modelRouteDone(
        email.getId(),
        new PipelineEventPayload.ModelRouteDone(
            intent,
            toolsCalled,
            loop.toolRounds(),
            usage.inputTokens(),
            usage.outputTokens(),
            usage.cacheReadInputTokens(),
            usage.cacheCreationInputTokens(),
            sendEmailOk,
            caseResolved,
            route.model(),
            durationMs));

    log.info(
        "model_route_done emailId={} intent={} resolved={} toolRounds={} llmTurns={} toolsCalled={} stopReason={} subtype={} problems={} durationMs={}",
        email.getId(),
        intent,
        caseResolved,
        loop.toolRounds(),
        loop.turnUsage() != null ? loop.turnUsage().size() : 0,
        toolsCalled,
        loop.stopReason(),
        loop.subtype(),
        loop.problems(),
        durationMs);

    return TriageOutcome.of(document, resolution);
  }

  private static boolean inferSendEmailOk(
      List<TriageToolInvocation> invocations,
      List<String> toolsCalled,
      boolean resolved,
      String summary) {
    boolean sendOk =
        invocations.stream()
            .anyMatch(
                t ->
                    "send_email".equals(RouterToolCall.shortTool(t.name()))
                        && Boolean.TRUE.equals(t.ok()));
    if (sendOk || !invocations.isEmpty()) {
      // Com rastro real de tools, só ele vale (o texto do modelo não prova envio).
      return sendOk;
    }
    return summary != null && summary.toLowerCase().contains("\"status\":\"sent\"");
  }

  private static List<String> collectToolsCalled(ToolLoopResult loop) {
    if (loop.turnUsage() == null) {
      return List.of();
    }
    return loop.turnUsage().stream().flatMap(t -> t.toolsCalled().stream()).distinct().toList();
  }

  private static String parseIntent(String text) {
    if (text == null) {
      return null;
    }
    Matcher m = INTENT_LINE.matcher(text);
    return m.find() ? m.group(1).toLowerCase() : null;
  }
}