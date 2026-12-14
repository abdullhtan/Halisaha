// Kullanıcının işletmelerle sohbetleri. İşletme panelindeki mesajlar.js ile aynı mantık:
// açık sohbet 4 saniyede, liste 10 saniyede bir yenilenir; sadece yeni mesajlar (sonId'den sonrası) alınır.
(async () => {
  await Ust.baslat('mesajlar', { girisGerekli: true });

  const listeKap = document.getElementById('sohbetler');
  const akis = document.getElementById('akis');
  const form = document.getElementById('yaz');
  let sohbetler = [];
  let seciliId = Number(new URLSearchParams(location.search).get('sohbet')) || null;
  let sonId = 0;
  let mesajYukleniyor = false;

  function listeCiz() {
    listeKap.innerHTML = sohbetler.length
      ? sohbetler.map((s) => `
        <button type="button" class="sohbet-oge ${s.id === seciliId ? 'secili' : ''}" data-id="${s.id}">
          <div class="ust"><span>${esc(s.isletmeAd)}</span>
            ${Number(s.okunmamis) > 0 ? `<span class="rozet BEKLEMEDE">${esc(s.okunmamis)} yeni</span>` : ''}</div>
          <div class="onizleme">${s.sonMesaj ? (s.sonMesajBenden ? 'Siz: ' : '') + esc(s.sonMesaj) : 'Henüz mesaj yok'}</div>
          <div class="kucuk ikincil">${esc(zamanMetni(s.sonMesajZamani))}</div>
        </button>`).join('')
      : '<p class="bos-durum">Henüz mesajınız yok. Bir sahanın sayfasındaki <strong>İşletmeye mesaj yaz</strong> düğmesiyle sohbet başlatabilirsiniz.</p>';
    listeKap.querySelectorAll('[data-id]').forEach((b) =>
      b.addEventListener('click', () => sohbetAc(Number(b.dataset.id)).catch(hataGoster)));
  }

  async function listeYukle() {
    sohbetler = await Api.get('/api/kullanici/sohbetler');
    listeCiz();
  }

  function mesajEkle(m) {
    const balon = document.createElement('div');
    balon.className = 'balon' + (m.benim ? ' benim' : '');
    balon.textContent = m.icerik; // textContent: HTML olarak yorumlanmaz
    const zaman = document.createElement('span');
    zaman.className = 'zaman';
    zaman.textContent = zamanMetni(m.gonderim);
    balon.appendChild(zaman);
    akis.appendChild(balon);
  }

  async function yeniMesajlariAl(zorla = false) {
    if (!seciliId || (mesajYukleniyor && !zorla)) return;
    mesajYukleniyor = true;
    const istenenSohbet = seciliId;
    try {
      const yeni = await Api.get(`/api/kullanici/sohbetler/${istenenSohbet}/mesajlar?sonId=${sonId}`);
      if (istenenSohbet !== seciliId) return;
      const gelenler = yeni.filter((m) => m.id > sonId);
      if (gelenler.length) {
        document.getElementById('ilk-ipucu')?.remove();
        const enAltta = akis.scrollHeight - akis.scrollTop - akis.clientHeight < 60;
        gelenler.forEach(mesajEkle);
        sonId = gelenler[gelenler.length - 1].id;
        if (enAltta || gelenler.some((m) => m.benim)) akis.scrollTop = akis.scrollHeight;
      }
    } finally {
      mesajYukleniyor = false;
    }
  }

  async function sohbetAc(id) {
    seciliId = id;
    sonId = 0;
    akis.innerHTML = '';
    history.replaceState(null, '', `?sohbet=${id}`);
    const s = sohbetler.find((x) => x.id === id);
    const baslik = document.getElementById('konusma-baslik');
    baslik.innerHTML = s
      ? `<a href="/saha.html?id=${s.isletmeId}">${esc(s.isletmeAd)}</a>${s.isletmeTelefon ? ` <span class="kucuk ikincil">· ${esc(s.isletmeTelefon)}</span>` : ''}`
      : 'Sohbet';
    form.classList.remove('gizli');
    await yeniMesajlariAl(true);
    if (!akis.children.length) {
      akis.innerHTML = '<p class="bos-durum" id="ilk-ipucu">İşletmeye ilk mesajınızı yazın. Örn. "Krampon zorunlu mu?", "Top ve yelek veriliyor mu?"</p>';
    }
    akis.scrollTop = akis.scrollHeight;
    await listeYukle();
    Ust.okunmamisGuncelle();
    form.icerik.focus();
  }

  async function gonder() {
    const icerik = form.icerik.value.trim();
    if (!icerik || !seciliId) return;
    const buton = form.querySelector('button');
    buton.disabled = true;
    try {
      await Api.post(`/api/kullanici/sohbetler/${seciliId}/mesajlar`, { icerik });
      form.icerik.value = '';
      document.getElementById('ilk-ipucu')?.remove();
      await yeniMesajlariAl(true);
      listeYukle().catch(() => {});
    } catch (hata) {
      hataGoster(hata);
    } finally {
      buton.disabled = false;
      form.icerik.focus();
    }
  }
  form.addEventListener('submit', (e) => { e.preventDefault(); gonder(); });
  form.icerik.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); gonder(); }
  });

  try {
    await listeYukle();
    if (seciliId && sohbetler.some((s) => s.id === seciliId)) await sohbetAc(seciliId);
    else seciliId = null;
  } catch (hata) {
    hataGoster(hata);
  }

  setInterval(() => yeniMesajlariAl().catch(() => {}), 4000);
  setInterval(() => listeYukle().catch(() => {}), 10000);
})();
