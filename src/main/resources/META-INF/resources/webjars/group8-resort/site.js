'use strict';



function wireRoomEditor(dialog) {
  if (!dialog || typeof dialog.showModal !== 'function') return;
  const content = dialog.querySelector('[data-editor-content]');
  const title = dialog.querySelector('#room-editor-title');
  let request;
  dialog.addEventListener('close', () => {
    request?.abort();
    content.replaceChildren();
  });

  document.querySelectorAll('[data-room-editor-link]').forEach(link => {
    link.addEventListener('click', async event => {
      if (event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
      event.preventDefault();
      const controller = new AbortController();
      request = controller;
      title.textContent = link.textContent.trim() === 'Add room' ? 'Add room' : 'Edit room';
      const loading = document.createElement('p');
      loading.setAttribute('role', 'status');
      loading.textContent = 'Loading room form…';
      content.replaceChildren(loading);
      dialog.showModal();
      try {
        const response = await fetch(link.href, { signal: controller.signal, credentials: 'same-origin' });
        if (!response.ok || response.redirected) throw new Error('Room form unavailable');
        const page = new DOMParser().parseFromString(await response.text(), 'text/html');
        const form = page.querySelector('[data-room-editor]');
        if (!form) throw new Error('Room form missing');
        if (controller.signal.aborted) return;
        content.replaceChildren(document.importNode(form, true));
        content.querySelector('input[name="number"]')?.focus();
      } catch {
        if (controller.signal.aborted) return;
        dialog.close();
        window.location.assign(link.href);
      }
    });
  });
}

function wireRoomRemoval(dialog) {
  if (!dialog || typeof dialog.showModal !== 'function') return;
  let pendingForm;
  document.querySelectorAll('form[data-remove-room]').forEach(form => {
    form.addEventListener('submit', event => {
      event.preventDefault();
      pendingForm = form;
      dialog.querySelector('[data-remove-number]').textContent = form.dataset.removeRoom;
      dialog.showModal();
    });
  });
  dialog.addEventListener('close', () => { pendingForm = null; });
  dialog.querySelector('[data-confirm-remove]').addEventListener('click', () => {
    if (!pendingForm) return;
    const form = pendingForm;
    dialog.close();
    HTMLFormElement.prototype.submit.call(form);
  });
}

document.querySelectorAll('[data-close-dialog]').forEach(button => {
  button.addEventListener('click', () => button.closest('dialog').close());
});
wireRoomEditor(document.querySelector('#room-editor-dialog'));
wireRoomRemoval(document.querySelector('#room-remove-dialog'));

// Date-only arithmetic avoids browser timezone and daylight-saving changes.
(() => {
  const inputs = [...document.querySelectorAll('[data-calendar]')];
  if (!inputs.length) return;
  const iso = value => value.toISOString().slice(0, 10);
  const parse = value => /^\d{4}-\d{2}-\d{2}$/.test(value) ? new Date(value + 'T00:00:00Z') : new Date(NaN);
  const valid = value => Number.isFinite(+parse(value)) && iso(parse(value)) === value;
  const add = (value, days) => { const d = parse(value); d.setUTCDate(d.getUTCDate() + days); return iso(d); };
  const parts = new Intl.DateTimeFormat('en-CA', {timeZone:'Asia/Shanghai', year:'numeric', month:'2-digit', day:'2-digit'}).formatToParts(new Date());
  const today = ['year','month','day'].map(key => parts.find(p => p.type === key).value).join('-');
  const tomorrow = add(today, 1);
  const forms = [...new Set(inputs.map(input => input.form))].filter(Boolean);
  function updateNights(form) {
    const badge = form?.querySelector('[data-stay-length]');
    if (!badge) return;
    const start = form.elements.checkIn.value, end = form.elements.checkOut.value;
    const nights = valid(start) && valid(end) ? (parse(end) - parse(start)) / 86400000 : NaN;
    const usable = Number.isInteger(nights) && nights >= 1 && nights <= 30;
    badge.querySelector('[data-night-count]').textContent = usable ? nights : '—';
    badge.querySelector('[data-night-label]').textContent = usable && nights === 1 ? 'night' : 'nights';
    badge.setAttribute('aria-label', usable ? nights + (nights === 1 ? ' night total' : ' nights total') : 'Choose valid stay dates');
  }
  function sync(form, changed) {
    const start = form.elements.checkIn, end = form.elements.checkOut;
    if (!start || !end) return;
    start.min = tomorrow; start.max = '9999-12-30';
    if (!start.value && form.matches('[data-home-search]')) start.value = tomorrow;
    if (valid(start.value)) {
      end.min = add(start.value, 1);
      end.max = parse(start.value).getUTCFullYear() === 9999 && start.value > '9999-12-01' ? '9999-12-31' : add(start.value, 30);
      if ((changed === start || !end.value) && (!valid(end.value) || end.value < end.min || end.value > end.max)) end.value = end.min;
    }
  }
  function validate(input) {
    updateNights(input.form);
    input.setCustomValidity(input.value && (!valid(input.value) || (input.min && input.value < input.min) || (input.max && input.value > input.max))
      ? (input.name === 'checkIn' ? 'Check-in must be tomorrow or later.' : 'Choose a date within the allowed range (1 to 30 nights after check-in).') : '');
  }
  forms.forEach(form => {
    sync(form);
    updateNights(form);
    form.addEventListener('submit', event => {
      sync(form); inputs.filter(i => i.form === form).forEach(validate);
      if (!form.reportValidity()) event.preventDefault();
    });
  });
  const dialog = document.createElement('dialog');
  dialog.className = 'stay-calendar';
  dialog.setAttribute('aria-label', 'Choose stay dates');
  dialog.innerHTML = `<div class="calendar-heading"><span class="calendar-mode"></span><button type="button" class="calendar-close" aria-label="Close calendar">×</button></div>
    <div class="calendar-navigation"><button type="button" data-month="-1" aria-label="Previous month">‹</button><strong aria-live="polite"></strong><button type="button" data-month="1" aria-label="Next month">›</button></div>
    <div class="calendar-week" aria-hidden="true">${['Sun','Mon','Tue','Wed','Thu','Fri','Sat'].map(d=>`<span>${d}</span>`).join('')}</div>
    <div class="calendar-days" role="group" aria-label="Dates"></div><p class="calendar-help">Choose check-in, then check-out · 1–30 nights</p>`;
  document.body.append(dialog);
  let active, month;
  const days = dialog.querySelector('.calendar-days');
  const icon = departure => `<svg viewBox="0 0 40 40" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M15 7V3h10v4M18 3v4M12 12h18v23H12M15 35v2m12-2v2"/><path d="${departure ? 'M18 18l5 5-5 5m9-10l5 5-5 5' : 'M6 18l5 5-5 5m9-10l5 5-5 5'}"/></svg>`;
  const available = value => (!active.min || value >= active.min) && (!active.max || value <= active.max);
  function render() {
    const start = active.form?.elements.checkIn?.value;
    const end = active.form?.elements.checkOut?.value;
    dialog.querySelector('.calendar-mode').textContent = active.name === 'checkIn' ? 'Select check-in' : active.name === 'checkOut' ? 'Select check-out' : 'Select date';
    dialog.querySelector('strong').textContent = new Intl.DateTimeFormat('en', {month:'long',year:'numeric',timeZone:'UTC'}).format(month);
    dialog.querySelector('.calendar-help').textContent = start ? `Check-in ${start}${end ? ' · Check-out ' + end : ''} · 1–30 nights` : 'Choose a date';
    days.replaceChildren();
    for (let blank = 0; blank < month.getUTCDay(); blank++) days.append(document.createElement('span'));
    const count = new Date(Date.UTC(month.getUTCFullYear(), month.getUTCMonth()+1, 0)).getUTCDate();
    for(let day = 1; day <= count; day++) {
      const value = iso(new Date(Date.UTC(month.getUTCFullYear(), month.getUTCMonth(), day)));
      const weekday = parse(value).getUTCDay();
      const special = value === start || value === end;
      const button = document.createElement('button');
      button.type = 'button'; button.dataset.date = value;
      button.className = 'calendar-day' + ([0,6].includes(weekday) ? ' is-weekend' : '') + (special ? ' is-endpoint' : '') + (start && end && value > start && value < end ? ' is-between' : '');
      button.disabled = !available(value);
      button.setAttribute('aria-label', `${value}${value === start ? ', check-in' : value === end ? ', check-out' : ''}`);
      button.setAttribute('aria-pressed', String(value === active.value));
      if(value === today) button.setAttribute('aria-current', 'date');
      button.innerHTML = `<span class="calendar-marker">${special ? icon(value === end) : ''}</span><span class="calendar-number">${day}</span>`;
      days.append(button);
    }
    for(const button of dialog.querySelectorAll('[data-month]')) {
      const next = new Date(Date.UTC(month.getUTCFullYear(),month.getUTCMonth()+Number(button.dataset.month),1));
      const last = iso(new Date(Date.UTC(next.getUTCFullYear(),next.getUTCMonth()+1,0)));
      button.disabled = next.getUTCFullYear() < 1 || next.getUTCFullYear() > 9999 || (active.min && last < active.min) || (active.max && iso(next) > active.max);
    }
  }
  function open(input) {
    active = input;
    const value = valid(input.value) ? input.value : (input.min || today);
    month = parse(value); month.setUTCDate(1);
    render(); if(!dialog.open) dialog.showModal();
    (days.querySelector(`[data-date="${value}"]:not(:disabled)`) || days.querySelector('button:not(:disabled)') || dialog.querySelector('.calendar-close')).focus();
  }
  inputs.forEach(input => {
    input.setAttribute('inputmode', 'none'); input.classList.add('calendar-input');
    input.setAttribute('aria-haspopup','dialog');
    input.addEventListener('click', () => open(input));
    input.addEventListener('keydown', event => { if(['Enter',' ','ArrowDown'].includes(event.key)) {event.preventDefault(); open(input);} });
    input.addEventListener('input', () => validate(input));
    input.addEventListener('change', () => { sync(input.form, input); inputs.filter(i=>i.form===input.form).forEach(validate); });
  });
  dialog.querySelector('.calendar-close').onclick = () => dialog.close();
  dialog.addEventListener('close', () => active?.focus());
  dialog.addEventListener('click', event => { if(event.target === dialog) {const r=dialog.getBoundingClientRect(); if(event.clientX<r.left || event.clientX>r.right || event.clientY<r.top || event.clientY>r.bottom) dialog.close();} });
  dialog.querySelectorAll('[data-month]').forEach(button => button.onclick = () => { month.setUTCMonth(month.getUTCMonth()+Number(button.dataset.month)); render(); });
  days.addEventListener('click', event => {
    const button=event.target.closest('[data-date]'); if(!button || button.disabled) return;
    active.value=button.dataset.date; active.dispatchEvent(new Event('input',{bubbles:true})); active.dispatchEvent(new Event('change',{bubbles:true}));
    if(active.name==='checkIn' && active.form.elements.checkOut) open(active.form.elements.checkOut); else dialog.close();
  });
  days.addEventListener('keydown', event => {
    const offset = {ArrowLeft:-1,ArrowRight:1,ArrowUp:-7,ArrowDown:7}[event.key];
    if(!offset || !event.target.dataset.date) return;
    event.preventDefault(); const target=add(event.target.dataset.date,offset);
    if(!available(target)) return;
    month=parse(target); month.setUTCDate(1); render(); days.querySelector(`[data-date="${target}"]`)?.focus();
  });
  document.querySelectorAll('[data-room-type]').forEach(link => link.addEventListener('click', () => {
    const form=document.querySelector('[data-home-search]'); if(form) {form.elements.type.value=link.dataset.roomType; form.elements.checkIn.focus({preventScroll:true});}
  }));
})();




(() => {
  const line = document.querySelector('[data-typewriter]');
  if (!line) return;
  const text = line.dataset.text;
  const output = line.querySelector('[data-typed-text]');
  const reduced = window.matchMedia('(prefers-reduced-motion: reduce)');
  let timer, index = 0, deleting = false;
  function step() {
    if (reduced.matches || document.hidden) return;
    index += deleting ? -1 : 1;
    output.textContent = text.slice(0, index);
    let delay = deleting ? 65 : 110;
    if (index === text.length) { deleting = true; delay = 2000; }
    else if (index === 0) { deleting = false; delay = 650; }
    timer = window.setTimeout(step, delay);
  }
  function start() {
    window.clearTimeout(timer);
    if (reduced.matches) {
      output.textContent = text;
      line.classList.remove('is-typing');
      return;
    }
    index = 0; deleting = false;
    output.textContent = '';
    line.classList.add('is-typing');
    if (!document.hidden) timer = window.setTimeout(step, 180);
  }
  reduced.addEventListener('change', start);
  document.addEventListener('visibilitychange', () => {
    window.clearTimeout(timer);
    if (!document.hidden && !reduced.matches) timer = window.setTimeout(step, 120);
  });
  start();
})();



// Feature choices remain optional; contradictory choices replace one another.
document.addEventListener('change', event => {
  const input = event.target.closest('input[data-conflicts]');
  if (!input || !input.checked) return;
  const conflicts = input.dataset.conflicts.split(' ');
  input.form.querySelectorAll('input[name="amenities"]').forEach(other => {
    if (conflicts.includes(other.value)) other.checked = false;
  });
});


// One lead guest name per room; quantity is backed by live availability.
(() => {
  const form = document.querySelector('[data-reservation-form]');
  if (!form) return;
  const quantity = document.querySelector('[data-room-quantity]');
  const list = form.querySelector('[data-guest-list]');
  const message = form.querySelector('[data-guest-limit]');
  const hold = form.querySelector('[data-hold-rooms]');
  const stock = document.querySelector('[data-room-stock]');
  let rate = Number(form.dataset.unitRate), pending = false, request;
  const rooms = () => Number(quantity.value) || 0;
  function titles() {
    const rows = [...list.querySelectorAll('.guest-name-row')];
    rows.forEach((row, index) => {
      const title = row.querySelector('.guest-row-title');
      title.textContent = 'Guest ' + (index + 1); title.hidden = rows.length === 1;
      row.querySelector('.booking-float-field > span').textContent = index === 0 ? 'Guest name (required)' : 'Guest ' + (index + 1) + ' name (required)';
      const remove = row.querySelector('[data-remove-guest]');
      if(remove) remove.setAttribute('aria-label', 'Remove Guest ' + (index + 1));
    });
  }
  function estimate() {
    const start = Date.parse(form.elements.checkIn.value + 'T00:00:00Z');
    const end = Date.parse(form.elements.checkOut.value + 'T00:00:00Z');
    const nights = Math.round((end-start)/86400000);
    const valid = Number.isFinite(nights) && nights >= 1 && nights <= 30 && rooms() > 0;
    document.querySelector('[data-booking-total]').textContent = valid ? new Intl.NumberFormat('en', {style:'currency',currency:'CNY',currencyDisplay:'code'}).format(rate*nights*rooms()) : '—';
    document.querySelector('[data-booking-calculation]').textContent = valid ? rooms() + (rooms() === 1 ? ' room × ' : ' rooms × ') + nights + (nights===1 ? ' night' : ' nights') : 'Choose available dates';
    quantity.setCustomValidity(rooms()>0 ? '' : 'No rooms are available for these dates.');
    hold.disabled = pending || !valid;
  }
  function reconcile() {
    const rows = [...list.querySelectorAll('.guest-name-row')];
    const limit = Math.max(1, rooms());
    if(rows.length>limit) { rows.slice(limit).forEach(row=>row.remove()); message.textContent = 'Only one guest name is needed per room. Extra guest fields have been removed.'; }
    titles(); estimate();
  }
  form.querySelector('[data-add-guest]').addEventListener('click', () => {
    const count = list.querySelectorAll('.guest-name-row').length;
    if(count>=rooms()) {
      message.textContent = rooms() === 1 ? 'Only one guest name is needed for one room.' : rooms() > 1 ? 'You can add up to ' + rooms() + ' guest names — one per room.' : 'Choose available dates before adding a guest.';
      return;
    }
    const row = document.createElement('div'); row.className='guest-name-row';
    row.innerHTML='<span class="guest-row-title"></span><div class="guest-name-field"><label class="booking-float-field"><span></span><input class="form-control" name="guestNames" maxlength="100" placeholder="One guest name per room" autocomplete="name" required></label><button type="button" class="remove-guest-button" data-remove-guest>−</button></div>';
    list.append(row); message.textContent=''; titles(); row.querySelector('input').focus();
  });
  list.addEventListener('click', event => { const button=event.target.closest('[data-remove-guest]'); if(button) {button.closest('.guest-name-row').remove(); message.textContent=''; titles();} });
  quantity.addEventListener('change', () => {message.textContent=''; reconcile(); refresh();});
  async function refresh() {
    request?.abort(); const current=new AbortController(); request=current;
    pending=true; estimate(); stock.textContent='Checking room availability…';
    const params = new URLSearchParams({roomId:form.elements.roomId.value,checkIn:form.elements.checkIn.value,checkOut:form.elements.checkOut.value});
    try {
      const response=await fetch('/customer/bookings/availability?'+params, {signal:current.signal,credentials:'same-origin',headers:{Accept:'application/json'},cache:'no-store'});
      if(!response.ok || response.redirected) throw new Error('Availability unavailable');
      const data=await response.json(); if(current.signal.aborted) return;
      const selected=rooms(); quantity.replaceChildren();
      for(let n=1;n<=data.available;n++) quantity.add(new Option(n+(n===1?' room':' rooms'),String(n)));
      if(!data.available) quantity.add(new Option('No rooms available','0'));
      quantity.value=String(data.available ? Math.max(1,Math.min(selected,data.available)) : 0);
      if(selected > data.available) message.textContent = data.available > 0 ? 'Only ' + data.available + ' room(s) remain for your dates. The quantity has been adjusted.' : 'No rooms remain for your dates. Please choose other dates.';
      rate=Number(data.unitRate);
      stock.textContent=data.available===1?'Only 1 room left for your dates':data.available+' rooms available for your dates';
    } catch(error) {
      if(error.name==='AbortError') return;
      quantity.replaceChildren(new Option('Availability unavailable','0'));
      stock.textContent='Check your dates and try again.';
    } finally { if(request===current) {pending=false; reconcile();} }
  }
  form.querySelectorAll('[data-calendar]').forEach(input=>input.addEventListener('change',refresh));
  form.addEventListener('submit',event=>{
    if(pending || rooms()<1 || list.querySelectorAll('[name=guestNames]').length>rooms()) {
      event.preventDefault(); message.textContent=pending?'Please wait while availability is checked.':'Only one guest name is needed per room.';
    }
  });
  reconcile();
})();

// A five-card buffer keeps the three tiers circular without a visible rewind.
(() => {
  const root=document.querySelector('[data-tier-carousel]'); if(!root) return;
  const tiers=[{"key":"member","name":"Member","nights":"Join for CNY 99 · 10% off","tagline":"Your next memorable stay starts here."},{"key":"silver","name":"Silver Elite","nights":"10 paid nights · 15% off","tagline":"Make more of every moment away."},{"key":"gold","name":"Gold Elite","nights":"25 paid nights · 20% off","tagline":"A more exceptional way to stay."}];
  const track=root.querySelector('[data-tier-track]'), viewport=root.querySelector('[data-tier-viewport]');
  const reduce=matchMedia('(prefers-reduced-motion: reduce)');
  let index=0,busy=false,queued=0,start=null,touchTime=0,timer;
  const mod=n=>(n+tiers.length)%tiers.length;
  function render(){
    track.innerHTML=[-2,-1,0,1,2].map((offset,slot)=>{
      const tier=tiers[mod(index+offset)];
      return '<button type="button" class="tier-card tier-card-'+tier.key+(slot===2?' is-active':'')+'" data-tier-slot="'+slot+'" '+((slot===0||slot===4)?'aria-hidden="true" tabindex="-1"':slot===2?'':'tabindex="-1"')+' aria-label="'+tier.name+'" aria-pressed="'+(slot===2)+'"><span class="tier-card-brand">MÖBIUS RESORT</span><span class="tier-card-title">'+tier.name+'</span><span class="tier-card-threshold">'+tier.nights+'</span><span class="tier-card-message">'+tier.tagline+'</span><span class="tier-card-emblem"><svg viewBox="0 0 24 24" aria-hidden="true"><use href="#tier-icon-bed"></use></svg></span><span class="tier-card-footer">A LITTLE CLOSER TO EXTRAORDINARY</span></button>';
    }).join('');
  }
  function position(offset=0){
    // offsetWidth is the unscaled card width, keeping the step stable for side cards.
    const actual=track.querySelector('.tier-card').offsetWidth;
    const gap=parseFloat(getComputedStyle(track).gap)||0;
    track.style.transform='translateX('+(-2*(actual+gap)-actual/2-offset*(actual+gap))+'px)';
  }
  function showBenefits(){
    root.querySelectorAll('[data-tier-panel]').forEach(panel=>panel.hidden=Number(panel.dataset.tierPanel)!==index);
    root.querySelectorAll('[data-tier-go]').forEach(dot=>{const active=Number(dot.dataset.tierGo)===index;dot.classList.toggle('is-active',active);dot.setAttribute('aria-pressed',String(active));});
    root.querySelector('[data-tier-announcement]').textContent=tiers[index].name;
  }
  function move(direction){
    if(busy){queued=direction;return;}
    busy=true;
    const selected=track.querySelector('.is-active'), target=track.children[2+direction];
    selected.classList.remove('is-active');selected.setAttribute('aria-pressed','false');target.classList.add('is-active');target.setAttribute('aria-pressed','true');
    position(direction);
    const finish=()=>{
      clearTimeout(timer);track.removeEventListener('transitionend',ended);
      const focused=track.contains(document.activeElement);
      index=mod(index+direction);track.style.transition='none';render();position();showBenefits();
      void track.offsetWidth;track.style.transition='';busy=false;
      if(focused)track.children[2].focus({preventScroll:true});
      if(queued){const next=queued;queued=0;requestAnimationFrame(()=>move(next));}
    };
    const ended=event=>{if(event.target===track&&event.propertyName==='transform')finish();};
    track.addEventListener('transitionend',ended);
    timer=setTimeout(finish,reduce.matches?0:530);
  }
  root.querySelector('[data-tier-prev]').onclick=()=>move(-1);
  root.querySelector('[data-tier-next]').onclick=()=>move(1);
  root.querySelectorAll('[data-tier-go]').forEach(dot=>dot.onclick=()=>{if(busy)return;const target=Number(dot.dataset.tierGo);if(target!==index)move(mod(target-index)===1?1:-1);});
  track.addEventListener('click',event=>{if(Date.now()-touchTime<400)return;const card=event.target.closest('[data-tier-slot]');if(!card)return;const slot=Number(card.dataset.tierSlot);if(slot!==2)move(slot>2?1:-1);});
  root.addEventListener('keydown',event=>{if(event.key==='ArrowLeft'||event.key==='ArrowRight'){event.preventDefault();move(event.key==='ArrowLeft'?-1:1);}});
  viewport.addEventListener('pointerdown',event=>{start={x:event.clientX,y:event.clientY};});
  viewport.addEventListener('pointerup',event=>{if(!start)return;const dx=event.clientX-start.x,dy=event.clientY-start.y;start=null;if(Math.abs(dx)>40&&Math.abs(dx)>Math.abs(dy)*1.2){touchTime=Date.now();move(dx<0?1:-1);}});
  viewport.addEventListener('pointercancel',()=>start=null);
  new ResizeObserver(()=>{if(!busy){track.style.transition='none';position();void track.offsetWidth;track.style.transition='';}}).observe(viewport);
  position();showBenefits();
})();


(() => {
  const header=document.querySelector('.site-header');
  if(!header)return;
  const size=()=>document.documentElement.style.setProperty('--site-header-height',header.getBoundingClientRect().height+'px');
  const scroll=()=>header.classList.toggle('is-scrolled',window.scrollY>8);
  size();scroll();
  new ResizeObserver(size).observe(header);
  window.addEventListener('scroll',scroll,{passive:true});
})();
