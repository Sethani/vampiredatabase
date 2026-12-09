// Production-derived failures and stdout may contain names, values or credentials.
// Keep detailed artifacts in the protected runtime; terminal output is summary only.
import fs from 'node:fs';
import path from 'node:path';
import {state} from './state.js';
export default class SnapshotReporter {
  passed=0;failed=0;skipped=0;
  onBegin(_config,suite){console.log(`Running ${suite.allTests().length} private snapshot checks`)}
  onTestEnd(_test,result){if(result.status==='passed')this.passed++;else if(result.status==='skipped')this.skipped++;else this.failed++;console.log(`Snapshot check: ${result.status}`)}
  onError(){console.error('Snapshot browser error; inspect the protected results directory locally')}
  onStdOut(){}
  onStdErr(){}
  onEnd(result){fs.writeFileSync(path.join(state.directory,'browser-verification.json'),JSON.stringify({status:result.status,passed:this.passed,failed:this.failed,skipped:this.skipped,checkedAt:new Date().toISOString()}),{mode:0o600});console.log(`Snapshot browser suite: ${result.status}`)}
}
