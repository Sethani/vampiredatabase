import {test,expect,login,api} from './fixtures.js';

test('issue 65: edit non-host attendance from a person and share changes with the event editor',async({page})=>{
  test.setTimeout(90000);
  await login(page,'keeper');
  const types=await api(page,'GET','/api/references/info-types');
  const name=types.data.find(item=>item.displayName==='First name');
  const createPerson=async(value)=>{
    const result=await api(page,'POST','/api/person',{privacyInd:false,
      infos:[{indexId:name.id,value,privacyInd:false}],tags:[]});
    expect(result.status).toBe(201);
    return result.data.id;
  };
  const host=await createPerson('Attendance browser host');
  const target=await createPerson('Attendance browser guest');
  const other=await createPerson('Attendance browser existing');
  const created=await api(page,'POST','/api/event',{name:'Issue 65 attendance event',
    eventDate:'2026-12-10',hostId:host,privacyInd:false});
  expect(created.status).toBe(200);
  const event=created.data.event.entityId;
  expect((await api(page,'PUT',`/api/event/${event}/participants`,{
    participants:[{participantId:other,hospitalityGranted:false,hospitalityComment:'Keep existing guest'}]})).status).toBe(200);
  await page.goto(`/person.html?id=${target}`);
  await expect(page.locator('#person-attendance-form')).toBeVisible();
  await page.locator('#person-attendance-event').selectOption(event);
  await page.locator('#person-attendance-registered').check();
  await page.locator('#person-attendance-hospitality').uncheck();
  await page.locator('#person-attendance-comment').fill('Person-page hospitality');
  await page.locator('#person-attendance-save').click();
  await expect(page.locator('#person-attendance-status')).toHaveText('Attendance saved.');
  await expect(page.locator(`#person-event-list a[href="/event.html?id=${event}"]`)).toBeVisible();
  let loaded=await api(page,'GET',`/api/event/${event}`);
  expect(loaded.data.event.hostId).toBe(host);
  expect(loaded.data.participants).toHaveLength(2);
  expect(loaded.data.participants.find(p=>p.participant.participantEntityId===other).participant.hospitalityComment).toBe('Keep existing guest');
  await page.reload();
  await page.locator('#person-attendance-event').selectOption(event);
  await expect(page.locator('#person-attendance-registered')).toBeChecked();
  await expect(page.locator('#person-attendance-hospitality')).not.toBeChecked();
  await expect(page.locator('#person-attendance-comment')).toHaveValue('Person-page hospitality');
  // The event editor updates the same versioned attendance record.
  await page.goto(`/event-editor.html?id=${event}`);
  const guest=page.locator('#event-guest-list .relation-card').filter({hasText:'Attendance browser guest'});
  await expect(guest).toBeVisible();
  await guest.locator('textarea').fill('Changed in event editor');
  await page.locator('#event-form button[type="submit"]').click();
  await expect(page).toHaveURL(/\/events[.]html$/);
  await page.goto(`/person.html?id=${target}`);
  await page.locator('#person-attendance-event').selectOption(event);
  await expect(page.locator('#person-attendance-comment')).toHaveValue('Changed in event editor');
  for(const role of ['reader','writer']) {
    await login(page,role);
    await page.goto(`/person.html?id=${target}`);
    await expect(page.locator(`#person-event-list a[href="/event.html?id=${event}"]`)).toBeVisible();
    await expect(page.locator('#person-attendance-form')).toBeHidden();
    expect((await api(page,'PUT',`/api/event/${event}/attendance/${target}`,{attending:false})).status).toBe(403);
  }
  await login(page,'keeper');
  await page.goto(`/person.html?id=${target}`);
  await page.locator('#person-attendance-event').selectOption(event);
  await page.locator('#person-attendance-registered').uncheck();
  await page.locator('#person-attendance-save').click();
  await expect(page.locator('#person-attendance-status')).toHaveText('Attendance saved.');
  await expect(page.locator(`#person-event-list a[href="/event.html?id=${event}"]`)).toHaveCount(0);
  loaded=await api(page,'GET',`/api/event/${event}`);
  expect(loaded.data.event.hostId).toBe(host);
  expect(loaded.data.participants).toHaveLength(1);
  await page.goto(`/person.html?id=${host}`);
  await expect(page.locator(`#person-event-list a[href="/event.html?id=${event}"]`)).toBeVisible();
});
