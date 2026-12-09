export function redact(message, accounts) {
  let text = String(message);
  for (const account of Object.values(accounts)) text = text.replaceAll(account.password, '[password removed]');
  return text.replace(/Bearer\s+\S+/gi, 'Bearer [removed]')
    .replace(/[A-Za-z0-9_-]{32,}(?:\.[A-Za-z0-9_-]+)*/g, '[token removed]')
    .replace(/(https?:\/\/[^\s?]+)\?[^\s]*/g, '$1?[query removed]');
}
