const $ = s => document.querySelector(s);
const catalog = {
  player: {
    name: 'Drift Player', category: 'Media',
    summary: 'Play videos with picture-in-picture, background audio, and saved progress.',
    feature: 'Watch your videos in picture-in-picture or keep listening with the screen off.',
    file: 'DriftPlayer.apk', version: '2.10', size: 5209359
  },
  bills: {
    name: 'WIMPD', category: 'Finance',
    summary: 'Track recurring bills, mark payments as paid, and get due date reminders.',
    feature: 'Stay ahead of monthly bills with offline payment tracking and timely reminders.',
    file: 'WIMPD.apk', version: '1.1.0', size: 275436
  },
  vault: {
    name: 'Account Security', category: 'Security',
    summary: 'Store passwords in an encrypted vault and sync accounts across devices.'
  },
  hunters: { name: 'Hunters All in One App', category: 'App library', file: 'Hunters.apk', version: '1.0.1' }
};
const ids = ['player','bills','vault'];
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
  return {...catalog[id], ...state.apps[id]};
}
function meta(item) {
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
function drawHero() {
  const id = ids[slide], a = app(id);
  $('#hero').classList.toggle('purple', slide === 1);
  $('#featured').innerHTML = `<h1>${a.name}</h1><p>${a.feature}</p><div class="row">${action(id,true)}${meta(a)}</div>`;
}
function drawCards() {
  const q = search.value.trim().toLowerCase();
  const visible = ids.filter(id => {
    const a = app(id);
    return [a.name, a.category, a.summary].join(' ').toLowerCase().includes(q);
  });
  const order = $('#sort').value;
  $('.sort').classList.toggle('active',order !== 'default');
  if (order === 'name') visible.sort((a,b) => app(a).name.localeCompare(app(b).name));
  if (order === 'size') visible.sort((a,b) => (app(a).size || Infinity) - (app(b).size || Infinity));
  $('#count').textContent = visible.length;
  $('#cards').innerHTML = visible.map(id => {
    const a = app(id);
    return `<article><div class="title">${artwork(id)}<div><h3>${a.name}</h3><small>${a.category}</small></div></div>
      <p>${a.summary}</p><div class="actions">${meta(a)}${action(id)}</div></article>`;
  }).join('') || '<div class="empty"><h3>No matching apps</h3><button class="secondary" id="clear">Clear search</button></div>';
}
function drawUpdates() {
  const all = ['hunters', ...ids];
  const count = all.filter(id => app(id).update).length;
  $('#badge').hidden = count === 0;
  $('#badge').textContent = count || '';
  $('#github').classList.toggle('connected',!!state.connected);
  if (page !== 'updates') return;
  const status = !phone ? 'Install Hunters All in One App on Android for automatic updates.' :
    !state.connected ? 'Connect GitHub to check private releases for Hunters All in One App and your apps.' :
    state.checking ? 'Checking GitHub…' :
    state.checked ? 'Last check · ' + new Date(state.checked).toLocaleString() : 'Ready to check GitHub.';
  $('#updates').innerHTML = `<h2>Updates</h2>
    <div class="panel"><div class="line"><div><h3>${phone ? 'Automatic updates' : 'Hunters All in One App for Android'}</h3>
      <p>${status}</p></div>${!phone ? action('hunters', true) :
      state.connected ? '<button class="primary" id="check" '+(state.checking?'disabled':'')+'>Check now</button>' :
      '<button class="primary" data-connect>Connect GitHub</button>'}</div>
      ${phone && state.connected ? '<p>'+ (state.auto ? 'Unmetered updates enabled. Android may ask for approval.' : 'Automatic updates are off.') +'</p>' : ''}
    </div><div class="panel">${all.map(id => {
      const a = app(id);
      const detail = a.update ? 'Update available' : a.installed ? 'Installed · v' + escapeText(a.installed) : a.version ? 'Available · v' + escapeText(a.version) : 'Waiting for a signed release';
      return `<div class="row"><div class="title">${artwork(id)}<div><h3>${a.name}</h3><small>${detail}</small>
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
  showDialog('Settings', `<div class="row"><h3>GitHub</h3><small>${state.connected ? 'Connected' : 'Not connected'}</small></div>
    <p>${phone ? 'Drift Player and WIMPD are bundled. Connect GitHub for new versions and signed releases.' : 'GitHub sync runs in the Android app. This browser shows the bundled versions.'}</p>
    ${phone ? `<button class="primary" data-connect>${state.connected ? 'Replace token' : 'Connect GitHub'}</button>
       ${state.connected ? '<button class="secondary" style="margin-top:10px" id="forget">Disconnect</button>' : ''}` : action('hunters',true)}
    ${phone ? `<label class="row"><h3>Automatic updates</h3>
      <input type="checkbox" id="auto" ${state.auto ? 'checked' : ''}></label>
      <p>Check on unmetered networks every 6 hours and update installed apps, including Hunters All in One App. Android may need your approval.</p>` : ''}
    <div class="row"><h3>Hunters All in One App</h3>${meta(app('hunters'))}</div>`);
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
  state = JSON.parse(phone.state());
  render();
}
document.querySelectorAll('[data-icon]').forEach(i => i.innerHTML = icon(i.dataset.icon));
search.oninput = drawCards;
$('#sort').onchange = drawCards;
$('.pager').onclick = () => { slide = 1-slide; drawHero(); };
document.addEventListener('click', e => {
  const b = e.target.closest('button');
  if (!b) return;
  if (b.dataset.page) showPage(b.dataset.page);
  if (b.id === 'clear') { search.value=''; drawCards(); search.focus(); }
  if (b.id === 'github' && state.connected) showPage('updates');
  else if (b.id === 'settings' || b.id === 'github') settings();
  if (b.classList.contains('close')) dialog.close();
  if (b.hasAttribute('data-waiting')) {
    const item = app(b.dataset.waiting);
    showDialog(item.name, item.issue ? '<p>'+escapeText(item.issue)+'</p>' :
      '<p>There’s no signed APK available yet. Hunters All in One App will check for the next release when GitHub is connected.</p>');
  }
  if (b.hasAttribute('data-connect')) { dialog.close(); phone.connect(); }
  if (b.id === 'check') phone.check();
  if (b.id === 'forget') { dialog.close(); phone.disconnect(); }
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
dialog.onchange = e => { if(e.target.id === 'auto') phone.automatic(e.target.checked); };
render();
