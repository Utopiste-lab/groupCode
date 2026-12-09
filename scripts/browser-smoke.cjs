// Run on a local demo database seeded with db/sample-data.sql.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const origin = process.env.RESORT_BROWSER_URL || 'http://127.0.0.1:8080';
const channel = process.argv[2] || 'chrome';
const unique = Date.now().toString(36) + '-' + process.pid.toString(36);
const room = 'QA-' + unique;
const unusedRoom = room + '-TEMP';
const email = unique + '@example.test';
const note = 'Quiet room request ' + unique;
const password = 'ResortDemo8';
const today = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Shanghai', dateStyle: 'short' })
  .formatToParts(new Date()).filter(p => p.type !== 'literal');
const part = name => Number(today.find(p => p.type === name).value);
const date = days => new Date(Date.UTC(part('year'), part('month') - 1, part('day') + days))
  .toISOString().slice(0, 10);

async function run() {
  const browser = await chromium.launch({ channel, headless: true });
  const [width, height] = (process.env.RESORT_BROWSER_SIZE || '1366x768').split('x').map(Number);
  assert.ok(width > 0 && height > 0, 'Expected a WIDTHxHEIGHT viewport');
  const page = await browser.newPage({ viewport: { width, height } });
  const failures = [];
  page.on('pageerror', error => failures.push(error.message));
  page.on('response', response => {
    if (response.status() >= 500) failures.push(response.url() + ' ' + response.status());
  });
  const go = path => page.goto(origin + path, { waitUntil: 'load' });
  const label = name => page.getByLabel(name, { exact: true });
  const button = name => page.getByRole('button', { name, exact: true });
  const link = name => page.getByRole('link', { name, exact: true });
  const text = value => page.getByText(value, { exact: true }).waitFor({ state: 'visible' });
  const row = value => page.getByRole('row').filter({ has: page.getByText(value, { exact: true }) });
  async function signIn(account, destination) {
    await go('/login');
    await label('Email (required)').fill(account);
    await label('Password (required)').fill(password);
    await button('Sign in').click();
    await link(destination).click();
  }

  async function addRoom(number) {
    await go('/staff/rooms');
    await link('Add room').click();
    await page.getByRole('dialog', { name: 'Add room', exact: true }).waitFor();
    await label('Room number (required)').fill(number);
    await label('Nightly price in CNY (required)').fill('120.00');
    await label('Capacity (required)').fill('2');
    await label('Facilities').fill('Desk, Wi-Fi');
    await button('Save room').click();
    await row(number).waitFor();
  }

  try {
    await signIn('staff@example.test', 'Staff dashboard');
    await addRoom(room);
    await addRoom(unusedRoom);
    await row(unusedRoom).getByRole('link', { name: 'Edit' }).click();
    await page.getByRole('dialog', { name: 'Edit room', exact: true }).waitFor();
    await label('Facilities').fill('Accessible bathroom');
    if (process.env.RESORT_SMOKE_EVIDENCE) {
      await page.screenshot({ path: process.env.RESORT_SMOKE_EVIDENCE + '-room-editor.png' });
    }
    await button('Save room').click();
    await row(unusedRoom).getByRole('combobox').selectOption('UNDER_MAINTENANCE');
    await row(unusedRoom).getByRole('button', { name: 'Save' }).click();
    await row(unusedRoom).getByRole('button', { name: 'Remove' }).click();
    await page.getByRole('dialog', { name: 'Remove room?', exact: true }).waitFor();
    await button('Cancel').click();
    await row(unusedRoom).waitFor();
    await row(unusedRoom).getByRole('button', { name: 'Remove' }).click();
    await button('Confirm removal').click();
    await row(unusedRoom).waitFor({ state: 'detached' });
    await button('Sign out').click();

    await go('/rooms?checkIn=' + date(1) + '&checkOut=' + date(2) + '&guests=2');
    await page.keyboard.press('Tab');
    assert.equal(await page.evaluate(() => document.activeElement.textContent.trim()), 'Skip to content');
    await label('Check-in (required)').fill(date(1));
    await label('Check-out (required)').fill(date(2));
    await page.locator('[data-booking-filters] input[name="type"][value="STANDARD"]').check();
    await button('Search').focus();
    assert.equal(await page.evaluate(() => document.activeElement.textContent.trim()), 'Search');
    await page.keyboard.press('Enter');
    await link('Room ' + room).click();
    await text('Desk, Wi-Fi');
    await go('/register');
    await label('Name (required)').fill('Browser Test ' + unique);
    await label('Email (required)').fill(email);
    await label('Password (required)').fill(password);
    await button('Register').click();
    await text('Account created. Sign in to continue.');
    await signIn(email, 'My account');
    assert.equal((await go('/staff')).status(), 403);
    await go('/customer');
    await link('Membership').click();
    await label('Payment method (required)').selectOption('Wechat');
    await button('Pay membership fee').click();
    await text('Active since ' + date(0));

    await go('/rooms?checkIn=' + date(1) + '&checkOut=' + date(2) + '&guests=2');
    await link('Room ' + room).click();
    await text('CNY 108.00');
    await link('Book this room').click();
    await label('Guest name (required)').fill('Browser Test');
    await label('Phone number (required)').fill('13800000000');
    await label('Special request (optional)').fill(note);
    await button('Hold rooms for 10 minutes').click();
    await text('PENDING_PAYMENT');
    const bookingPath = new URL(page.url()).pathname;
    const bookingId = bookingPath.split('/').pop();
    await link('Make payment').click();
    await label('Payment method (required)').selectOption('Alipay');
    await button('Submit payment').focus();
    await page.keyboard.press('Enter');
    await text('Payment receipt');
    await text('Booking #' + bookingId + ' · CNY 108.00 · Alipay');
    await text('CONFIRMED');
    await link('Back to booking history').click();
    await link('#' + bookingId).waitFor();
    await button('Sign out').click();

    await signIn('staff@example.test', 'Staff dashboard');
    assert.equal((await go('/customer/bookings')).status(), 403);
    await go('/staff');
    await link('Search bookings').click();
    await label('Booking ID').fill(bookingId);
    await label('Customer name or email').fill(email);
    await label('Stay date').fill(date(1));
    await label('Status').selectOption('CONFIRMED');
    await button('Search bookings').click();
    await row(room).waitFor();
    await go('/staff/requests');
    await row(note).getByRole('combobox').selectOption('ACKNOWLEDGED');
    await row(note).getByRole('button', { name: 'Save', exact: true }).click();
    await button('Sign out').click();
    await signIn(email, 'My account');
    await go(bookingPath);
    await text('Status ACKNOWLEDGED');
    await button('Sign out').click();
    await signIn('member@example.test', 'My account');
    assert.equal((await go(bookingPath)).status(), 404);

    assert.deepEqual(failures, []);
    console.log(JSON.stringify({ result: 'Passed', channel, version: browser.version(),
      viewport: [width, height], bookingId, room, email }));
  } finally {
    await browser.close();
  }
}

run().catch(error => { console.error(error); process.exitCode = 1; });
