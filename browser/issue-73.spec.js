import {test,expect,login,api} from './fixtures.js';

test('issue 73: find people missing a category while keeping a domain filter',async({page})=>{
  test.setTimeout(90000);
  const prefix=`Issue73probe${Date.now()}`;
  await login(page,'admin');
  const reference=async(url,payload)=>{
    const result=await api(page,'POST',url,payload);
    expect(result.status).toBe(201);
    return result.data;
  };
  const scopeCategory=await reference('/api/admin/index/categories',{name:`${prefix} Domain`,menu:true});
  const activityCategory=await reference('/api/admin/index/categories',{name:`${prefix} Active`,menu:true});
  const emptyCategory=await reference('/api/admin/index/categories',{name:`${prefix} Empty`,menu:true});
  const scope=await reference('/api/admin/index/tags',{name:`${prefix} Utrecht`,categoryId:scopeCategory.id,rankPoints:0});
  const activity=await reference('/api/admin/index/tags',{name:`${prefix} Died`,categoryId:activityCategory.id,rankPoints:0});
  const categories=[scopeCategory,activityCategory].map(c=>({...c,displayName:c.name}));
  await login(page,'writer');
  const info=(await api(page,'GET','/api/references/info-types')).data.find(i=>i.displayName==='First name');
  const create=async(suffix,tags)=>{
    const result=await api(page,'POST','/api/person',{privacyInd:false,
      infos:[{indexId:info.id,value:`${prefix} ${suffix}`,privacyInd:false}],
      tags:tags.map(indexId=>({indexId,currentInd:true,privacyInd:false}))});
    expect(result.status).toBe(201);
  };
  await create('missing',[scope.id]);
  await create('assigned',[scope.id,activity.id]);
  await create('outsider',[]);
  await page.goto('/');
  await expect(page.locator('#result-count')).toContainText('People');
  await page.locator('#search-text').fill(prefix);
  await page.locator('#search-form button[type="submit"]').click();
  if(await page.locator('#toggle-search-advanced').getAttribute('aria-expanded')!=='true') await page.locator('#toggle-search-advanced').click();
  await page.locator('#toggle-fields').click();
  await page.locator('#add-info-field-select').selectOption(info.id);
  await page.locator('#add-info-field-button').click();
  if(await page.locator('#toggle-filters').getAttribute('aria-expanded')!=='true') await page.locator('#toggle-filters').click();
  const add=async(category,tag,negated)=>{
    await page.locator('#filter-category-select').selectOption(category);
    await page.locator('#filter-tag-select').selectOption(tag);
    await page.locator('#filter-tag-negated').setChecked(negated);
    await page.locator('#add-tag-filter-button').click();
  };
  await add(scope.categoryId,scope.id,false);
  await expect(page.locator('#search-results tbody tr')).toHaveCount(2);
  await add(activity.categoryId,'',true);
  const categoryName=categories.find(c=>c.id===activity.categoryId).displayName;
  await expect(page.locator('#active-filters')).toContainText(`NOT ${categoryName}:`);
  await expect(page.locator('#search-results tbody tr')).toHaveCount(1);
  await expect(page.locator('#search-results')).toContainText(`${prefix} missing`);
  await page.reload();
  await expect(page.locator('#result-count')).toContainText('People');
  await expect(page.locator('#search-results tbody tr')).toHaveCount(1);
  await expect(page.locator('#search-results')).toContainText(`${prefix} missing`);
  if(await page.locator('#toggle-search-advanced').getAttribute('aria-expanded')!=='true') await page.locator('#toggle-search-advanced').click();
  if(await page.locator('#toggle-filters').getAttribute('aria-expanded')!=='true') await page.locator('#toggle-filters').click();
  await expect(page.locator('#active-filters')).toContainText(`NOT ${categoryName}:`);
  await page.locator('#active-filters .filter-chip').filter({hasText:`NOT ${categoryName}:`}).getByRole('button').click();
  await expect(page.locator('#search-results tbody tr')).toHaveCount(2);
  // Positive category-only and specific-tag inversion remain usable as well.
  await add(activity.categoryId,'',false);
  await expect(page.locator('#search-results tbody tr')).toHaveCount(1);
  await expect(page.locator('#search-results')).toContainText(`${prefix} assigned`);
  await add(activity.categoryId,activity.id,true);
  await expect(page.locator('#search-results tbody tr')).toHaveCount(1);
  await expect(page.locator('#search-results')).toContainText(`${prefix} missing`);
  await add(emptyCategory.id,'',true);
  await expect(page.locator('#search-results tbody tr')).toHaveCount(1);
  await add(emptyCategory.id,'',false);
  await expect(page.locator('#search-results')).toContainText('No people match');
});
