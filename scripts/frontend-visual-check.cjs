// Screenshot and layout checks against a seeded local Group 8 application.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { chromium } = require('playwright');

const phase = process.argv[2] || 'after';
const channel = process.argv[3] || 'chrome';
const origin = process.env.RESORT_BROWSER_URL || 'http://127.0.0.1:8088';
const sizes = [[1366, 768], [1920, 1080], [390, 844]];
const evidence = path.join('docs', 'frontend-evidence', phase, channel);
const unexpected = [];
const password = 'ResortDemo8';

async function signIn(page, email) {
  await page.goto(origin + '/login');
  await page.getByLabel('Email (required)', { exact: true }).fill(email);
  await page.getByLabel('Password (required)', { exact: true }).fill(password);
  const [response] = await Promise.all([
    page.waitForResponse(response => response.url() === origin + '/login' && response.request().method() === 'POST'),
    page.getByRole('button', { name: 'Sign in', exact: true }).click(),
  ]);
  assert.equal(response.status(), 302, 'Expected successful sign-in redirect');
  assert.ok(!response.headers().location?.includes('error'), 'Sign-in failed');
}

async function capture(page, name, url, size) {
  assert.equal((await page.goto(origin + url)).status(), 200, url);
  await page.evaluate(async () => {
    await document.fonts.ready;
    await Promise.all(Array.from(document.images, image => {
      image.loading = 'eager';
      return image.decode().catch(() => {});
    }));
  });
  const metrics = await page.evaluate(() => ({
    width: document.documentElement.clientWidth,
    actual: document.documentElement.scrollWidth,
    broken: Array.from(document.images).filter(img => img.complete && img.naturalWidth === 0).map(img => img.src),
    title: document.querySelector('h1')?.textContent.trim(),
  }));
  assert.ok(metrics.title, 'Expected a page heading on ' + url);
  if (phase === 'after') {
    assert.ok(metrics.actual <= metrics.width + 1, 'Page overflow on ' + url + ' at ' + size.join('x'));
    assert.deepEqual(metrics.broken, [], 'Broken image on ' + url);
  }
  await page.screenshot({ path: path.join(evidence, size.join('x') + '-' + name + '.png'),
    fullPage: ['home','rooms'].includes(name), animations: 'disabled' });
  console.log(JSON.stringify({ page: name, url, size, ...metrics }));
}

async function run() {
  fs.mkdirSync(evidence, { recursive: true });
  const browser = await chromium.launch({ channel, headless: true });
  try {
    for (const size of sizes) {
      const page = await browser.newPage({ viewport: { width: size[0], height: size[1] } });
      page.on('pageerror', error => unexpected.push(error.message));
      page.on('console', event => { if (event.type() === 'error') unexpected.push(event.text()); });
      page.on('response', response => { if (response.status() >= 400) unexpected.push(response.status() + ' ' + response.url()); });
      await capture(page, 'home', '/', size);
      await capture(page, 'rooms', '/rooms', size);
      const roomUrl = await page.getByRole('link', { name: 'Room 101', exact: true }).getAttribute('href');
      await capture(page, 'room-details', roomUrl, size);
      await capture(page, 'login', '/login', size);
      await signIn(page, 'customer@example.test');
      await capture(page, 'account', '/customer', size);
      await capture(page, 'booking', '/customer/bookings/1', size);
      await capture(page, 'membership', '/customer/membership', size);
      await page.getByRole('button', { name: 'Sign out', exact: true }).click();
      await signIn(page, 'staff@example.test');
      await capture(page, 'staff', '/staff', size);
      await capture(page, 'staff-rooms', '/staff/rooms', size);
      await capture(page, 'staff-requests', '/staff/requests', size);
      await page.close();
    }
    if (phase === 'after') assert.deepEqual(unexpected, [], 'Unexpected console or HTTP errors');
    console.log(JSON.stringify({ phase, channel, version: browser.version(), captures: 30, unexpected }));
  } finally {
    await browser.close();
  }
}

run().catch(error => { console.error(error); process.exitCode = 1; });
