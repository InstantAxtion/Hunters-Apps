// The shared 100-unit viewport is the visible face of each Android adaptive icon.
function artwork(app, key = app) {
  const [night, mid, light, edge, base] = {
    hunters: ['#191541','#513AC8','#AA99FF','#DCD7FF','#8272FF'],
    organizer: ['#151C55','#5A51D8','#74E9FF','#CFE5FF','#7E85FF'],
    notes:   ['#582241','#BC4A32','#FFD078','#FFE6A9','#FF963C'],
    player:  ['#061F51','#155BAF','#72D7FF','#CBF6FF','#25A3F8'],
    bills:   ['#41142D','#B1324A','#FFB16B','#FFDFB2','#FF7556'],
    vault:   ['#242342','#354774','#96C7FB','#DAF1FF','#6C92ED']
  }[app];
  const paint = name => `url(#${key}-${name})`;
  const gradient = (name, colors, direction='x1=".25" x2=".7" y2="1"') =>
    `<linearGradient id="${key}-${name}" ${direction}>${colors.map((c,i) =>
      `<stop offset="${i/(colors.length-1)}" stop-color="${c}"/>`).join('')}</linearGradient>`;
  const face = paint('face'), tint = paint('tint'), ink = paint('ink');
  const marks = {
    hunters: `
      <path fill="${ink}" d="M17 61Q14 64 19 67L45 81Q50 84 55 81L81 67Q86 64 83 61L76 57H24Z"/>
      <path fill="${tint}" d="M17 48Q14 51 19 54L45 68Q50 71 55 68L81 54Q86 51 83 48L76 44H24Z"/>
      <path fill="${face}" fill-rule="evenodd" d="M17 34L45 19Q50 16 55 19L83 34Q88 37 83 40L55 55Q50 58 45 55L17 40Q12 37 17 34Z
        M43 28L28 36Q26 37 28 38L43 46L48 43L37 37L48 31Z M57 28L52 31L63 37L52 43L57 46L72 38Q74 37 72 36Z"/>
      <path d="M34 58L46 64Q50 66 54 64L66 58L53 65Q50 66.5 47 65Z" fill="#fff" opacity=".65"/>`,
    organizer: `
      <path fill="${ink}" d="M16 32Q16 25 23 25H41L49 33H76Q84 33 84 41V67Q84 76 75 76H25Q16 76 16 67Z"/>
      <path fill="${tint}" d="M22 38Q22 34 27 34L73 28Q78 27 78 33V67H22Z"/>
      <path fill="${face}" fill-rule="evenodd" d="M14 47Q13 40 21 40H79Q87 40 86 47L82 68Q81 75 74 75H26Q19 75 18 68Z M38 52Q34 55 38 58H62Q66 55 62 52Z"/>
      <path fill="#fff" opacity=".7" d="M27 25H40L48 32H44L39 28Z"/>`,
    notes: `
      <path fill="${ink}" d="M22 25Q22 18 30 18H70Q78 18 78 26V74Q78 82 70 82H30Q22 82 22 74Z"/>
      <path fill="${tint}" d="M22 42H78V68Q78 76 70 76H30Q22 76 22 68Z"/>
      <path fill="${face}" fill-rule="evenodd" d="M22 25Q22 17 30 17H70Q78 17 78 25V55L60 73H30Q22 73 22 65Z M35 32Q32 35 35 38H65Q68 35 65 32Z M35 44Q32 47 35 50H59Q62 47 59 44Z M35 56Q32 59 35 62H48Q51 59 48 56Z"/>
      <path fill="${tint}" d="M60 73V62Q60 55 67 55H78Z"/>`,
    player: `
      <path fill="${face}" d="M27 70V26Q27 14 38 20L78 43Q89 49 78 56L74 58C63 47 54 49 43 56Q31 64 27 70Z"/>
      <path fill="${tint}" d="M27 71C40 70 49 45 74 58L62 65C47 60 40 78 29 79Q27 77 27 71Z"/>
      <path fill="${ink}" d="M29 79C41 81 49 63 62 65L39 79Q33 83 29 79Z"/>`,
    bills: `
      <path fill="${ink}" d="M19 41H81V68Q81 80 69 80H31Q19 80 19 68Z"/>
      <path fill="${face}" fill-rule="evenodd" d="M19 39H81V64Q81 76 69 76H31Q19 76 19 64Z
        M33 57Q31 54 34 52Q36 50 39 52L46 59L61 44Q64 42 66 44Q69 47 66 50L49 67Q46 70 43 67Z"/>
      <path fill="${tint}" d="M19 39V35Q19 23 31 23H69Q81 23 81 35V39Z"/>
      <path fill="#fff" d="M31 21A4 4 0 0 1 39 21V30A4 4 0 0 1 31 30ZM61 21A4 4 0 0 1 69 21V30A4 4 0 0 1 61 30Z"/>`,
    vault: `<path fill="${face}" fill-rule="evenodd" d="M50 15L79 26V46Q79 70 50 85Q21 70 21 46V26Z M46 51A10 10 0 1 1 54 51L58 63H42Z"/>`
  };
  return `<svg class="art" viewBox="0 0 100 100" aria-hidden="true" xmlns="http://www.w3.org/2000/svg">
    <defs>
      ${gradient('sky',[night,mid,base], 'gradientUnits="userSpaceOnUse" x1="34" y1="-5" x2="62" y2="113"')}
      ${gradient('face',['#FFFFFF','#FFFFFF',edge])}
      ${gradient('tint',[edge,light,base], 'x1="0" x2="1" y1=".4" y2=".6"')}
      ${gradient('ink',[light,base,mid],'x1="0" x2="1" y1=".45" y2=".55"')}
      <clipPath id="${key}-cut"><rect x=".5" y=".5" width="99" height="99" rx="23"/></clipPath>
    </defs>
    <g clip-path="${paint('cut')}">
      <g class="sky">
        <path fill="${paint('sky')}" d="M-25 -25H125V125H-25Z"/>
        <path fill="${light}" opacity=".12" d="M-25 81Q26 23 125 9V-25H-25Z"/>
        <path fill="${night}" opacity=".35" d="M-25 63Q33 107 125 44V125H-25Z"/>
        <path fill="${night}" opacity=".46" d="M-25 73Q45 115 125 54V125H-25Z"/>
      </g>
      <g class="symbol" style="filter:drop-shadow(0 2px 2.6px #0a061b4d)">${marks[app]}</g>
    </g>
    <rect class="rim" x=".5" y=".5" width="99" height="99" rx="23" fill="none" stroke="white" stroke-opacity=".21"/>
  </svg>`;
}

function icon(name) {
  const paths = {
    phone:'<rect x="5.5" y="2" width="13" height="20" rx="3"/><path d="M10.5 18.5h3"/>',
    desktop:'<rect x="2" y="3" width="20" height="14" rx="2.5"/><path d="M12 17v4m-4 0h8"/>',
    globe:'<circle cx="12" cy="12" r="10"/><ellipse cx="12" cy="12" rx="4" ry="10"/><path d="M2 12h20"/>',
    layers:'<path d="m12 2 10 5-10 5L2 7l10-5Zm-10 10 10 5 10-5M2 17l10 5 10-5"/>',
    addWidget:'<rect x="3" y="3" width="7" height="7" rx="1.6"/><rect x="3" y="14" width="7" height="7" rx="1.6"/><rect x="14" y="14" width="7" height="7" rx="1.6"/><path d="M14 6.5h7M17.5 3v7"/>',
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
