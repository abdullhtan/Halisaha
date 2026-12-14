// Aydınlık / karanlık tema. Her sayfada <head> içinde, stil.css'ten hemen sonra yüklenir:
//   <script src="/js/tema.js"></script>
// Seçim tarayıcıda saklanır; hiç seçilmemişse işletim sisteminin ayarı kullanılır.
// Sağ üste tema düğmesini kendisi ekler.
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

  uygula(); // sayfa çizilmeden önce: beyaz parlama olmasın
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
