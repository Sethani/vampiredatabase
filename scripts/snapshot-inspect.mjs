import {chromium} from '@playwright/test';
import fs from 'node:fs';
import path from 'node:path';
import {state,accounts,selected} from '../snapshot-browser/state.js';
import {redact} from '../browser/private-output.js';
const browser=await chromium.launch({headless:false});
try{
  const page=await browser.newPage({serviceWorkers:'block'});
  await page.context().route('**/*',route=>{const url=new URL(route.request().url());return url.origin===state.baseURL||['data:','blob:'].includes(url.protocol)?route.continue():route.abort('blockedbyclient')});
  const output=path.join(state.directory,'interactive-diagnostics.jsonl');
  const record=event=>fs.appendFileSync(output,JSON.stringify(event)+'\n',{mode:0o600});
  page.on('console',message=>{if(message.type()==='error')record({kind:'console-error',message:redact(message.text(),accounts)})});
  page.on('pageerror',error=>record({kind:'page-error',message:redact(error.stack??error.message,accounts)}));
  page.on('response',response=>{if(response.status()>=400)record({kind:'http-error',status:response.status(),path:new URL(response.url()).pathname.replace(/[a-f0-9-]{32,}/gi,'[id]')})});
  await page.goto(state.baseURL+'/login.html');
  await page.waitForFunction(()=>document.activeElement?.getAttribute('name')==='username');
  await page.locator('#login-form input[name="username"]').fill(accounts[selected].username);
  await page.locator('#login-form input[name="password"]').fill(accounts[selected].password);
  await page.locator('#login-submit').click();await page.waitForURL(url=>!url.pathname.includes('login.html'));
  await new Promise(resolve=>{browser.on('disconnected',resolve);page.on('close',resolve);process.once('SIGINT',resolve);process.once('SIGTERM',resolve)});
}finally{await browser.close()}
