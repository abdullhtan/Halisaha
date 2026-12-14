// İşletme panelinin ortak iskeleti: giriş kontrolü, yan menü, işletme seçici.
// Her panel sayfası şunu çağırır:
//   Panel.baslat('randevular', async (isletme) => { ... });
// isletme: seçili işletmenin bilgileri (GET /api/panel/isletmeler/{id} cevabı).

const Panel = (() => {
  const MENU = [
    ['ozet', '/isletme/index.html', 'Özet'],
    ['randevular', '/isletme/randevular.html', 'Randevular'],
    ['sahalar', '/isletme/sahalar.html', 'Sahalar ve fiyatlar'],
    ['mesajlar', '/isletme/mesajlar.html', 'Mesajlar'],
    ['yorumlar', '/isletme/yorumlar.html', 'Yorumlar'],
    ['fotograflar', '/isletme/fotograflar.html', 'Fotoğraflar'],
    ['bilgiler', '/isletme/bilgiler.html', 'İşletme bilgileri'],
  ];
  const ANAHTAR = 'secili-isletme';

  let ben = null;
  let isletmeler = [];
  let secili = null;

  function menuCiz(sayfa) {
    const yan = document.getElementById('yan-menu');
    // Yeni işletme ekleme sayfasında listede "+ Yeni işletme ekle" seçili görünür; böylece
    // mevcut işletmelerden biri seçilince değer değişir ve panele dönülür.
    const yeniModu = sayfa === 'bilgiler' && new URLSearchParams(location.search).has('yeni');
    const secenekler = isletmeler.map((i) =>
      `<option value="${i.id}" ${!yeniModu && secili && i.id === secili.id ? 'selected' : ''}>${esc(i.ad)}</option>`).join('');
    yan.innerHTML = `
      <a class="logo" href="/isletme/index.html"><span>⚽</span> Halı Saha</a>
      ${isletmeler.length ? `
        <label>İşletme
          <select id="isletme-secici">${secenekler}<option value="yeni" ${yeniModu ? 'selected' : ''}>+ Yeni işletme ekle</option></select>
        </label>` : ''}
      <nav>
        ${MENU.map(([ad, href, baslik]) => `
          <a href="${href}" class="${ad === sayfa ? 'secili' : ''}" ${ad === sayfa ? 'aria-current="page"' : ''}>
            <span>${baslik}</span>${ad === 'mesajlar' ? '<span class="rozet-sayi gizli" id="okunmamis-rozet"></span>' : ''}
          </a>`).join('')}
      </nav>
      <div class="alt">
        <div>${esc(ben.adSoyad)}</div>
        <div class="kucuk">${esc(ben.eposta)}</div>
        <button class="ikinci kucuk-buton" id="cikis">Çıkış yap</button>
      </div>`;

    const secici = document.getElementById('isletme-secici');
    if (secici) {
      secici.addEventListener('change', () => {
        if (secici.value === 'yeni') {
          location.href = '/isletme/bilgiler.html?yeni=1';
          return;
        }
        localStorage.setItem(ANAHTAR, secici.value);
        if (yeniModu) location.href = '/isletme/index.html';
        else location.reload();
      });
    }
    document.getElementById('cikis').addEventListener('click', async () => {
      try { await Api.post('/api/auth/cikis'); } catch { /* yoksay */ }
      localStorage.removeItem(ANAHTAR);
      location.href = '/giris.html';
    });
  }

  function durumUyarisi(isletme) {
    if (isletme.durum === 'BEKLEMEDE') {
      return `<div class="uyari sari"><strong>${esc(isletme.ad)} yönetici onayı bekliyor.</strong>
        Onaylanana kadar kullanıcılar işletmenizi göremez ve randevu alamaz. Bu sürede sahalarınızı, fiyatlarınızı ve fotoğraflarınızı hazırlayabilirsiniz.</div>`;
    }
    if (isletme.durum === 'REDDEDILDI') {
      return `<div class="uyari kirmizi"><strong>${esc(isletme.ad)} başvurusu reddedildi.</strong>
        <a href="/isletme/bilgiler.html">İşletme bilgilerini</a> düzeltip kaydederseniz başvurunuz tekrar onaya gönderilir.</div>`;
    }
    return '';
  }

  async function okunmamisGuncelle() {
    if (!secili) return;
    try {
      const sohbetler = await Api.get(`/api/panel/isletmeler/${secili.id}/sohbetler`);
      const toplam = sohbetler.reduce((t, s) => t + Number(s.okunmamis || 0), 0);
      const rozet = document.getElementById('okunmamis-rozet');
      if (rozet) {
        rozet.textContent = toplam;
        rozet.classList.toggle('gizli', toplam === 0);
      }
    } catch { /* menü rozeti için hata gösterme */ }
  }

  /**
   * @param sayfa  menüde seçili görünecek sayfa adı
   * @param baslatici  async (isletme) => {}  sayfaya özel kod
   * @param secenek  { isletmesiz: true } işletmesi olmayan sahip de sayfayı görebilsin (bilgiler sayfası)
   */
  async function baslat(sayfa, baslatici, secenek = {}) {
    const icerik = document.getElementById('icerik');
    try {
      ben = await Api.get('/api/auth/ben');
    } catch {
      location.href = '/giris.html?geri=' + encodeURIComponent(location.pathname + location.search);
      return;
    }
    if (ben.rol !== 'ISLETME') {
      document.body.innerHTML = `<div class="ortala"><div class="kart giris-kart">
        <h2>Bu sayfa işletme hesapları içindir</h2>
        <p class="ikincil">${esc(ben.eposta)} hesabı ile giriş yaptınız.</p>
        <a class="buton" href="/giris.html">Başka hesapla giriş yap</a></div></div>`;
      return;
    }

    try {
      isletmeler = await Api.get('/api/panel/isletmeler');
      const kayitli = Number(localStorage.getItem(ANAHTAR));
      secili = isletmeler.find((i) => i.id === kayitli) || isletmeler[0] || null;
      if (secili) localStorage.setItem(ANAHTAR, secili.id);
      menuCiz(sayfa);

      if (!secili && !secenek.isletmesiz) {
        icerik.innerHTML = `<div class="kart bos-durum">
          <h2>Henüz bir işletmeniz yok</h2>
          <p>Başlamak için işletmenizin bilgilerini girin.</p>
          <a class="buton" href="/isletme/bilgiler.html?yeni=1">İşletme ekle</a></div>`;
        return;
      }
      const yeniModu = sayfa === 'bilgiler' && new URLSearchParams(location.search).has('yeni');
      if (secili && !yeniModu) {
        icerik.insertAdjacentHTML('afterbegin', durumUyarisi(secili));
      }
      await baslatici(secili);
      okunmamisGuncelle();
      setInterval(okunmamisGuncelle, 30000);
    } catch (e) {
      hataGoster(e);
    }
  }

  return {
    baslat,
    okunmamisGuncelle,
    get ben() { return ben; },
    get isletmeler() { return isletmeler; },
    get secili() { return secili; },
    seciliYap(id) { localStorage.setItem(ANAHTAR, id); },
  };
})();
