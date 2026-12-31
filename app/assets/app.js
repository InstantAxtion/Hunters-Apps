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
  hunters: { name: 'Hunters Everything App', category: 'App library', platforms: ['android'], file: 'Hunters-Everything-App.apk', version: '1.2.0', summary: 'Browse, install and update your apps in one place.' }
};
const bundled = ['player','bills'];
const phone = window.Hunters;
const dialog = $('dialog');
const search = $('input[type=search]');
let state = phone ? JSON.parse(phone.state()) : {apps: {}};
let slide = 0, messageTimer;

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
  const ids = [...bundled];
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
    const category = a.update ? 'Update available' : a.installed && !a.timerOnly ? 'Installed' : a.category;
    return `<article data-theme="${id}" class="${a.update ? 'upgrade' : ''}"><div class="title">${artwork(id)}<div><h3>${a.name}</h3><div class="facts"><small>${category}</small>${availability(a)}</div></div></div>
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
  $('#hero').hidden = count > 0;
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
  setText(check.querySelector('span'), !phone ? 'Download' : state.checking ? 'Checking…' : 'Check now');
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
    ${phone ? '<p>Tap Check now on the home screen to check Hunters and your apps. Update all apps installs one at a time, with Hunters last. Confirm each prompt in Android. Cancel to stop.</p>' : action('hunters',true)}`);
}
function showMessage(t) {
  clearTimeout(messageTimer);
  $('#message').textContent = t;
  $('#message').hidden = false;
  messageTimer = setTimeout(() => $('#message').hidden = true, 4800);
}
function back() {
  if (dialog.open) dialog.close();
  else if (search.value) { search.value=''; drawCards(); }
  else return false;
  return true;
}
function catalogKey() {
  // Ignore hidden apps, cache bookkeeping and check timestamps.
  return JSON.stringify(catalogIds().map(id => {
    const {installed, version, size, update, timerOnly, issue} = app(id);
    return [id, installed, version, size, !!update, !!timerOnly, issue];
  }));
}
function refresh() {
  const before = catalogKey(), first = ordered(bundled)[0];
  state = JSON.parse(phone.state());
  // A check usually changes only the timestamp. Keep the same artwork, list,
  // input focus and scroll position unless the catalog itself changed.
  if (catalogKey() !== before) {
    if (ordered(bundled)[0] !== first) slide = 0;
    drawCards();
    drawHero();
  }
  drawUpdates();
}
if (!phone) $('#check i').dataset.icon = 'download';
$('#brand-mark').innerHTML = artwork('hunters', 'brand');
document.querySelectorAll('[data-icon]').forEach(i => i.innerHTML = icon(i.dataset.icon));
search.oninput = drawCards;
$('#sort').onchange = drawCards;
$('.pager').onclick = () => { slide = 1-slide; drawHero(); };
document.addEventListener('click', e => {
  const b = e.target.closest('button');
  if (!b) return;
  if (b.id === 'home') window.scrollTo(0,0);
  if (b.id === 'clear') { search.value=''; drawCards(); search.focus(); }
  if (b.id === 'settings') settings();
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
