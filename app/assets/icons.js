// Shared light, beveled edges and a tiny night sky tie the four marks together.
function artwork(id) {
  const [light, middle, dark, shape] = {
    player: ['#8effe5','#16ceb6','#034858', `
      <path d="M32 26Q32 19 39 22L81 46Q87 50 81 55L39 79Q32 83 32 75Z"/>
      <path d="M34 26Q34 22 39 24L78 46L44 47Q38 47 34 52Z" fill="#fff" opacity=".45"/>
      <path d="M32 75L46 51L81 49L39 78Q32 82 32 75" fill="url(#player-edge)"/>`],
    bills: ['#d9beff','#9a72fc','#37207f', `
      <g transform="rotate(-12 48 46)"><rect x="20" y="23" width="54" height="43" rx="9"/>
      <path d="M20 34H74V42H20Z" fill="#6550c9"/></g>
      <g transform="rotate(8 56 58)"><rect x="24" y="35" width="60" height="43" rx="9" fill="url(#bills-edge)"/>
      <rect x="24" y="34" width="60" height="41" rx="9"/>
      <path d="M44 55L51 62L65 47" fill="none" stroke="#533196" stroke-width="5.6" stroke-linecap="round" stroke-linejoin="round"/></g>`],
    vault: ['#ffe3a4','#ffa545','#8c3116', `
      <path d="M50 16L78 27V49Q78 70 50 85Q22 70 22 49V27Z"/>
      <path d="M50 17L77 28V48Q77 68 50 83Z" fill="url(#vault-edge)"/>
      <path d="M50 23L72 32V49Q72 65 50 78Q28 65 28 49V32Z" fill="none" stroke="#fffbdf" opacity=".62" stroke-width="2"/>
      <path d="M46 52A9 9 0 1 1 54 52L57 64H43Z" fill="#813817"/>`],
    hunters: ['#adfff5','#2ce5be','#075462', '<path d="M27 22H44L39 43H59L64 22H81L67 79H50L55 58H35L30 79H13Z"/>']
  }[id];
  return `<svg class="art" viewBox="0 0 100 100" aria-hidden="true">
    <defs>
      <linearGradient id="${id}-sky" x2=".8" y2="1"><stop stop-color="${middle}"/><stop offset=".54" stop-color="${dark}"/><stop offset="1" stop-color="#101128"/></linearGradient>
      <linearGradient id="${id}-face" x1=".3" y1="0" x2=".75" y2="1"><stop stop-color="white"/><stop offset=".5" stop-color="${light}"/><stop offset="1" stop-color="${middle}"/></linearGradient>
      <linearGradient id="${id}-edge" x1="0" y1="1" x2="1" y2=".3"><stop stop-color="${light}"/><stop offset=".54" stop-color="${middle}"/><stop offset="1" stop-color="${dark}"/></linearGradient>
      <clipPath id="${id}-cut"><rect x="1" y="1" width="98" height="98" rx="25"/></clipPath>
    </defs>
    <g clip-path="url(#${id}-cut)"><rect width="100" height="100" fill="url(#${id}-sky)"/>
      <path d="M0 55L20 72L50 85L85 69L100 46V100H0Z" fill="${middle}" opacity=".43"/>
      <path d="M0 66L30 82L49 91L70 84L100 64V100H0Z" fill="${dark}"/>
      <path fill="${light}" d="M17 38l1.2 4L22 43L18 44L17 48L16 44L12 43L16 42ZM79 10l1 5L85 16L80 17L79 22L78 17L73 16L78 15Z"/>
      <circle cx="22" cy="19" r="1.6" fill="white"/><circle cx="89" cy="58" r="1.4" fill="${light}"/>
      <g fill="url(#${id}-face)" style="filter:drop-shadow(0 3px 2px #0004)">${shape}</g>
    </g><rect x="1" y="1" width="98" height="98" rx="25" fill="none" stroke="${light}" stroke-opacity=".48" stroke-width="2"/>
  </svg>`;
}

function icon(name) {
  const paths = {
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
    github:'<path fill="currentColor" stroke="none" d="M12 .8a11.5 11.5 0 0 0-3.64 22.4c.57.1.78-.25.78-.56V20.5c-3.2.7-3.87-1.36-3.87-1.36-.52-1.33-1.28-1.68-1.28-1.68-1.04-.71.08-.7.08-.7 1.16.08 1.77 1.19 1.77 1.19 1.02 1.76 2.69 1.25 3.35.96.1-.75.4-1.25.73-1.54-2.55-.29-5.23-1.28-5.23-5.69 0-1.26.44-2.29 1.18-3.09-.12-.3-.51-1.47.11-3.05 0 0 .97-.31 3.17 1.18a11 11 0 0 1 5.76 0c2.2-1.49 3.17-1.18 3.17-1.18.62 1.58.23 2.75.11 3.05.74.8 1.18 1.83 1.18 3.09 0 4.42-2.69 5.39-5.25 5.68.41.36.78 1.06.78 2.14v3.14c0 .31.2.67.79.56A11.5 11.5 0 0 0 12 .8Z"/>',
    open:'<path d="M6 18 18 6M7 6h11v11"/>'
  };
  return `<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${paths[name]}</svg>`;
}
