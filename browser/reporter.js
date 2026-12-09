import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { redact } from './private-output.js';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const accounts = JSON.parse(fs.readFileSync(path.join(root, '.browser-testing/accounts.json'), 'utf8'));

// Failure snapshots can include input values even with screenshots/traces disabled.
// Redact terminal output and textual artifacts before the run returns to its caller.
export default class PrivateReporter {
  onBegin(_config, suite) { console.log(`Running ${suite.allTests().length} browser tests`); }
  onTestEnd(test, result) {
    console.log(redact(`${result.status}: ${test.title}`, accounts));
    for (const error of result.errors) console.error(redact(error.message ?? 'Test failed', accounts));
  }
  onError(error) { console.error(redact(error.message ?? 'Browser runner error', accounts)); }
  onStdOut(chunk) { process.stdout.write(redact(chunk, accounts)); }
  onStdErr(chunk) { process.stderr.write(redact(chunk, accounts)); }
  onEnd(result) {
    const visit = directory => {
      for (const entry of fs.readdirSync(directory, { withFileTypes: true })) {
        const target = path.join(directory, entry.name);
        if (entry.isDirectory()) visit(target);
        if (entry.isFile() && /\.(md|json|txt|log)$/.test(entry.name)) {
          fs.writeFileSync(target, redact(fs.readFileSync(target, 'utf8'), accounts));
        }
      }
    };
    const directory = path.join(root, '.browser-results');
    if (fs.existsSync(directory) && !fs.lstatSync(directory).isSymbolicLink()) visit(directory);
    console.log(`Browser suite: ${result.status}`);
  }
}
