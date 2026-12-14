// Kullanıcı tarafı sayfalarının ortak üst menüsü. Her sayfa şunu çağırır:
//   const ben = await Ust.baslat('kesif');                       // giriş isteğe bağlı, ben = null olabilir
//   const ben = await Ust.baslat('randevular', { girisGerekli: true });
// ben: GET /api/auth/ben cevabı ({id, adSoyad, eposta, rol}) ya da null.

const Ust = (() => {
  const MENU = [
    ['kesif', '/', 'Sahalar'],
    ['randevular', '/randevularim.html', 'Randevularım'],
    ['mesajlar', '/mesajlarim.html', 'Mesajlar'],
  ];
  const PANEL = { ISLETME: '/isletme/index.html', ADMIN: '/admin/index.html' };

  let ben = null;

  function girisAdresi() {
    return '/giris.html?geri=' + encodeURIComponent(location.pathname + location.search);
  }

  function ciz(sayfa) {
    const ust = document.createElement('header');
    ust.className = 'ust-menu';
    const kullanici = ben && ben.rol === 'KULLANICI';
    ust.innerHTML = `
      <div class="ic">
        <a class="logo" href="/"><span>⚽</span> Halı Saha</a>
        <nav>
          ${MENU.filter(([ad]) => ad === 'kesif' || kullanici).map(([ad, href, baslik]) => `
            <a href="${href}" class="${ad === sayfa ? 'secili' : ''}" ${ad === sayfa ? 'aria-current="page"' : ''}>
              ${baslik}${ad === 'mesajlar' ? '<span class="rozet-sayi gizli" id="okunmamis-rozet"></span>' : ''}
            </a>`).join('')}
        </nav>
        <div class="hesap">
          ${ben
            ? `<span class="ad">${esc(ben.adSoyad)}</span>
               ${PANEL[ben.rol] ? `<a class="buton ikinci kucuk-buton" href="${PANEL[ben.rol]}">Panelim</a>` : ''}
               <button type="button" class="ikinci kucuk-buton" id="cikis">Çıkış</button>`
            : `<a class="buton ikinci kucuk-buton" href="${girisAdresi()}">Giriş yap</a>
               <a class="buton kucuk-buton" href="/kayit.html">Kayıt ol</a>`}
        </div>
      </div>`;
    document.body.prepend(ust);

    const cikis = document.getElementById('cikis');
    if (cikis) {
      cikis.addEventListener('click', async () => {
        try { await Api.post('/api/auth/cikis'); } catch { /* yoksay */ }
        location.href = '/';
      });
    }
  }

  async function okunmamisGuncelle() {
    if (!ben || ben.rol !== 'KULLANICI') return;
    try {
      const { adet } = await Api.get('/api/kullanici/okunmamis');
      const rozet = document.getElementById('okunmamis-rozet');
      if (rozet) {
        rozet.textContent = adet;
        rozet.classList.toggle('gizli', !adet);
      }
    } catch { /* rozet önemli değil */ }
  }

  async function baslat(sayfa, { girisGerekli = false } = {}) {
    try {
      ben = await Api.get('/api/auth/ben');
    } catch {
      ben = null;
    }
    if (girisGerekli && !ben) {
      location.href = girisAdresi();
      return new Promise(() => {}); // yönlendirme bitene kadar sayfa devam etmesin
    }
    if (girisGerekli && ben.rol !== 'KULLANICI') {
      // İşletme / admin hesabı kullanıcı sayfasına girdiyse kendi paneline gitsin
      location.href = PANEL[ben.rol] || '/';
      return new Promise(() => {});
    }
    ciz(sayfa);
    okunmamisGuncelle();
    if (ben && ben.rol === 'KULLANICI') setInterval(okunmamisGuncelle, 15000);
    return ben;
  }

  return { baslat, okunmamisGuncelle, girisAdresi, ben: () => ben };
})();

// Yıldız + sayı: 4.3 -> ★★★★☆ 4,3 (12)
function puanMetni(ortalama, sayi) {
  if (ortalama === null || ortalama === undefined || !Number(sayi)) return '<span class="ikincil">Henüz yorum yok</span>';
  return `${yildizlar(ortalama)} <strong>${Number(ortalama).toLocaleString('tr-TR', { maximumFractionDigits: 1 })}</strong>
    <span class="ikincil">(${esc(sayi)})</span>`;
}

function konumMetni(i) {
  return [i.mahalle, i.ilce, i.il].filter(Boolean).join(', ');
}
