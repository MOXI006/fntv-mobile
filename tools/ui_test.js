const path = require('path');
const { chromium, devices } = require('playwright-core');

const BASE = 'http://127.0.0.1:8899';
const SHOTS = path.resolve(__dirname, '..', 'shots');
const CHROME = 'C:/Program Files/Google/Chrome/Application/chrome.exe';

const errors = [];

async function newPage(browser, opts) {
    const ctx = await browser.newContext(Object.assign({}, devices['iPhone 13'], { locale: 'zh-CN' }, opts || {}));
    const page = await ctx.newPage();
    page.on('console', m => {
        if (m.type() === 'error') errors.push('[console] ' + m.text());
    });
    page.on('pageerror', e => errors.push('[pageerror] ' + e.message));
    return page;
}

(async () => {
    const browser = await chromium.launch({ executablePath: CHROME, headless: true });

    let page = await newPage(browser);
    await page.goto(BASE + '/', { waitUntil: 'networkidle' });
    await page.waitForTimeout(1600);
    await page.screenshot({ path: path.join(SHOTS, 'm_home.png') });
    console.log('home ok, 顶部标题:', await page.textContent('.topbar .t-title'));

    await page.click('[data-item]');
    await page.waitForTimeout(1200);
    await page.screenshot({ path: path.join(SHOTS, 'm_detail.png') });
    const detailTitle = await page.textContent('.detail-head h1').catch(() => '(none)');
    console.log('detail ok, 标题:', detailTitle);

    await page.click('#btnPlay');
    await page.waitForTimeout(2200);
    await page.evaluate(() => {
        const l = document.getElementById('pLoading');
        if (l) l.classList.add('hidden');
        const v = document.getElementById('video');
        if (v) {
            try {
                Object.defineProperty(v, 'duration', { value: 7200, configurable: true });
                Object.defineProperty(v, 'currentTime', { value: 1830, writable: true, configurable: true });
            } catch (e) { }
        }
        const f = document.getElementById('pFill'); if (f) f.style.width = '25.4%';
        const k = document.getElementById('pKnob'); if (k) k.style.left = '25.4%';
        const c = document.getElementById('pCur'); if (c) c.textContent = '30:30';
        const d = document.getElementById('pDur'); if (d) d.textContent = '2:00:00';
    });
    await page.screenshot({ path: path.join(SHOTS, 'm_player.png') });
    console.log('player ok, 标题:', await page.textContent('#pTitle'));

    await page.click('#pClose');
    await page.waitForTimeout(600);
    await page.click('#btnBack');
    await page.waitForTimeout(600);

    await page.click('[data-tab="lib"]');
    await page.waitForTimeout(900);
    await page.screenshot({ path: path.join(SHOTS, 'm_lib.png') });
    await page.click('[data-lib="0"]');
    await page.waitForTimeout(1200);
    await page.screenshot({ path: path.join(SHOTS, 'm_libgrid.png') });
    console.log('library ok, 网格数量:', await page.locator('#libGrid .poster-card').count());

    await page.click('[data-tab="search"]');
    await page.waitForTimeout(400);
    await page.fill('#kw', '沙丘');
    await page.waitForTimeout(1600);
    await page.screenshot({ path: path.join(SHOTS, 'm_search.png') });
    console.log('search ok, 命中:', await page.locator('#searchResult .poster-card').count());

    await page.click('[data-tab="me"]');
    await page.waitForTimeout(500);
    await page.screenshot({ path: path.join(SHOTS, 'm_me.png') });
    console.log('me ok');

    await page.click('#miDanmu');
    await page.waitForTimeout(700);
    await page.screenshot({ path: path.join(SHOTS, 'm_danmu.png') });
    console.log('danmu ok, 开关:', await page.textContent('#dmToggleState'),
        '地址框:', await page.inputValue('#dmUrl'));
    await page.click('#btnBack');
    await page.waitForTimeout(400);

    await page.click('#miLog');
    await page.waitForTimeout(900);
    await page.screenshot({ path: path.join(SHOTS, 'm_log.png') });
    const logLines = (await page.textContent('#logBox')).trim().split('\n').length;
    console.log('log ok, 行数:', logLines);
    await page.click('#btnBack');
    await page.waitForTimeout(400);

    await page.context().close();

    page = await newPage(browser);
    await page.goto(BASE + '/?setup=1', { waitUntil: 'networkidle' });
    await page.waitForTimeout(900);
    await page.screenshot({ path: path.join(SHOTS, 'm_setup.png') });
    console.log('setup ok, 输入框:', await page.locator('.setup input').count());
    await page.context().close();

    await browser.close();

    console.log('\n=== 控制台错误 ===');
    if (!errors.length) {
        console.log('无');
    } else {
        errors.forEach(e => console.log(' - ' + e));
    }
})().catch(e => {
    console.error('测试异常:', e);
    process.exit(1);
});
