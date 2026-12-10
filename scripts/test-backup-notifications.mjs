import assert from 'node:assert/strict';
import test from 'node:test';
import {backupNotice,noticeDelivered} from './backup-notifications.mjs';

test('three consecutive errors notify, retries deduplicate, next day reminds',()=>{
  let state={};
  for(let n=1;n<=3;n++) {
    const r=backupNotice(state,{error:'synthetic'},1000);
    assert.equal(r.notice,n===3?'failure':undefined);state=r.state;
  }
  state=noticeDelivered(state,'failure',1000);
  assert.equal(backupNotice(state,{error:'synthetic'},2000).notice,undefined);
  assert.equal(backupNotice(state,{error:'synthetic'},86401000).notice,'failure');
});
test('healthy checks reset failures, stale inputs notify, recovery happens once',()=>{
  let r=backupNotice({consecutiveFailures:2},{stale:false},1000);
  assert.equal(r.state.consecutiveFailures,0);assert.equal(r.notice,undefined);
  r=backupNotice(r.state,{stale:true},1000);assert.equal(r.notice,'stale');
  let state=noticeDelivered(r.state,'stale',1000);
  assert.equal(backupNotice(state,{stale:true},2000).notice,undefined);
  r=backupNotice(state,{stale:false},2000);assert.equal(r.notice,'recovery');
  state=noticeDelivered(r.state,'recovery',2000);
  assert.equal(backupNotice(state,{stale:false},3000).notice,undefined);
});
test('a failed attempt never sends recovery based on a previous healthy status',()=>{
  const state=noticeDelivered({},'failure',1000);
  assert.equal(backupNotice(state,{error:'offline',stale:false},2000).notice,undefined);
});
test('alternating failure and stale conditions retain per-condition deduplication',()=>{
  let state=noticeDelivered({},'failure',1000);
  state=noticeDelivered(state,'stale',2000);
  state.consecutiveFailures=2;
  assert.equal(backupNotice(state,{error:'offline'},3000).notice,undefined);
  assert.equal(backupNotice(state,{stale:true},3000).notice,undefined);
});
