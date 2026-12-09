import {test,expect,login,api,accounts,state,selected} from './fixtures.js';

for(const alias of Object.keys(accounts).filter(key=>accounts[key].active&&accounts[key].permissions.includes('Read'))){
  test(`restored account ${alias} retains its profile and can open search`,async({page})=>{
    await login(page,alias);
    const result=await api(page,'GET','/api/me');
    if(result.status!==200)throw new Error('Snapshot current-user request failed');
    const expected=accounts[alias];
    for(const field of ['id','username','displayName','languageId','personEntityId','stylesheet','active'])if(result.data[field]!==expected[field])throw new Error('Restored user profile differs');
    if(JSON.stringify([...result.data.permissions].sort())!==JSON.stringify([...expected.permissions].sort()))throw new Error('Restored application permissions differ');
    const issuer=await page.evaluate(()=>JSON.parse(atob(sessionStorage.getItem('vd.accessToken').split('.')[1])).iss);
    if(issuer!==state.project)throw new Error('Unexpected snapshot signing issuer');
    await expect(page.locator('#search-text')).toBeVisible();
    await expect(page.locator('#snapshot-notice')).toBeVisible();
    const resultSet=await api(page,'POST','/api/queries/person/search',{page:0,size:5});
    if(resultSet.status!==200)throw new Error('Snapshot character search failed');
    if(resultSet.data.content?.length){await page.goto(`/person.html?id=${resultSet.data.content[0].id}`);await expect(page.locator('#person-title')).toBeVisible()}
  });
}

test('browser cannot fetch another origin',async({page})=>{
  await page.goto('/login.html');
  const denied=await page.evaluate(()=>fetch('https://example.invalid/snapshot-egress').then(()=>false,()=>true));
  expect(denied).toBe(true);
});

test('a restored read-only profile cannot create a character',async({page})=>{
  const alias=Object.keys(accounts).find(key=>accounts[key].active&&accounts[key].permissions.includes('Read')&&!accounts[key].permissions.some(p=>['Write','Owner','Admin'].includes(p)));
  test.skip(!alias,'This snapshot has no read-only profile');
  await login(page,alias);
  const denied=await api(page,'POST','/api/person',{privacyInd:false,infos:[],tags:[]});
  if(denied.status!==403)throw new Error('Restored read-only profile gained write access');
});

test('a writable restored account can modify only its isolated copy',async({page})=>{
  const alias=Object.keys(accounts).find(key=>accounts[key].active&&accounts[key].permissions.includes('Write'));
  test.skip(!alias,'This snapshot has no active Write account');
  await login(page,alias);
  const created=await api(page,'POST','/api/person',{privacyInd:false,infos:[],tags:[]});
  if(created.status!==201||!created.data?.id)throw new Error('Snapshot write probe failed');
  const id=created.data.id;
  try{
    const loaded=await api(page,'GET',`/api/person/${id}`);
    if(loaded.status!==200)throw new Error('Snapshot write was not readable');
    await page.goto(`/person.html?id=${id}`);await expect(page.locator('#person-title')).toBeVisible();
  }finally{
    const deleted=await api(page,'DELETE',`/api/person/${id}`);
    if(deleted.status!==204)throw new Error('Snapshot probe cleanup failed');
  }
});
