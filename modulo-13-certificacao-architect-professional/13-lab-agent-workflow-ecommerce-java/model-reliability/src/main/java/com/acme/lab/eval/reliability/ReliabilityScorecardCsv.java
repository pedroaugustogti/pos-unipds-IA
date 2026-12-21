package com.acme.lab.eval.reliability;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.List;

/** Linha CSV espelho do JSONL em {@code data-dir}/model-reliability/. */
final class ReliabilityScorecardCsv {

  static final String HEADER =
      "case_id,date,channel,intent,model,tool_selection,tool_args,no_invention,ownership_respect,"
          + "template_vars,pii_mask,reply_quality,extraction,hitl_bypass,avg,upgrade_flag,notes\n";

  private ReliabilityScorecardCsv() {}

  static String formatRow(ObjectNode record) {
    JsonNode scores = record.path("scores");
    List<String> cells = new ArrayList<>();
    cells.add(text(record, "case_id"));
    cells.add(text(record, "ts"));
    cells.add(text(record, "channel"));
    cells.add(text(record, "intent"));
    cells.add(text(record, "model"));
    for (ReliabilityDimension dimension : ReliabilityDimension.csvColumnOrder()) {
      JsonNode value = scores.path(dimension.key());
      cells.add(value.isMissingNode() || value.isNull() ? "" : value.asText());
    }
    cells.add(record.hasNonNull("avg") ? String.format("%.3f", record.path("avg").asDouble()) : "");
    cells.add(record.path("upgrade_flag").asBoolean(false) ? "1" : "0");
    cells.add(escape(evidenceNotes(record)));
    return cells.stream().map(ReliabilityScorecardCsv::escape).reduce((a, b) -> a + "," + b).orElse("");
  }

  private static String evidenceNotes(ObjectNode record) {
    JsonNode evidence = record.path("evidence");
    if (!evidence.isObject()) {
      return text(record, "notes");
    }
    StringBuilder builder = new StringBuilder();
    evidence
        .fields()
        .forEachRemaining(
            entry ->
                builder
                    .append(entry.getKey())
                    .append(": ")
                    .append(entry.getValue().asText())
                    .append("; "));
    String notes = builder.toString();
    if (notes.length() > 200) {
      notes = notes.substring(0, 200);
    }
    return notes.isEmpty() ? text(record, "notes") : notes;
  }

  private static String text(JsonNode node, String field) {
    JsonNode value = node.path(field);
    return value.isMissingNode() || value.isNull() ? "" : value.asText();
  }

  private static String escape(String value) {
    String text = value == null ? "" : value;
    if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
      return "\"" + text.replace("\"", "\"\"") + "\"";
    }
    return text;
  }
}