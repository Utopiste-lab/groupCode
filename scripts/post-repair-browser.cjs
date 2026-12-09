// Run failure and recovery against the same disposable browser database with a restart between phases.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const path = require('node:path');
const fs = require('node:fs');

const origin = process.env.RESORT_BROWSER_URL || 'http://127.0.0.1:8088';
const evidence = process.env.RESORT_AUDIT_EVIDENCE || 'docs/audit-evidence/screenshots';
const phase = process.argv[2];
const channel = process.argv[3] || 'chrome';
const customer = 'customer@example.test';
const password = 'ResortDemo8';

function arrivalDate(days) {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit',
  }).formatToParts(new Date());
  const value = name => Number(parts.find(part => part.type === name).value);
  return new Date(Date.UTC(value('year'), value('month') - 1, value('day') + days))
    .toISOString().slice(0, 10);
}

async function signIn(page, email, destination) {
  await page.goto(origin + '/login');
  await page.getByLabel('Email (required)', { exact: true }).fill(email);
  await page.getByLabel('Password (required)', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
  await page.getByRole('link', { name: destination, exact: true }).waitFor();
}

async function capture(page, name) {
  await page.screenshot({ path: path.join(evidence, channel + '-' + name + '.png') });
}

async function staffCapacityGuard(browser, stage) {
  const page = await browser.newPage({ viewport: { width: 1366, height: 768 } });
  await signIn(page, 'staff@example.test', 'Staff dashboard');
  assert.equal((await page.goto(origin + '/customer/bookings')).status(), 403);
  await page.goto(origin + '/staff/rooms');
  const editLink = page.getByRole('row').filter({ has: page.getByText('301', { exact: true }) })
    .getByRole('link', { name: 'Edit' });
  const editUrl = new URL(await editLink.getAttribute('href'), origin).href;
  await editLink.click();
  const capacity = page.getByLabel('Capacity (required)', { exact: true });
  assert.equal(await capacity.inputValue(), '5');
  await capacity.fill('1');
  await page.getByRole('button', { name: 'Save room', exact: true }).click();
  await page.getByRole('alert').filter({ hasText: 'The new capacity is below the guest count' }).waitFor();
  await capture(page, 'capacity-' + stage);
  await page.goto(editUrl);
  assert.equal(await capacity.inputValue(), '5');
  await page.close();
}

async function runFailure(browser) {
  const page = await browser.newPage({ viewport: { width: 1366, height: 768 } });
  await signIn(page, customer, 'My account');
  assert.equal((await page.goto(origin + '/staff')).status(), 403);
  const resumeBooking = process.env.RESORT_AUDIT_BOOKING;
  if (resumeBooking) {
    assert.match(resumeBooking, /^\d+$/);
    await page.goto(origin + '/customer/bookings/' + resumeBooking);
  } else {
    const arrivalOffset = Number(process.env.RESORT_AUDIT_ARRIVAL_OFFSET || '1');
    await page.goto(origin + '/rooms?checkIn=' + arrivalDate(arrivalOffset) + '&checkOut=' + arrivalDate(arrivalOffset + 1) + '&guests=3');
    await page.getByRole('link', { name: 'Room 301', exact: true }).click();
    await page.getByRole('link', { name: 'Book this room', exact: true }).click();
    await page.getByLabel('Guest name (required)', { exact: true }).fill('Capacity and payments audit');
    assert.equal(await page.getByLabel('Guest count (required)', { exact: true }).inputValue(), '3');
    await page.getByRole('button', { name: 'Hold room for 10 minutes', exact: true }).click();
  }
  await page.getByText('PENDING_PAYMENT', { exact: true }).waitFor();
  const holdMs = Date.parse(await page.locator('dt:has-text("Hold expires (UTC)") + dd').textContent()) - Date.now();
  assert.ok(holdMs >= (resumeBooking ? 1 : 585000) && holdMs <= 610000, 'Expected roughly 600 seconds of hold time');
  const bookingPath = new URL(page.url()).pathname;
  assert.match(bookingPath, /^\/customer\/bookings\/\d+$/);
  await capture(page, 'hold');
  await staffCapacityGuard(browser, 'hold');
  await page.getByRole('link', { name: 'Make payment', exact: true }).click();
  await page.getByLabel('Payment method (required)', { exact: true }).selectOption('Wechat');
  await page.getByRole('button', { name: 'Submit payment', exact: true }).click();
  await page.getByRole('alert').filter({ hasText: 'The simulated payment failed.' }).waitFor();
  await capture(page, 'payment-failure');
  await page.goto(origin + bookingPath);
  await page.getByText('Unpaid', { exact: true }).waitFor();
  await page.getByText('PENDING_PAYMENT', { exact: true }).waitFor();
  assert.equal(await page.getByRole('heading', { name: 'Payment receipt' }).count(), 0);
  return { bookingId: Number(bookingPath.split('/').pop()), holdMs, declined: true };
}

async function runRecovery(browser) {
  const bookingId = Number(process.env.RESORT_AUDIT_BOOKING);
  assert.ok(Number.isSafeInteger(bookingId) && bookingId > 0);
  const bookingPath = '/customer/bookings/' + bookingId;
  const page = await browser.newPage({ viewport: { width: 1366, height: 768 } });
  await signIn(page, customer, 'My account');
  await page.goto(origin + bookingPath + '/payment');
  const form = page.locator('main form');
  const request = {
    amount: await form.locator('input[name=amount]').inputValue(),
    method: 'Alipay',
    _csrf: await form.locator('input[name=_csrf]').inputValue(),
  };
  for (let submit = 0; submit < 2; submit++) {
    const response = await page.request.post(origin + bookingPath + '/payment', { form: request, maxRedirects: 0 });
    assert.equal(response.status(), 302);
    assert.equal(new URL(response.headers().location, origin).pathname, bookingPath);
  }
  await page.goto(origin + bookingPath);
  await page.getByRole('heading', { name: 'Payment receipt' }).waitFor();
  await page.getByText('CONFIRMED', { exact: true }).waitFor();
  await page.getByText('Booking #' + bookingId + ' · CNY 640.00 · Alipay', { exact: true }).waitFor();
  await capture(page, 'confirmed-receipt');
  await page.getByRole('link', { name: 'Back to booking history' }).click();
  await page.getByRole('link', { name: '#' + bookingId }).waitFor();

  const member = await browser.newPage({ viewport: { width: 1366, height: 768 } });
  await signIn(member, 'member@example.test', 'My account');
  assert.equal((await member.goto(origin + bookingPath)).status(), 404);
  assert.equal((await member.goto(origin + '/staff')).status(), 403);
  await staffCapacityGuard(browser, 'confirmed');
  return { bookingId, duplicateResponses: 2, memberCannotViewOtherBooking: true };
}

async function run() {
  fs.mkdirSync(evidence, { recursive: true });
  const browser = await chromium.launch({ channel, headless: true });
  try {
    assert.ok(['failure', 'recovery'].includes(phase), 'Specify failure or recovery');
    const result = phase === 'failure' ? await runFailure(browser) : await runRecovery(browser);
    console.log(JSON.stringify({ phase, channel, browserVersion: browser.version(), ...result }));
  } finally {
    await browser.close();
  }
}

run().catch(error => { console.error(error); process.exitCode = 1; });
