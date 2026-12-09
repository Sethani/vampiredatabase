import { test } from 'node:test';
import assert from 'node:assert/strict';
import { redact } from '../browser/private-output.js';

test('redacts generated passwords even when autofocus appends one to a username', () => {
  const marker = 'fixture-redaction-marker';
  const output = redact(`textbox Username: browser-writer${marker}`, { writer: { password: marker } });
  assert.equal(output, 'textbox Username: browser-writer[password removed]');
});

test('redacts authorization tokens and URL query values while keeping failure paths', () => {
  const output = redact('403 https://example.invalid/api/person?secret=fixture Bearer fixture-token', {});
  assert.equal(output, '403 https://example.invalid/api/person?[query removed] Bearer [removed]');
});

test('redacts long token-like strings and preserves ordinary error messages', () => {
  assert.equal(redact(`refresh=${'a'.repeat(43)}`, {}), 'refresh=[token removed]');
  assert.equal(redact('Connection refused on /api/health', {}), 'Connection refused on /api/health');
});
