import fs from 'node:fs/promises';
import path from 'node:path';
import https from 'node:https';
import { checksum, writeJson } from './offsite-backup-lib.mjs';

export function validatePingUrl(value) {
  const url=String(value).trim();
  if(!/^https:\/\/hc-ping\.com\/[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/i.test(url)) throw new Error('Invalid private heartbeat URL');
  return new URL(url).href;
}
export async function readPingUrl(file) {
  if(!path.isAbsolute(file)) throw new Error('Heartbeat file must be absolute');
  const info=await fs.lstat(file);
  if(!info.isFile()||info.isSymbolicLink()||info.size>256) throw new Error('Invalid private heartbeat file');
  return validatePingUrl(await fs.readFile(file,'utf8'));
}
export async function readCheckPair(directory) {
  const vps=await readPingUrl(path.join(directory,'vps.url'));
  const laptop=await readPingUrl(path.join(directory,'laptop.url'));
  if(vps.toLowerCase()===laptop.toLowerCase()) throw new Error('VPS and laptop must use distinct checks');
  return {vps,laptop};
}
export function postHeartbeat(url, {timeoutMs=10000,transport=https.request}={}) {
  return new Promise(resolve=>{
    let request;
    const timer=setTimeout(()=>{request?.destroy();resolve(false);},timeoutMs);
    const finish=value=>{clearTimeout(timer);resolve(value);};
    try {
      request=transport(url,{method:'POST',headers:{'Content-Length':'0'},rejectUnauthorized:true},response=>{
        const ok=response.statusCode===200;
        response.destroy();finish(ok);
      });
      request.on('error',()=>finish(false));
      request.end();
    } catch {finish(false);}
  });
}
export async function sendHeartbeat({urlFile,request=postHeartbeat,timeoutMs=10000}) {
  if(!urlFile) return {status:'disabled'};
  try {
    const url=await readPingUrl(urlFile);
    return {status:await request(url,{timeoutMs})?'delivered':'failed'};
  } catch {return {status:'failed'};}
}
export async function copyHeartbeat({urlFile,archive,manifest,now=Date.now(),request=postHeartbeat}) {
  if(!urlFile) return {status:'disabled'};
  const age=now-Date.parse(manifest.createdAt);
  if(!Number.isFinite(age)||age<0||age>36*3600000) return {status:'ineligible'};
  try {
    const info=await fs.lstat(archive);
    if(!info.isFile()||info.isSymbolicLink()||info.size!==manifest.size||await checksum(archive)!==manifest.sha256) return {status:'ineligible'};
    const handle=await fs.open(archive,'r');
    try {
      const header=Buffer.alloc(5);await handle.read(header,0,5,0);
      if(header.toString()!=='PGDMP') return {status:'ineligible'};
    } finally {await handle.close();}
    return sendHeartbeat({urlFile,request});
  } catch {return {status:'failed'};}
}
export async function recordHeartbeat(directory,outcome) {
  const file=path.join(directory,'heartbeat.json');let previous={};
  try {previous=JSON.parse(await fs.readFile(file,'utf8'));} catch { /* First run. */ }
  const time=new Date().toISOString();
  await writeJson(file,{status:outcome.status,lastAttempt:time,lastSuccess:outcome.status==='delivered'?time:previous.lastSuccess??null});
}
