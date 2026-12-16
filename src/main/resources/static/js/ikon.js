const IKONLAR = {
  saha: '<rect x="2.5" y="5" width="19" height="14" rx="1.5"/><path d="M12 5v14"/><circle cx="12" cy="12" r="2.6"/><path d="M2.5 9.5h2.5v5H2.5M21.5 9.5H19v5h2.5"/>',
  konum: '<path d="M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21Z"/><circle cx="12" cy="9.5" r="2.5"/>',
  'ok-sag': '<path d="M5 12h14M13 6l6 6-6 6"/>',
  'ok-sol': '<path d="M19 12H5M11 6l-6 6 6 6"/>',
  'ileri': '<path d="M9 6l6 6-6 6"/>',
  'geri': '<path d="M15 6l-6 6 6 6"/>',
  mesaj: '<path d="M20 15a2 2 0 0 1-2 2H8l-4 4V5a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2Z"/>',
  onay: '<circle cx="12" cy="12" r="9"/><path d="M8 12.5l2.7 2.7L16 9.8"/>',
  gunes: '<circle cx="12" cy="12" r="4"/><path d="M12 2.5v2M12 19.5v2M4.6 4.6 6 6M18 18l1.4 1.4M2.5 12h2M19.5 12h2M4.6 19.4 6 18M18 6l1.4-1.4"/>',
  ay: '<path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5Z"/>',
  yildiz: '<path d="M12 3.5l2.6 5.3 5.9.9-4.25 4.1 1 5.8L12 16.9l-5.25 2.7 1-5.8L3.5 9.7l5.9-.9Z"/>',
};

function ikon(ad, sinif = '') {
  return `<svg class="ikon ${sinif}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"
    stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">${IKONLAR[ad]}</svg>`;
}

document.addEventListener('DOMContentLoaded', () => {
  document.querySelectorAll('[data-ikon]').forEach((el) => { el.outerHTML = ikon(el.dataset.ikon, el.className); });
});
