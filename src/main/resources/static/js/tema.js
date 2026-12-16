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
      dugme.textContent = koyu ? '☀️' : '🌙';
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
  });
})();
