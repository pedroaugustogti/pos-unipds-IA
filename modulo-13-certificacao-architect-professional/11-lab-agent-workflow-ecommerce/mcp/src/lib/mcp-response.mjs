export function ok(payload) {
  return {
    content: [{ type: "text", text: JSON.stringify(payload, null, 2) }],
    structuredContent: payload,
  };
}

export function fail(message) {
  return {
    isError: true,
    content: [{ type: "text", text: message }],
  };
}
