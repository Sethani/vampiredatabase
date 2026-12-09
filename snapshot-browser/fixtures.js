import {test as base,expect} from '@playwright/test';
import fs from 'node:fs';
import {redact} from '../browser/private-output.js';
import {state,accounts,selected} from './state.js';
export {state,accounts,selected,expect};
export const test=base.extend({page:async({page},use,testInfo)=>{
  const diagnostics=[];
  const safePath=url=>{try{return new URL(url).pathname.replace(/[a-f0-9-]{32,}/gi,'[id]')}catch{return '(unknown path)'}};
  await page.context().route('**/*',route=>{
    const url=new URL(route.request().url());
    return url.origin===state.baseURL||['data:','blob:'].includes(url.protocol)?route.continue():route.abort('blockedbyclient');
  });
  page.on('console',message=>{if(message.type()==='error')diagnostics.push({kind:'console-error',path:safePath(message.location().url),message:redact(message.text(),accounts)})});
  page.on('pageerror',error=>diagnostics.push({kind:'page-error',message:redact(error.stack??error.message,accounts)}));
  page.on('requestfailed',request=>diagnostics.push({kind:'request-failed',path:safePath(request.url())}));
  page.on('response',response=>{if(response.status()>=400)diagnostics.push({kind:'http-error',status:response.status(),path:safePath(response.url())})});
  await use(page);
  fs.writeFileSync(testInfo.outputPath('diagnostics.json'),JSON.stringify(diagnostics),{mode:0o600});
}});
export async function login(page,alias=selected){
  await page.goto('/css/layout.css');await page.evaluate(()=>sessionStorage.clear());await page.context().clearCookies();
  await page.goto('/login.html');
  await expect(page.locator('#login-form input[name="username"]')).toBeFocused();
  await page.locator('#login-form input[name="username"]').fill(accounts[alias].username);
  await page.locator('#login-form input[name="password"]').fill(accounts[alias].password);
  await page.locator('#login-submit').click();
  await expect(page).not.toHaveURL(/login\.html/);
  await expect.poll(()=>page.evaluate(()=>Boolean(sessionStorage.getItem('vd.accessToken')))).toBe(true);
}
export async function api(page,method,url,body){
  return page.evaluate(async({method,url,body})=>{
    const response=await fetch(url,{method,headers:{'Content-Type':'application/json',Authorization:`Bearer ${sessionStorage.getItem('vd.accessToken')}`},...(body===undefined?{}:{body:JSON.stringify(body)})});
    return {status:response.status,data:response.status===204?null:await response.json().catch(()=>null)};
  },{method,url,body});
}
