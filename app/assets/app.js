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
    file: 'DriftPlayer.apk', version: '2.15', size: 5303791
  },
  bills: {
    name: 'WIMPD', category: 'Finance', platforms: ['android'],
    summary: 'Track bills and get reminders before they’re due.',
    feature: 'See what’s due this month and mark bills paid, even offline.',
    file: 'WIMPD.apk', version: '1.3.0', size: 291818
  },
  vault: {
    name: 'Account Security', category: 'Security', platforms: ['android', 'windows'],
    summary: 'Store passwords in an encrypted vault and sync accounts across devices.'
  },
  hunters: { name: 'Hunters Everything App', category: 'App library', platforms: ['android'], file: 'Hunters-Everything-App.apk', version: '1.1.3' }
};
const bundled = ['player','bills'];
const phone = window.Hunters;
const dialog = $('dialog');
const search = $('input[type=search]');
let state = phone ? JSON.parse(phone.state()) : {apps: {}};
let page = 'apps', slide = 0, messageTimer;

function escapeText(t) {
  const span = document.createElement('span');
  span.textContent = t;
  return span.innerHTML;
}
function app(id) {
  const item = {...catalog[id], ...state.apps[id]};
  // A recognized timer installation takes the existing slot, never a second download.
  if (id === 'player' && item.timerOnly) {
    item.name = 'Drift Player Timer';
    item.summary = 'An external video player for Stremio with a repeating timer.';
    item.feature = 'Watch movies and shows from Stremio with optional timer alerts.';
  }
  return item;
}
function catalogIds() {
  // An installed vault alone does not establish that a safe APK is available.
  return state.apps.vault?.downloadable ? [...bundled, 'vault'] : bundled;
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
const timerStatus = 'Installed · Up to date';
function versions(item) {
  return 'v' + escapeText(item.installed) + ' → v' + escapeText(item.version);
}
function meta(item) {
  if (item.timerOnly) return `<span class="meta">${timerStatus}</span>`;
  if (item.update) return `<span class="meta">${versions(item)}</span>`;
  if (!item.version) return '<span class="meta">No release yet</span>';
  const size = item.size >= 1000000 ? (item.size / 1000000).toFixed(1) + ' MB' : Math.ceil(item.size / 1000) + ' KB';
  return `<span class="meta">v${escapeText(item.version)}${item.size ? '<b></b>' + size : ''}</span>`;
}
function action(id, primary = false) {
  const a = app(id);
  if (!a.version && !a.installed) return `<button class="waiting" data-waiting="${id}">${icon('clock')}Pending</button>`;
  const [symbol,label] = a.update ? ['refresh','Update'] : a.installed ? ['open','Open'] : ['download','Download'];
  return `<button class="${primary ? 'primary' : 'secondary'}" data-app="${id}" aria-label="${label} ${a.name}">${icon(symbol)}${label}</button>`;
}
function availability(a) {
  const supported = a.platforms.map(key => platforms[key]);
  const labels = supported.map(p => p.label).join(', ');
  return `<span class="platforms" role="group" aria-label="Available on ${labels}">${supported.map(p =>
    `<span class="platform">${icon(p.icon)}${p.label}</span>`).join('')}</span>`;
}
function drawHero() {
  const id = ordered(bundled)[slide], a = app(id);
  $('#hero').dataset.theme = id;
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
    return `<article data-theme="${id}"><div class="title">${artwork(id)}<div><h3>${a.name}</h3><div class="facts"><small>${a.category}</small>${availability(a)}</div></div></div>
      <p>${a.summary}</p><div class="actions">${meta(a)}${action(id)}</div></article>`;
  }).join('') || '<div class="empty"><h3>No matching apps</h3><button class="secondary" id="clear">Clear search</button></div>';
}
function drawUpdates() {
  const all = ordered(['hunters', ...catalogIds()]);
  const count = all.filter(id => app(id).update).length;
  $('#badge').hidden = count === 0;
  $('#badge').textContent = count || '';
  if (page !== 'updates') return;
  const incomplete = all.some(id => app(id).issue);
  const result = count ? count + (count === 1 ? ' update available' : ' updates available') :
    incomplete ? 'Some apps could not be checked' :
    state.checked ? 'No updates found' : 'Ready to check for updates';
  const status = !phone ? 'Install Hunters Everything App on Android to check for updates.' :
    state.checking ? 'Checking for new releases…' :
    result + (state.checked ? ' · Last check ' + new Date(state.checked).toLocaleString() : '');
  $('#updates').innerHTML = `<h2>Updates</h2>
    <div class="panel"><div class="line"><div><h3>${phone ? 'Manual updates' : 'Hunters Everything App for Android'}</h3>
      <p>${status}</p></div>${!phone ? action('hunters', true) :
      '<button class="primary" id="check" '+(state.checking?'disabled':'')+'>Check now</button>'}</div>
      ${phone ? '<p>Hunters downloads and verifies new versions. Tap Update to install one.</p>' : ''}
    </div><div class="panel">${all.map(id => {
      const a = app(id);
      const detail = a.timerOnly ? timerStatus :
        a.update ? versions(a) : a.installed ? 'Installed · v' + escapeText(a.installed) : a.version ? 'Available · v' + escapeText(a.version) : 'Waiting for a signed release';
      return `<div class="row" data-theme="${id}"><div class="title">${artwork(id)}<div><h3>${a.name}</h3><small>${detail}</small>${availability(a)}
        ${a.issue ? '<p>'+escapeText(a.issue)+'</p>' : ''}</div></div>
        ${id === 'hunters' && !a.update ? '' : action(id)}</div>`;
    }).join('')}</div>`;
}
function render() {
  $('#hero').hidden = $('#catalog').hidden = page !== 'apps';
  $('#updates').hidden = page !== 'updates';
  document.querySelectorAll('nav button').forEach(b => {
    if (page === b.dataset.page) b.setAttribute('aria-current','page');
    else b.removeAttribute('aria-current');
  });
  if (page === 'apps') {
    $('#updates').replaceChildren();
    drawHero();
    drawCards();
  } else {
    $('#cards').replaceChildren();
    $('#featured').replaceChildren();
  }
  drawUpdates();
}
function showDialog(title, body) {
  dialog.innerHTML = `<div class="line"><h2 id="dialog-title">${title}</h2><button class="close" aria-label="Close">${icon('close')}</button></div>${body}`;
  if (!dialog.open) dialog.showModal();
}
function settings() {
  showDialog('Settings', `<div class="row"><h3>Hunters Everything App</h3>${meta(app('hunters'))}</div>
    ${phone ? '<p>Use Updates → Check now to check this app and the catalog. No background checks run.</p>' : action('hunters',true)}`);
}
function showMessage(t) {
  clearTimeout(messageTimer);
  $('#message').textContent = t;
  $('#message').hidden = false;
  messageTimer = setTimeout(() => $('#message').hidden = true, 4800);
}
function showPage(next) {
  page = next;
  render();
  window.scrollTo(0,0);
}
function back() {
  if (dialog.open) dialog.close();
  else if (page !== 'apps') showPage('apps');
  else if (search.value) { search.value=''; drawCards(); }
  else return false;
  return true;
}
function refresh() {
  const previousFirst = ordered(bundled)[0];
  state = JSON.parse(phone.state());
  if (ordered(bundled)[0] !== previousFirst) slide = 0;
  render();
}
$('#brand-mark').innerHTML = artwork('hunters', 'brand');
document.querySelectorAll('[data-icon]').forEach(i => i.innerHTML = icon(i.dataset.icon));
search.oninput = drawCards;
$('#sort').onchange = drawCards;
$('.pager').onclick = () => { slide = 1-slide; drawHero(); };
document.addEventListener('click', e => {
  const b = e.target.closest('button');
  if (!b) return;
  if (b.dataset.page) showPage(b.dataset.page);
  if (b.id === 'clear') { search.value=''; drawCards(); search.focus(); }
  if (b.id === 'settings') settings();
  if (b.classList.contains('close')) dialog.close();
  if (b.hasAttribute('data-waiting')) {
    const item = app(b.dataset.waiting);
    showDialog(item.name, item.issue ? '<p>'+escapeText(item.issue)+'</p>' :
      '<p>There’s no signed APK available yet. The download will appear after the next check finds a signed release.</p>');
  }
  if (b.id === 'check') { b.disabled = true; phone.check(); }
  if (b.dataset.app) {
    const id = b.dataset.app;
    if (phone) phone.select(id);
    else {
      const link = document.createElement('a');
      link.href = 'downloads/' + app(id).file;
      link.download = app(id).file;
      link.click();
    }
  }
});
render();
