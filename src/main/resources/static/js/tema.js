(() => {
  const ANAHTAR = 'tema';
  const kok = document.documentElement;
  const sistemKoyu = window.matchMedia('(prefers-color-scheme: dark)');

  const secilen = () => localStorage.getItem(ANAHTAR);
  const gecerli = () => secilen() || (sistemKoyu.matches ? 'koyu' : 'acik');

  function uygula() {
    const tema = gecerli();
    kok.dataset.tema = tema;
    const dugme = document.getElementById('tema-dugmesi');
    if (dugme) {
      const koyu = tema === 'koyu';
      dugme.innerHTML = ikon(koyu ? 'gunes' : 'ay');
      dugme.title = koyu ? 'Aydınlık temaya geç' : 'Karanlık temaya geç';
      dugme.setAttribute('aria-label', dugme.title);
    }
  }

  uygula();
  sistemKoyu.addEventListener('change', () => { if (!secilen()) uygula(); });

  document.addEventListener('DOMContentLoaded', () => {
    const dugme = document.createElement('button');
    dugme.id = 'tema-dugmesi';
    dugme.type = 'button';
    dugme.className = 'tema-dugmesi';
    dugme.addEventListener('click', () => {
      localStorage.setItem(ANAHTAR, gecerli() === 'koyu' ? 'acik' : 'koyu');
      uygula();
    });
    document.body.appendChild(dugme);
    uygula();

    const hizala = () => {
      const darPanel = window.matchMedia('(max-width: 860px)').matches;
      const ref = document.querySelector('.ust-menu .logo')
        || document.querySelector(darPanel ? '.yan-menu .logo' : '.icerik h1');
      if (!ref) { dugme.style.top = ''; return; }
      const r = ref.getBoundingClientRect();
      const orta = r.top + (ref.closest('.ust-menu') ? 0 : window.scrollY) + r.height / 2;
      dugme.style.top = Math.max(4, Math.round(orta - dugme.offsetHeight / 2)) + 'px';
    };
    new ResizeObserver(hizala).observe(document.body);
    new MutationObserver(hizala).observe(document.body, { childList: true });
    window.addEventListener('resize', hizala);
    hizala();
  });
})();
