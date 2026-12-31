const $ = s => document.querySelector(s);
const platforms = {
  android: {label: 'Android', icon: 'phone'},
  windows: {label: 'Windows', icon: 'desktop'},
  web: {label: 'Web', icon: 'globe'},
  iphone: {label: 'iPhone', icon: 'phone'}
};
const catalog = {
  player: {
    name: 'Drift Player', category: 'Media', platforms: ['android'],
    summary: 'An external video player for Stremio.',
    feature: 'Watch movies and shows from Stremio in full screen or picture-in-picture.',
    file: 'DriftPlayer.apk', version: '2.17', size: 5299695
  },
  timer: {
    name: 'Drift Player Timer', category: 'Media', platforms: ['android'],
    summary: 'A Stremio video player with a repeating timer and check-ins.',
    feature: 'Watch movies and shows from Stremio with optional timer alerts.'
  },
  bills: {
    name: 'WIMPD', category: 'Finance', platforms: ['android'],
    summary: 'Track bills and get reminders before they’re due.',
    feature: 'See what’s due this month and mark bills paid, even offline.',
    file: 'WIMPD.apk', version: '1.3.4', size: 357632
  },
  vault: {
    name: 'Account Security', category: 'Security', platforms: ['android', 'windows'],
    summary: 'Store passwords in an encrypted vault and sync accounts across devices.'
  },
  hunters: { name: 'Hunters Everything App', category: 'App library', platforms: ['android'], file: 'Hunters-Everything-App.apk', version: '1.5.1', summary: 'Browse, install and update your apps in one place.' }
};
const phone = window.Hunters;
const dialog = $('dialog');
const search = $('input[type=search]');
let state = phone ? JSON.parse(phone.state()) : {apps: {}};
const hero = $('#hero'), feature = $('#hero .feature');
const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)');
let slide = 0, messageTimer, drag, slideMotion;

function escapeText(t) {
  const span = document.createElement('span');
  span.textContent = t;
  return span.innerHTML;
}
function app(id) {
  return {...catalog[id], ...state.apps[id]};
}
function featuredIds() {
  // Only Android can supply a verified installed timer edition. No timer download exists here.
  if (!phone || !state.apps.timer?.installed) return ['player','bills'];
  return state.apps.player?.installed ? ['player','timer','bills'] : ['timer','bills'];
}
function theme(id) {
  return id === 'timer' ? 'player' : id;
}
function catalogIds() {
  // An installed vault alone does not establish that a safe APK is available.
  const ids = featuredIds();
  if (state.apps.vault?.downloadable) ids.push('vault');
  if (state.apps.hunters?.update || state.apps.hunters?.issue) ids.unshift('hunters');
  return ids;
}
function priority(item) {
  return item.update ? 0 : item.installed ? 1 : 2;
}
function ordered(ids, order = 'default') {
  // Keep the original order for ties and never mutate the catalog or carousel.
  return [...ids].sort((left, right) => {
    const a = app(left), b = app(right);
    const group = priority(a) - priority(b);
    if (group) return group;
    if (order === 'name') return a.name.localeCompare(b.name);
    if (order === 'size') return (a.size ?? Infinity) - (b.size ?? Infinity);
    return 0;
  });
}
function versions(item) {
  return 'v' + escapeText(item.installed) + ' → v' + escapeText(item.version);
}
function meta(item) {
  if (item.update) return `<span class="meta">${versions(item)}</span>`;
  if (!item.version) return '<span class="meta">No release yet</span>';
  const size = item.size >= 1000000 ? (item.size / 1000000).toFixed(1) + ' MB' : Math.ceil(item.size / 1000) + ' KB';
  return `<span class="meta">v${escapeText(item.version)}${item.size ? '<b></b>' + size : ''}</span>`;
}
function action(id, primary = false) {
  const a = app(id);
  if (id === 'timer' && !a.installed) return '';
  if (id === 'hunters' && phone && !a.update) return '';
  if (!a.version && !a.installed) return `<button class="waiting" data-waiting="${id}">${icon('clock')}Pending</button>`;
  const [symbol,label] = a.update ? ['refresh','Update'] : a.installed ? ['open','Open'] : ['download','Download'];
  const text = a.update ? 'Update app' : label;
  const disabled = state.installing || state.checking ? ' disabled' : '';
  return `<button${disabled} class="${primary ? 'primary' : 'secondary'}" data-app="${id}" aria-label="${label} ${a.name}">${icon(symbol)}${text}</button>`;
}
function availability(a) {
  const supported = a.platforms.map(key => platforms[key]);
  const labels = supported.map(p => p.label).join(', ');
  return `<span class="platforms" role="group" aria-label="Available on ${labels}">${supported.map(p =>
    `<span class="platform">${icon(p.icon)}${p.label}</span>`).join('')}</span>`;
}
function drawHero() {
  const id = ordered(featuredIds())[slide], a = app(id);
  hero.dataset.theme = theme(id);
  $('#featured-platforms').innerHTML = availability(a);
  $('#featured').innerHTML = `<h1>${a.name}</h1><p>${a.feature}</p><div class="row">${action(id,true)}${meta(a)}</div>`;
}
function drawCards() {
  const q = search.value.trim().toLowerCase();
  const visible = catalogIds().filter(id => {
    const a = app(id);
    return [a.name, a.category, a.summary, ...a.platforms.map(key => platforms[key].label)].join(' ').toLowerCase().includes(q);
  });
  const order = $('#sort').value;
  $('.sort').classList.toggle('active',order !== 'default');
  $('#count').textContent = visible.length;
  $('#cards').innerHTML = ordered(visible, order).map(id => {
    const a = app(id);
    const category = a.update ? 'Update available' : a.installed ? 'Installed' : a.category;
    return `<article data-theme="${theme(id)}" class="${a.update ? 'upgrade' : ''}"><div class="title">${artwork(theme(id), id)}<div><h3>${a.name}</h3><div class="facts"><small>${category}</small>${availability(a)}</div></div></div>
      <p>${a.summary}${a.issue ? '<span class="issue">'+escapeText(a.issue)+'</span>' : ''}</p><div class="actions">${meta(a)}${action(id)}</div></article>`;
  }).join('') || '<div class="empty"><h3>No matching apps</h3><button class="secondary" id="clear">Clear search</button></div>';
}
const check = $('#check'), apply = $('#apply');
function setText(node, text) {
  if (node.textContent !== text) node.textContent = text;
}
function checkedTime() {
  if (!state.checked) return 'Includes Hunters';
  const date = new Date(state.checked);
  const today = new Date().toDateString() === date.toDateString();
  return 'Checked ' + (today ? date.toLocaleTimeString([], {hour:'numeric', minute:'2-digit'}) : date.toLocaleDateString());
}
function drawUpdates() {
  const ids = catalogIds();
  const updates = ids.filter(id => app(id).update);
  const count = updates.length;
  const busy = !!state.installing;
  const incomplete = ids.some(id => app(id).issue);
  const one = count === 1;
  const banner = $('#updates');
  banner.classList.toggle('available', count > 0);
  const quiet = !!phone && !busy && !incomplete && !count;
  banner.hidden = quiet;
  const recent = $('#last-check');
  recent.hidden = !quiet || !state.checked;
  if (!recent.hidden) setText(recent, 'Up to date · ' + checkedTime().replace(/^Checked /, ''));
  hero.hidden = count > 0;
  if (hero.hidden) resetDrag();
  let title = 'App updates', detail = checkedTime();
  if (!phone) {
    title = 'Get Hunters';
    detail = 'For Android';
  } else if (busy) {
    title = state.total > 1 ? 'Updating ' + state.position + ' of ' + state.total : 'Installing app';
    detail = app(state.installing).name + ' · Confirm in Android';
  } else if (count) {
    title = one ? '1 update available' : count + ' updates available';
    detail = updates.map(id => app(id).name).join(' · ');
  } else if (incomplete) {
    title = 'Check incomplete';
    detail = 'See details below';
  } else if (state.checked) {
    title = 'Up to date';
  }
  setText($('#update-title'), title);
  setText($('#update-detail'), detail);
  apply.hidden = !count || busy;
  if (count && !busy) {
    apply.dataset.update = one ? updates[0] : 'all';
    setText(apply.querySelector('span'), one ? 'Update app' : 'Update all apps');
    apply.setAttribute('aria-label', one ? 'Update ' + app(updates[0]).name : 'Update all apps');
  }
  check.hidden = busy;
  check.disabled = !!state.checking || busy;
  check.setAttribute('aria-busy', String(!!state.checking));
  setText(check.querySelector('span'), !phone ? 'Download' : state.checking ? 'Checking…' : 'Check updates');
  if (!phone) {
    check.dataset.app = 'hunters';
    check.setAttribute('aria-label','Download Hunters Everything App');
  }
  apply.disabled = !!state.checking || busy;
  for (const button of document.querySelectorAll('article [data-app], #featured [data-app]')) {
    button.disabled = !!state.checking || busy;
  }
}
function render() {
  drawCards();
  drawHero();
  drawUpdates();
}
function showDialog(title, body) {
  dialog.innerHTML = `<div class="line"><h2 id="dialog-title">${title}</h2><button class="close" aria-label="Close">${icon('close')}</button></div>${body}`;
  if (!dialog.open) dialog.showModal();
}
function settings() {
  showDialog('Settings', `<div class="row"><h3>Hunters Everything App</h3>${meta(app('hunters'))}</div>
    ${phone ? '<p>Tap Check updates on the Apps page to check Hunters and your apps. Update all apps installs one at a time, with Hunters last. Confirm each prompt in Android. Cancel to stop.</p><button class="primary" id="direct">Download latest Hunters APK</button><p>Opens the official download in your browser.</p>' : action('hunters',true)}`);
}
function showMessage(t) {
  clearTimeout(messageTimer);
  $('#message').textContent = t;
  $('#message').hidden = false;
  messageTimer = setTimeout(() => $('#message').hidden = true, 4800);
}
function back() {
  if (dialog.open) dialog.close();
  else if (!$('#builtins').hidden) showPage(false);
  else if (search.value) { search.value=''; drawCards(); }
  else return false;
  return true;
}
function catalogKey() {
  // Ignore hidden apps, cache bookkeeping and check timestamps.
  return JSON.stringify(catalogIds().map(id => {
    const {installed, version, size, update, issue} = app(id);
    return [id, installed, version, size, !!update, issue];
  }));
}
function refresh() {
  const before = catalogKey(), order = ordered(featuredIds()).join();
  state = JSON.parse(phone.state());
  // A check usually changes only the timestamp. Keep the same artwork, list,
  // input focus and scroll position unless the catalog itself changed.
  if (catalogKey() !== before) {
    resetDrag();
    if (ordered(featuredIds()).join() !== order) slide = 0;
    drawCards();
    drawHero();
  }
  drawUpdates();
}
const pages = $('#pages'), downloads = $('#downloads'), builtins = $('#builtins');
const scrollPositions = [0, 0];
function showPage(internal) {
  if (pages.hidden) return;
  const current = !builtins.hidden;
  if (current === internal) { window.scrollTo(0, 0); return; }
  scrollPositions[Number(current)] = window.scrollY;
  document.activeElement?.blur();
  resetDrag();
  builtins.hidden = !internal;
  $('#header-check').hidden = internal;
  downloads.hidden = internal;
  $(internal ? '#apps-page' : '#builtins-page').removeAttribute('aria-current');
  $(internal ? '#builtins-page' : '#apps-page').setAttribute('aria-current', 'page');
  window.scrollTo(0, scrollPositions[Number(internal)]);
  phone.pageChanged?.(internal);
}
function widgetHelp(key, result) {
  const label = key === 'notes' ? 'Notes' : 'App Organizer';
  if (result === 'exists') {
    showDialog('Widget already added', '<p>Android already lists the ' + label + ' widget on your home screen. Long-press it and drag the resize handles outward to make it larger. If handles don’t appear, remove just the widget and add it again for the new 2 × 2 size.</p>');
  } else {
    showDialog('Add ' + label, '<p>Long-press an empty area on your home screen. Open Widgets, find Hunters Everything App and drag ' + label + ' to an empty space.</p>');
  }
}
if (phone) {
  const header = $('#header-check');
  header.prepend(check);
  header.hidden = false;
}
if (phone?.organizer && phone?.notes) {
  for (const b of document.querySelectorAll('[data-widget]')) {
    const key = b.dataset.widget;
    $('#' + key + '-art').innerHTML = artwork(key, 'builtin-' + key);
    b.onclick = () => phone.addWidget ? phone.addWidget(key) : widgetHelp(key, 'manual');
  }
  pages.hidden = false;
  document.body.classList.add('with-pages');
  $('#apps-page').onclick = () => showPage(false);
  $('#builtins-page').onclick = () => showPage(true);
  $('#organize').onclick = () => phone.organizer();
  $('#notes').onclick = () => phone.notes();
  if (phone.builtInPage?.()) showPage(true);
}
if (!phone) $('#check i').dataset.icon = 'download';
$('#brand-mark').innerHTML = artwork('hunters', 'brand');
document.querySelectorAll('[data-icon]').forEach(i => i.innerHTML = icon(i.dataset.icon));
search.oninput = drawCards;
$('#sort').onchange = drawCards;
function resetDrag() {
  drag = null;
  feature.style.removeProperty('transform');
}
function moveSlide(direction) {
  const count = featuredIds().length;
  slide = (slide + direction + count) % count;
  drawHero();
  if (!reducedMotion.matches) {
    slideMotion?.cancel();
    slideMotion = feature.animate([
      { transform: 'translateX(' + direction * 12 + '%)', opacity: .6 },
      { transform: 'translateX(0)', opacity: 1 }
    ], {duration: 210, easing: 'ease-out'});
  }
}
$('.pager').onclick = e => {
  const button = e.target.closest('button');
  if (button) moveSlide(button === $('.pager button') ? -1 : 1);
};

// Leave vertical scrolling and pinch zoom to Android. Capture only a horizontal drag,
// so a tap still reaches the app button and a swipe over it cannot trigger an install.
hero.addEventListener('pointerdown', e => {
  if (e.pointerType === 'mouse') return;
  resetDrag();
  if (!e.isPrimary) return;
  slideMotion?.cancel();
  drag = {id: e.pointerId, x: e.clientX, y: e.clientY, horizontal: false};
});
hero.addEventListener('pointermove', e => {
  if (!drag || drag.id !== e.pointerId) return;
  const dx = e.clientX - drag.x, dy = e.clientY - drag.y;
  if (!drag.horizontal) {
    if (Math.max(Math.abs(dx), Math.abs(dy)) < 9) return;
    if (Math.abs(dx) < Math.abs(dy) * 1.25) return resetDrag();
    drag.horizontal = true;
    hero.setPointerCapture(e.pointerId);
  }
  if (!reducedMotion.matches) {
    feature.style.transform = 'translateX(' + Math.max(-64, Math.min(64, dx * .45)) + 'px)';
  }
});
// Once we own the swipe, prevent a browser fling from swallowing the next tap.
hero.addEventListener('touchmove', e => {
  if (drag?.horizontal && e.cancelable) e.preventDefault();
}, {passive: false});
hero.addEventListener('pointerup', e => {
  if (!drag || drag.id !== e.pointerId) return;
  const dx = e.clientX - drag.x, dy = e.clientY - drag.y;
  const change = drag.horizontal && Math.abs(dx) >= Math.min(52, hero.clientWidth * .12)
    && Math.abs(dx) > Math.abs(dy) * 1.25;
  const offset = feature.style.transform;
  resetDrag();
  if (change) moveSlide(dx < 0 ? 1 : -1);
  else if (offset) slideMotion = feature.animate([{transform: offset}, {transform: 'none'}], 140);
});
hero.addEventListener('pointercancel', resetDrag);
hero.addEventListener('lostpointercapture', e => {
  // The original button loses its implicit capture when the banner takes over.
  if (e.target === hero && e.pointerId === drag?.id) resetDrag();
});
document.addEventListener('click', e => {
  const b = e.target.closest('button');
  if (!b) return;
  if (b.id === 'home') { showPage(false); window.scrollTo(0,0); }
  if (b.id === 'clear') { search.value=''; drawCards(); search.focus(); }
  if (b.id === 'settings') settings();
  if (b.id === 'direct' && phone) { phone.downloadHunters(); return; }
  if (b.classList.contains('close')) dialog.close();
  if (b.hasAttribute('data-waiting')) {
    const item = app(b.dataset.waiting);
    showDialog(item.name, item.issue ? '<p>'+escapeText(item.issue)+'</p>' :
      '<p>There’s no signed APK available yet. The download will appear after the next check finds a signed release.</p>');
  }
  if (state.installing || state.checking) return;
  if (b.id === 'check' && phone) {
    state.checking = true;
    drawUpdates();
    phone.check();
    return;
  }
  if (b === apply) {
    phone.update(b.dataset.update);
    return;
  }
  if (b.dataset.app) {
    const id = b.dataset.app;
    if (phone && app(id).update) phone.update(id);
    else if (phone) phone.select(id);
    else {
      const link = document.createElement('a');
      link.href = 'downloads/' + app(id).file;
      link.download = app(id).file;
      link.click();
    }
  }
});
render();
