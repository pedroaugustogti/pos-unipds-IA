package com.acme.lab.inbox.consumer.triage;

import com.acme.lab.caseflow.CaseRunReport;
import com.acme.lab.caseflow.LeadResult;
import com.acme.lab.caseflow.LeadTriagePort;
import com.acme.lab.caseflow.dto.LeadOutcome;
import com.acme.lab.config.LabProperties;
import com.acme.lab.eval.reliability.ModelReliabilityService;
import com.acme.lab.eval.reliability.RouterReliabilityScorer;
import com.acme.lab.eval.reliability.RouterToolCall;
import com.acme.lab.inbox.consumer.reliability.ReliabilityTriageBriefMapper;
import com.acme.lab.inbox.domain.triage.RouteReliabilitySnapshot;
import com.acme.lab.inbox.domain.triage.TriageToolInvocation;
import com.acme.lab.inbox.intake.PromptInjectionGuard;
import com.acme.lab.inbox.intake.TriageBriefBuilder;
import com.acme.lab.inbox.domain.triage.LeadCaseSnapshot;
import com.acme.lab.inbox.domain.triage.TriageDocument;
import com.acme.lab.inbox.domain.triage.TriageFocus;
import com.acme.lab.inbox.domain.triage.TriageGuardrail;
import com.acme.lab.inbox.domain.triage.TriageGuardrailMatch;
import com.acme.lab.inbox.domain.TriageAttendanceResolution;
import com.acme.lab.inbox.domain.TriageResolutionPolicy;
import com.acme.lab.inbox.domain.triage.TriageOutcome;
import com.acme.lab.inbox.domain.triage.TriageRoutePayload;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class InboxLeadTriageService {

  private final LeadTriagePort leadTriagePort;
  private final LabProperties labProperties;
  private final ModelReliabilityService reliabilityService;

  public InboxLeadTriageService(
      LeadTriagePort leadTriagePort,
      LabProperties labProperties,
      ModelReliabilityService reliabilityService) {
    this.leadTriagePort = leadTriagePort;
    this.labProperties = labProperties;
    this.reliabilityService = reliabilityService;
  }

  public TriageOutcome triage(InboxEmailEntity email, PromptInjectionGuard.ScanResult gate)
      throws Exception {
    return triage(email, gate, null);
  }

  /** {@code preLookup} = resultado do lookup_order feito pelo sistema antes do lead. */
  public TriageOutcome triage(
      InboxEmailEntity email, PromptInjectionGuard.ScanResult gate, String preLookup)
      throws Exception {
    UUID emailId = email.getId();
    String base = email.getContent() != null ? email.getContent() : "";
    String content = base + InboxRouterTriageService.preLookupBlock(preLookup);
    CaseRunReport report = leadTriagePort.runMimeContent(content, emailId.toString());
    LeadResult result = report.result();
    if (result == null) {
      throw new IllegalStateException("lead JSON missing or invalid for emailId=" + emailId);
    }

    String emailText = email.getContentExtract() != null ? email.getContentExtract() : email.getContent();
    boolean refundIntent =
        TriageResolutionPolicy.isRefund(TriageBriefBuilder.classifyIntent(emailText));
    TriageAttendanceResolution resolution = resolutionOf(result, refundIntent);
    TriageDocument document = buildLeadDocument(email, report, gate, resolution);
    return TriageOutcome.of(document, resolution);
  }

  /** hitl_pending → AWAITING_APPROVAL; auto_refund só fecha com refund_id ({@link TriageResolutionPolicy}). */
  static TriageAttendanceResolution resolutionOf(LeadResult result, boolean refundIntent) {
    return TriageResolutionPolicy.forLead(
        result.outcome() != null ? result.outcome().name() : null,
        result.replyDrafted(),
        result.refundId(),
        refundIntent);
  }

  private TriageDocument buildLeadDocument(
      InboxEmailEntity email,
      CaseRunReport report,
      PromptInjectionGuard.ScanResult gate,
      TriageAttendanceResolution resolution) {
    boolean resolved = resolution == TriageAttendanceResolution.RESOLVED;
    LeadResult result = report.result();
    TriageFocus focus =
        new TriageFocus("initial", null, preview(email.getContentExtract(), 400), null);
    TriageGuardrail guardrail =
        new TriageGuardrail("prompt_injection_gate", false, List.of(), gate.scannedChars());

    String summary = report.rawAssistantText();
    if (summary != null && summary.length() > 2000) {
      summary = summary.substring(0, 2000);
    }

    LeadCaseSnapshot lead =
        new LeadCaseSnapshot(
            result.outcome().name(),
            result.orderId(),
            result.refundId(),
            result.amountCents(),
            result.replyDrafted());

    List<TriageToolInvocation> toolInvocations =
        report.toolInvocations().stream().map(TriageToolInvocationMapper::from).toList();
    List<String> toolsCalled =
        toolInvocations.stream().map(TriageToolInvocation::name).distinct().toList();
    String intent = intentFromOutcome(result);

    RouteReliabilitySnapshot reliability = null;
    try {
      List<RouterToolCall> toolRows = TriageToolInvocationMapper.toRouterToolCalls(toolInvocations);
      RouterReliabilityScorer.RouteView routeView =
          new RouterReliabilityScorer.RouteView(
              intent,
              summary,
              false,
              toolInvocations.stream().anyMatch(t -> "send_email".equals(t.name()) && Boolean.TRUE.equals(t.ok())),
              resolved,
              labProperties.leadModel(),
              toolsCalled);
      RouterReliabilityScorer.Result scored =
          reliabilityService.recordInboxLead(
              ReliabilityTriageBriefMapper.from(email.getId().toString(), intent, email.getContentExtract()),
              routeView,
              toolRows,
              labProperties.leadModel());
      reliability =
          new RouteReliabilitySnapshot(scored.average(), scored.upgradeFlag(), scored.channel());
    } catch (Exception ignored) {
      // reliability é best-effort no inbox lead
    }

    TriageRoutePayload route =
        new TriageRoutePayload(
            "lead",
            null,
            null,
            labProperties.leadModel(),
            intent,
            resolved,
            null,
            toolsCalled,
            null,
            report.subtype(),
            report.durationMs(),
            report.turnUsage() != null ? report.turnUsage().size() : null,
            null,
            summary != null ? summary : "",
            reliability,
            toolInvocations,
            lead);

    return new TriageDocument(
        email.getId().toString(),
        resolution.toAttendanceStatus().name(),
        null,
        focus,
        null,
        null,
        null,
        null,
        null,
        null,
        guardrail,
        route,
        null);
  }

  public static TriageOutcome blockedBrief(UUID emailId, PromptInjectionGuard.ScanResult gate) {
    TriageDocument document =
        new TriageDocument(
            emailId.toString(),
            "CANCELLED",
            null,
            new TriageFocus("initial", null, "[blocked: prompt_injection]", null),
            null,
            null,
            null,
            null,
            null,
            null,
            new TriageGuardrail(
                "prompt_injection_gate",
                true,
                gate.matches().stream().map(InboxLeadTriageService::toGuardrailMatch).toList(),
                gate.scannedChars()),
            new TriageRoutePayload(
                null, true, "prompt_injection_blocked", null, null, null, null, null, null, null,
                null, null, null, null, null, null, null),
            null);
    return TriageOutcome.of(document, TriageAttendanceResolution.CANCELLED);
  }

  private static TriageGuardrailMatch toGuardrailMatch(PromptInjectionGuard.Match match) {
    return new TriageGuardrailMatch(match.id(), match.rule(), match.excerpt());
  }

  private static String intentFromOutcome(LeadResult result) {
    if (result == null || result.outcome() == null) {
      return "other";
    }
    return switch (result.outcome()) {
      case auto_refund, hitl_pending -> "refund";
      case needs_info -> "order_inquiry";
      default -> "other";
    };
  }

  private static String preview(String text, int max) {
    if (text == null) {
      return "";
    }
    return text.length() <= max ? text : text.substring(0, max);
  }
}