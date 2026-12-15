import {test, expect, login, api} from './fixtures.js';
import {randomUUID} from 'node:crypto';
import {readFile} from 'node:fs/promises';

test('issue 78: reader browses distinct guest totals, same-day and empty events and downloads CSV without edits', async ({page}, testInfo) => {
    test.setTimeout(120000);
    await login(page, 'admin');
    const domains = (await api(page, 'GET', '/api/references/domain-tags')).data;
    const tags = (await api(page, 'GET', '/api/references/tag-definitions')).data;
    const categoryId = tags.find(tag => tag.id === domains[0].id).categoryId;
    const created = await api(page, 'POST', '/api/admin/index/tags', {name:'Annual domain ' + randomUUID().slice(0,8),categoryId,rankPoints:0});
    expect(created.status).toBe(201);
    const domain = created.data.id;
    await login(page, 'keeper');
    const nameType = (await api(page, 'GET', '/api/references/info-types')).data.find(x => x.displayName === 'First name');
    const name = 'Annual guest ' + randomUUID().slice(0, 8);
    const person = async () => {
        const result = await api(page, 'POST', '/api/person', {privacyInd:false, infos:[{indexId:nameType.id,value:name,privacyInd:false}],tags:[]});
        expect(result.status).toBe(201);
        return result.data.id;
    };
    const first = await person(), second = await person(), host = await person();
    const event = async (label,date) => {
        const result = await api(page, 'POST', '/api/event', {name:label,eventDate:date,domainId:domain,hostId:host,privacyInd:false});
        expect(result.status).toBe(200);
        return result.data.event.entityId;
    };
    const one = await event('Annual same-day A','2031-03-01');
    const two = await event('Annual same-day B','2031-03-01');
    const empty = await event('Annual empty event','2031-12-31');
    for (const [id,guests] of [[one,[first,second]],[two,[first]]]) {
        expect((await api(page,'PUT',`/api/event/${id}/participants`,{participants:guests.map(participantId=>({participantId,hospitalityGranted:false}))})).status).toBe(200);
    }
    const before = (await api(page,'GET',`/api/event/${one}`)).data;
    await login(page,'reader');
    let writes = 0;
    page.on('request', request=>{if(new URL(request.url()).pathname.startsWith('/api/event') && request.method()!=='GET')writes++;});
    await page.goto(`/annual-attendance.html?domainId=${domain}&year=2031`);
    await expect(page.locator('#attendance-table tbody tr')).toHaveCount(2);
    await expect(page.locator('#attendance-table thead th[data-event-id]')).toHaveCount(3);
    const row = page.locator(`#attendance-table tr[data-person-id="${first}"]`);
    await expect(row.locator('.attendance-total')).toHaveText('2');
    await expect(row.locator('td[aria-label="Attended as a guest"]')).toHaveCount(2);
    await expect(row.locator('td[aria-label="Attended as a guest"]')).toHaveText(['\u2713', '\u2713']);
    await expect(page.locator('#attendance-table caption')).toHaveText('Annual attendance \u00b7 2031');
    await expect(page.locator(`#attendance-table th[data-event-id="${one}"]`)).toHaveText('2031-03-01 \u00b7 Annual same-day A');
    await expect(page.locator('#attendance-events-range')).toHaveText('1\u20133 / 3 events');
    await expect(page.locator('#attendance-people-range')).toHaveText('1\u20132 / 2 people');
    await expect(page.locator(`#attendance-table th[data-event-id="${empty}"]`)).toBeVisible();
    await page.evaluate(() => {
        const create = URL.createObjectURL.bind(URL);
        URL.createObjectURL = blob => {
            window.attendanceDownloadText = blob.text();
            window.attendanceDownloadBytes = blob.arrayBuffer().then(buffer => Array.from(new Uint8Array(buffer)));
            return create(blob);
        };
    });
    const downloadPromise = page.waitForEvent('download');
    const csvResponsePromise = page.waitForResponse(response => new URL(response.url()).pathname === '/api/event/attendance-overview/csv');
    await page.locator('#attendance-download').click();
    const csvResponse = await csvResponsePromise;
    expect(csvResponse.status()).toBe(200);
    expect((await csvResponse.text()).length).toBeGreaterThan(100);
    const download = await downloadPromise;
    expect(await download.failure()).toBeNull();
    // Verify the exact Blob handed to Chromium even when Windows denies access
    // to Chromium's temporary download file. Linux CI also verifies saved bytes.
    const csv = await page.evaluate(() => window.attendanceDownloadText);
    const csvBytes = Buffer.from(await page.evaluate(() => window.attendanceDownloadBytes));
    expect([...csvBytes.subarray(0, 3)]).toEqual([0xef, 0xbb, 0xbf]);
    expect(csvBytes.subarray(3).toString('utf8')).toBe(csv);
    if (process.platform !== 'win32') {
        const savedCsv = testInfo.outputPath('annual-attendance.csv');
        await download.saveAs(savedCsv);
        expect(await readFile(savedCsv)).toEqual(csvBytes);
    }
    expect(csv).toContain(first);expect(csv).toContain(second);expect(csv).not.toContain(`"${host}"`);
    expect(csv).toContain(one);expect(csv).toContain(two);expect(csv).toContain(empty);
    expect(csv.trim().split('\r\n')).toHaveLength(3);
    const after = (await api(page,'GET',`/api/event/${one}`)).data;
    expect(after.event.hostId).toBe(before.event.hostId);
    expect(after.participants.map(x=>x.participant.entityId).sort()).toEqual(before.participants.map(x=>x.participant.entityId).sort());
    expect(writes).toBe(0);
});

test('issue 78: matrix windows columns, paginates people and clears empty years on desktop and mobile', async ({page}) => {
    await login(page,'reader');
    const domain = (await api(page,'GET','/api/references/domain-tags')).data[0].id;
    const events = Array.from({length:18},(_,i)=>({entityId:randomUUID(),name:`Synthetic column ${i+1}`,eventDate:'2033-06-01'}));
    const people = Array.from({length:55},(_,i)=>({entityId:randomUUID(),displayName:`Synthetic person ${i+1}`,total:1,attendedEventIds:[events[i%18].entityId]}));
    await page.route('**/api/event/attendance-overview?**',async route=>{
        const query = new URL(route.request().url()).searchParams;
        const year = Number(query.get('year')), p = Number(query.get('page'));
        const content = year===2033?people:[];
        await route.fulfill({json:{domainId:domain,year,events:year===2033?events:[],people:{content:content.slice(p*50,(p+1)*50),page:p,size:50,totalElements:content.length,totalPages:Math.ceil(content.length/50)}}});
    });
    await page.goto(`/annual-attendance.html?domainId=${domain}&year=2033`);
    await expect(page.locator('#attendance-table tbody tr')).toHaveCount(50);
    await expect(page.locator('#attendance-table thead th[data-event-id]')).toHaveCount(16);
    await page.locator('#attendance-events-next').click();
    await expect(page.locator('#attendance-table thead th[data-event-id]')).toHaveCount(2);
    await page.locator('#attendance-people-next').click();
    await expect(page.locator('#attendance-table tbody tr')).toHaveCount(5);
    for(const width of [1440,390]) {
        await page.setViewportSize({width,height:900});
        expect(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth)).toBe(true);
    }
    await page.locator('#attendance-year-next').click();
    await expect(page.locator('#attendance-table tbody tr')).toHaveCount(0);
    await expect(page.locator('#attendance-table thead th[data-event-id]')).toHaveCount(0);
    await expect(page.locator('#attendance-status')).toHaveText('No visible events in this domain and year.');
});
