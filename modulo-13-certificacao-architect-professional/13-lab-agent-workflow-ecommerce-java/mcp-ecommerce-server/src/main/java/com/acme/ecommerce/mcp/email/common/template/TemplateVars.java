package com.acme.ecommerce.mcp.email.common.template;

import com.acme.ecommerce.mcp.email.common.format.TemplateText;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** DTO mutável de {@code template_vars} — renderer continua recebendo {@link #toMap()}. */
public final class TemplateVars {

  private final Map<String, Object> values = new LinkedHashMap<>();

  public static TemplateVars fromMap(Map<String, Object> source) {
    TemplateVars vars = new TemplateVars();
    if (source == null) {
      return vars;
    }
    source.forEach(vars::putIncoming);
    return vars;
  }

  public TemplateVars copy() {
    TemplateVars copy = new TemplateVars();
    copy.values.putAll(values);
    return copy;
  }

  public String get(TemplateVar var) {
    return get(var.key());
  }

  public String get(String key) {
    return TemplateText.text(values.get(key));
  }

  public boolean isBlank(TemplateVar var) {
    return isBlankKey(var.key());
  }

  public boolean isBlankKey(String key) {
    return TemplateText.text(values.get(key)) == null;
  }

  public void putIfAbsent(TemplateVar var, String value) {
    putIfAbsent(var.key(), value);
  }

  public void putIfAbsent(String key, String value) {
    if (values.containsKey(key)) {
      return;
    }
    putIfPresentText(key, value);
  }

  public void putIfBlank(TemplateVar var, String value) {
    putIfBlank(var.key(), value);
  }

  public void putIfBlank(String key, String value) {
    if (!isBlankKey(key)) {
      return;
    }
    putIfPresentText(key, value);
  }

  public void removeAll(Collection<String> keys) {
    keys.forEach(values::remove);
  }

  public Map<String, Object> toMap() {
    return new LinkedHashMap<>(values);
  }

  private void putIncoming(String key, Object value) {
    if (key == null) {
      return;
    }
    String text = TemplateText.text(value);
    if (text != null) {
      values.put(key, text);
      return;
    }
    if (value != null && TemplateVar.fromKey(key) == null) {
      values.put(key, value);
    }
  }

  private void putIfPresentText(String key, String value) {
    String text = TemplateText.text(value);
    if (text != null) {
      values.put(key, text);
    }
  }
}
