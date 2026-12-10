// Pure policy: callers persist this state privately and deliver best-effort notices.
export function backupNotice(previous, status, now = Date.now()) {
  const failed = Boolean(status.error);
  const failures = failed ? (previous.consecutiveFailures ?? 0) + 1 : 0;
  const state = { ...previous, consecutiveFailures: failures };
  const kind = failed && failures >= 3 ? 'failure' : !failed && status.stale ? 'stale' : null;
  if (kind) {
    if (previous.lastKind === kind && now - (previous.lastNoticeAt ?? 0) < 86400000) return { state };
    return { state, notice: kind };
  }
  if (!failed && !status.stale && previous.incidentNotified) return { state, notice: 'recovery' };
  return { state };
}
export function noticeDelivered(state, kind, now = Date.now()) {
  const { deliveryFailed, ...rest } = state;
  return { ...rest, lastKind: kind, lastNoticeAt: now, incidentNotified: kind !== 'recovery' };
}
