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

  /**
   * {@code lookup_order} determinístico antes da triagem (pelas tools do router, com os hooks). O
   * número do pedido vem do brief (extração já existente). Sem pedido identificado devolve null.
   */
  String preLookupOrder(InboxEmailEntity email, TriageBrief brief, ToolCallback[] tools)
      throws Exception {
    RouterTriagePrompts.RouterCaseJson caseJson = RouterTriagePrompts.RouterCaseJson.from(brief);
    String orderId = caseJson.orderId();
    String from = caseJson.fromEmail();
    if (orderId == null || orderId.isBlank() || from == null || from.isBlank()) {
      log.info("pre_lookup_skipped emailId={} reason=order_or_sender_missing", email.getId());
      return null;
    }
    ToolCallback lookup =
        java.util.Arrays.stream(tools)
            .filter(t -> "lookup_order".equals(t.getToolDefinition().name()))
            .findFirst()
            .orElse(null);
    if (lookup == null) {
      log.warn("pre_lookup_no_lookup_order_tool emailId={}", email.getId());
      return null;
    }
    String args = objectMapper.writeValueAsString(java.util.Map.of("order_id", orderId, "claimant_email", from));
    String result = lookup.call(args);
    log.info("pre_lookup_order emailId={} orderId={}", email.getId(), orderId);
    return result;
  }

  /**
   * E-mail padrão pedindo o número do pedido (template support-missing-order, texto fixo). Envio pela
   * tool send_email do MCP, sem LLM. Caso fica em IN_PROCESS até o cliente responder com o número.
   */
  TriageOutcome sendMissingOrderNumberReply(
      InboxEmailEntity email,
      TriageBrief brief,
      ToolCallback[] raw,
      ToolExecutionContext ctx,
      PromptInjectionGuard.ScanResult gate)
      throws Exception {
    String eid = email.getId().toString();
    String from = RouterTriagePrompts.RouterCaseJson.from(brief).fromEmail();
    ToolCallback send =
        java.util.Arrays.stream(toolCallbackFactory.forRole(AgentRole.ROUTER, raw, ctx))
            .filter(t -> "send_email".equals(t.getToolDefinition().name()))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("send_email indisponível no MCP"));
    String templateVars = objectMapper.writeValueAsString(java.util.Map.of("case_id", eid));
    String args =
        objectMapper.writeValueAsString(
            java.util.Map.of(
                "to", from,
                "template", "support-missing-order",
                "email_id", eid,
                "idempotency_key", "missing-order:" + eid + ":" + brief.replyCount(),
                "template_vars", templateVars));
    com.fasterxml.jackson.databind.JsonNode reply = objectMapper.readTree(send.call(args));
    if (!reply.path("ok").asBoolean(false)) {
      throw new IllegalStateException("missing_order_reply_failed emailId=" + eid + " reply=" + reply);
    }
    log.info("missing_order_reply_sent emailId={}", eid);

    TriageRoutePayload route =
        new RouterTriageRouteBuilder()
            .model(labProperties.leadModel())
            .intent(brief.intent())
            .resolved(false)
            .sendEmailOk(true)
            .toolsCalled(List.of("send_email"))
            .summary("order_number_missing_standard_reply")
            .build();
    TriageDocument document =
        TriageDocument.fromBrief(brief)
            .withIntent(brief.intent())
            .withGuardrail(
                new TriageGuardrail("prompt_injection_gate", false, List.of(), gate.scannedChars()))
            .withStatus(TriageAttendanceResolution.IN_PROCESS.toAttendanceStatus().name())
            .withRoute(route);
    return TriageOutcome.of(document, TriageAttendanceResolution.IN_PROCESS);
  }

  static String preLookupBlock(String preLookup) {
    if (preLookup == null || preLookup.isBlank()) {
      return "";
    }
    return "\n\npre_lookup_order (lookup_order já executado pelo sistema; NÃO chame lookup_order de novo):\n"
        + preLookup;
  }

  public TriageOutcome triage(InboxEmailEntity email, PromptInjectionGuard.ScanResult gate)
      throws Exception {
    TriageBrief brief = triageBriefAssembler.build(email);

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

    // Sem número do pedido no e-mail: resposta padrão ao cliente, sem LLM e sem triagem.
    if (RouterTriagePrompts.RouterCaseJson.from(brief).orderId() == null
        || RouterTriagePrompts.RouterCaseJson.from(brief).orderId().isBlank()) {
      return sendMissingOrderNumberReply(email, brief, raw, ctx, gate);
    }

    // lookup_order roda antes de qualquer decisão do modelo: a triagem parte do pedido identificado.
    String preLookup = preLookupOrder(email, brief, tools);

    // Reembolso não é decidido pelo router: vai ao lead, que passa pelo gate HITL
    // (até R$ 100 executa; acima disso vira AWAITING_APPROVAL).
    if (TriageResolutionPolicy.isRefund(brief.intent())) {
      log.info("router_refund_to_lead emailId={}", email.getId());
      return leadTriage.triage(email, gate, preLookup);
    }
    String system =
        new ClassPathResource("prompts/router-system.md").getContentAsString(StandardCharsets.UTF_8);
    String user =
        RouterTriagePrompts.userMessage(brief, objectMapper) + preLookupBlock(preLookup);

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