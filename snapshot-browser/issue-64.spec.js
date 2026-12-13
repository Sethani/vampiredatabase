import {spawnSync} from 'node:child_process';
import {test,expect,login,api,state} from './fixtures.js';

// Read reference metadata only from the validated, owned snapshot. All writes use
// the selected reporter profile through the browser; no grants are changed.
function referenceCatalog() {
  const query = `SELECT coalesce(json_agg(json_build_object('id',t.id,'name',lower(t.name),
    'category',lower(c.name))), '[]') FROM index_tag t JOIN index_category c ON c.id=t.category_id
    WHERE lower(c.name) IN ('domain','active')`;
  const result = spawnSync('docker',['exec','-i',`${state.project}-db-1`,'psql',
    '-X','-qAt','-v','ON_ERROR_STOP=1','-U','snapshot','-d','vampiredatabase'],
    {input:query,encoding:'utf8',windowsHide:true});
  if(result.status!==0)throw new Error('Cannot read snapshot reference metadata');
  return JSON.parse(result.stdout);
}

test('domain attendance respects current lifecycle with the selected restored profile',async({page})=>{
  test.skip(state.syntheticFixture, "Reporter replay requires the real reference catalog; Java tests cover synthetic cases");
  test.setTimeout(120000);
  await login(page);
  const refs=referenceCatalog();
  const domain=refs.find(t=>t.category==='domain');
  const lifecycle=['died','left','inert'].map(name=>refs.find(t=>t.category==='active'&&t.name===name));
  if(!domain||lifecycle.some(t=>!t))throw new Error('Required reference catalog is absent');
  const owned=[];
  let event;
  const createPerson=async(tags)=>{
    const result=await api(page,'POST','/api/person',{privacyInd:false,infos:[],tags});
    if(result.status!==201||!result.data?.id)throw new Error('Reporter cannot create snapshot fixture');
    owned.push(result.data.id);
    return result.data.id;
  };
  const tag=(id,currentInd=true)=>({indexId:id,currentInd,privacyInd:false});
  try {
    const eligible=await createPerson([tag(domain.id)]);
    const inactiveDomain=await createPerson([tag(domain.id,false)]);
    const excluded=[];
    for(const status of lifecycle)excluded.push(await createPerson([tag(domain.id),tag(status.id)]));
    const former=await createPerson([tag(domain.id),tag(lifecycle[0].id,false)]);
    const response=await api(page,'POST','/api/event',{name:'Issue 64 isolated regression',
      eventDate:'2026-12-10',domainId:domain.id,hostId:eligible,privacyInd:false});
    if(response.status!==200||!response.data?.event?.entityId)throw new Error('Reporter cannot create snapshot event');
    event=response.data.event.entityId;
    await page.goto(`/event-editor.html?id=${event}`);
    await expect(page.locator('#event-domain')).toHaveValue(domain.id);
    for(let attempt=0;attempt<2;attempt++) {
      const path=`/api/event/${event}/participants/domain/${domain.id}`;
      const response=page.waitForResponse(r=>new URL(r.url()).pathname===path&&r.request().method()==='POST');
      await page.locator('#event-add-domain-guests').click();
      const result=await response;
      const added={status:result.status(),data:await result.json()};
      if(added.status!==200)throw new Error('Reporter domain inclusion request failed');
      const ids=added.data.map(row=>row.participant.participantEntityId);
      // Compare only disposable fixture IDs; no character values enter diagnostics.
      if(!ids.includes(eligible)||!ids.includes(former))throw new Error('Eligible fixture omitted');
      if(ids.includes(inactiveDomain))throw new Error('Checkbox-off domain fixture included');
      if(excluded.some(id=>ids.includes(id)))throw new Error('Current lifecycle exclusion is missing');
      if(new Set(ids).size!==ids.length)throw new Error('Duplicate attendance created');
    }
    await page.goto(`/event.html?id=${event}`);
    if(page.url().includes('login.html'))throw new Error('Reporter lost snapshot session');
  } finally {
    if(event) {
      const removed=await api(page,'DELETE',`/api/event/${event}`);
      if(removed.status!==204)throw new Error('Disposable event cleanup failed');
    }
    for(const id of owned.reverse()) {
      const removed=await api(page,'DELETE',`/api/person/${id}`);
      if(removed.status!==204)throw new Error('Disposable person cleanup failed');
    }
  }
});
