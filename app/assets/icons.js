function classicH(key) {
  const star = (x, y, scale) => `<path fill="#efffff" transform="translate(${x} ${y}) scale(${scale})"
    d="M0 -5Q.65 -.6 4 0Q.65 .6 0 5Q-.65 .6 -4 0Q-.65 -.6 0 -5Z"/>`;
  return `<svg class="art" viewBox="0 0 100 100" aria-hidden="true" xmlns="http://www.w3.org/2000/svg">
    <defs><clipPath id="${key}-cut"><rect x=".5" y=".5" width="99" height="99" rx="24"/></clipPath></defs>
    <g clip-path="url(#${key}-cut)">
      <g class="sky">
        <rect x="-25" y="-25" width="150" height="150" fill="#093647"/>
        <path fill="#09635f" d="M-25 37L26 79L49 92L83 75L125 24V125H-25Z"/>
        ${star(20, 21, 1.25)}${star(82, 75, .95)}
      </g>
      <g class="symbol">
        <path fill="#66EFD2" d="M32 23H49L43 43H59L65 23H82L66 77H49L55 57H39L33 77H16Z"/>
        <path fill="#ffffff" d="M43 43H59L55 57H39Z"/>
      </g>
    </g>
    <rect class="rim" x=".5" y=".5" width="99" height="99" rx="24" fill="none" stroke="#b4faff" stroke-opacity=".23"/>
  </svg>`;
}

// The header, launcher and catalog share the same artwork. Each instance gets
// its own paint IDs so multiple copies can be on screen at once.
function artwork(app, key = app) {
  if (app === 'hunters') return classicH(key);
  const [night, sky, glow, light, mid, deep] = {
    player:  ['#042437','#008597','#24ffd4','#e1fff5','#69ffd6','#0097a4'],
    bills:   ['#211352','#5936bb','#c379ff','#fff4ff','#c1a1ff','#6546e7'],
    vault:   ['#471531','#b44220','#ffa43c','#fffbd6','#ffd369','#e6620c']
  }[app];
  const paint = name => `url(#${key}-${name})`;
  const gradient = (name, xy, colors) => `<linearGradient id="${key}-${name}" ${xy}>
    ${colors.map((color, i) => `<stop offset="${i/(colors.length-1)}" stop-color="${color}"/>`).join('')}
  </linearGradient>`;
  const mark = {
    player: `
      <path d="M26 26C26 19 33 16 39 19L80 42Q90 49 80 56L39 80C32 84 26 80 26 73Z" fill="${paint('face')}"/>
      <path d="M26 68L26 41Q32 51 46 50Q60 50 71 39Q63 62 26 68" fill="${deep}"/>
      <path d="M26 51Q48 62 71 39Q65 63 26 73Z" fill="${night}"/>
      <path d="M26 73Q27 62 47 57Q65 53 71 39Q72 49 62 60L38 80Q26 85 26 73Z" fill="${paint('ribbon')}"/>
      <path d="M27 70Q31 60 47 57Q64 53 71 39Q65 55 48 59Q33 63 27 70" fill="#fff"/>`,
    bills: `
      <g transform="rotate(-15 47 44)">
        <rect x="17" y="22" width="62" height="42" rx="9" fill="${paint('fold')}" stroke="${light}" stroke-width="1.5"/>
        <rect x="17" y="31" width="62" height="8" fill="${night}" opacity=".68"/>
      </g>
      <g transform="rotate(7 55 57)">
        <rect x="21" y="35" width="65" height="45" rx="10" fill="${deep}"/>
        <rect x="21" y="32" width="65" height="45" rx="10" fill="${paint('face')}" stroke="${light}" stroke-width="1.5"/>
        <path d="M22 67Q62 66 85 42V67Q85 76 76 76H31Q22 76 22 67Z" fill="${mid}" opacity=".45"/>
        <path d="M41 55L50 63L67 44" fill="none" stroke="#4925a0" stroke-width="7.5" stroke-linecap="round" stroke-linejoin="round"/>
      </g>`,
    vault: `
      <path d="M46 15Q50 13 54 15L78 25Q82 26 82 31V45Q82 70 54 84Q50 86 46 84Q18 70 18 45V31Q18 26 22 25Z" fill="${paint('face')}"/>
      <path d="M50 20L76 31V45Q76 66 50 79Q24 66 24 45V31Z" fill="${paint('fold')}"/>
      <path d="M50 23L73 33V45Q73 64 50 76Q27 64 27 45V33Z" fill="${paint('face')}"/>
      <path d="M50 23L73 33V45Q73 64 50 76Z" fill="${paint('fold')}" opacity=".77"/>
      <path d="M45 51A10 10 0 1 1 55 51L58 63H42Z" fill="#65200e"/>`
  }[app];
  const star = (x,y,s) => `<path transform="translate(${x} ${y}) scale(${s})" d="M0 -6Q.8 -.7 5 0Q.8 .7 0 6Q-.8 .7 -5 0Q-.8 -.7 0 -6" fill="white"/>`;
  return `<svg class="art" viewBox="0 0 100 100" aria-hidden="true" xmlns="http://www.w3.org/2000/svg">
    <defs>
      ${gradient('sky','x2="0" y2="1"',[night,sky,glow,night])}
      ${gradient('face','x1=".25" y1=".05" x2=".62" y2="1"',['#fff',light,mid])}
      ${gradient('fold','x1=".35" y1=".23" x2=".65" y2="1"',[deep,mid])}
      ${gradient('ribbon','x1="0" y1=".8" x2=".9" y2=".35"',[mid,'#fff',mid])}
      ${gradient('edge','x2=".15" y2="1"',[light,sky,night])}
      <radialGradient id="${key}-aura"><stop stop-color="${glow}"/><stop offset="1" stop-color="${glow}" stop-opacity="0"/></radialGradient>
      <clipPath id="${key}-cut"><rect x="1" y="1" width="98" height="98" rx="24"/></clipPath>
    </defs>
    <g clip-path="${paint('cut')}">
      <g class="sky">
        <rect x="-26" y="-26" width="152" height="152" fill="${night}"/>
        <rect width="152" x="-26" height="105" fill="${paint('sky')}"/>
        <ellipse cx="18" cy="50" rx="60" ry="59" fill="${paint('aura')}" opacity=".52"/>
        <path d="M-26 56L-5 42L9 59L17 53L49 85L80 59L88 64L101 44L126 58V111H-26Z" fill="${sky}" opacity=".81"/>
        <path d="M-26 49L-7 52L18 78L26 72L49 90L67 79L72 82L96 58L126 50V126H-26Z" fill="${night}" opacity=".64"/>
        <path d="M-26 52L-6 69L20 87L40 91L60 91L81 84L104 68L126 64V126H-26Z" fill="${night}"/>
        <path d="M23 17L45 6L25 18Z" fill="${light}" opacity=".65"/>
        ${star(11,36,.71)}${star(87,23,.6)}${star(55,10,.52)}
        <g fill="${light}"><circle cx="13" cy="22" r="1.1"/><circle cx="23" cy="24" r="1"/>
          <circle cx="86" cy="39" r="1.3"/><circle cx="68" cy="10" r="1.2"/><circle cx="92" cy="51" r=".9"/></g>
      </g>
      <g class="symbol" style="filter:drop-shadow(0px 4px 3px #0006)">${mark}</g>
    </g>
    <rect class="rim" x="1" y="1" width="98" height="98" rx="24" fill="none" stroke="${paint('edge')}" stroke-opacity=".63" stroke-width="2"/>
  </svg>`;
}

function icon(name) {
  const paths = {
    phone:'<rect x="5.5" y="2" width="13" height="20" rx="3"/><path d="M10.5 18.5h3"/>',
    desktop:'<rect x="2" y="3" width="20" height="14" rx="2.5"/><path d="M12 17v4m-4 0h8"/>',
    globe:'<circle cx="12" cy="12" r="10"/><ellipse cx="12" cy="12" rx="4" ry="10"/><path d="M2 12h20"/>',
    apps:'<rect x="3" y="3" width="7" height="7" rx="1.6"/><rect x="14" y="3" width="7" height="7" rx="1.6"/><rect x="3" y="14" width="7" height="7" rx="1.6"/><rect x="14" y="14" width="7" height="7" rx="1.6"/>',
    refresh:'<path d="M21 10a9 9 0 0 0-15-4l-3 4m0-6v6h6m-6 4a9 9 0 0 0 15 4l3-4m0 6v-6h-6"/>',
    gear:'<path d="M10 2h4l.7 2.7 2.1 1.2 2.7-.7 2 3.5-1.9 2v2.6l1.9 2-2 3.5-2.7-.7-2.1 1.2L14 22h-4l-.7-2.7-2.1-1.2-2.7.7-2-3.5 1.9-2v-2.6l-1.9-2 2-3.5 2.7.7 2.1-1.2Z"/><circle cx="12" cy="12" r="3.4"/>',
    search:'<circle cx="10.5" cy="10.5" r="7.5"/><path d="m16 16 5 5"/>',
    sort:'<path d="M7 4v16m-4-4 4 4 4-4M17 20V4m-4 4 4-4 4 4"/>',
    download:'<path d="M12 3v12m-5-5 5 5 5-5M4 15v4q0 2 2 2h12q2 0 2-2v-4"/>',
    star:'<path fill="currentColor" stroke="none" d="M10 2q1 9 9 10-8 1-9 10-1-9-9-10 8-1 9-10ZM19 0q.5 4.5 5 5-4.5.5-5 5-.5-4.5-5-5 4.5-.5 5-5ZM20 15q.3 3.7 4 4-3.7.3-4 4-.3-3.7-4-4 3.7-.3 4-4Z"/>',
    next:'<path d="M9 5l7 7-7 7"/>', prev:'<path d="M15 5l-7 7 7 7"/>',
    close:'<path d="m6 6 12 12M6 18 18 6"/>',
    clock:'<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
    open:'<path d="M6 18 18 6M7 6h11v11"/>'
  };
  return `<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${paths[name]}</svg>`;
}
