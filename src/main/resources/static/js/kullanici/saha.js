// İşletme detayı: bilgiler, fotoğraflar, müsaitlik tablosu (randevu alma), yorumlar, mesaj gönderme.
(async () => {
  const ben = await Ust.baslat('kesif');
  const sayfa = document.getElementById('sayfa');
  const id = Number(new URLSearchParams(location.search).get('id'));
  const kullanici = ben && ben.rol === 'KULLANICI';

  let isletme;
  try {
    if (!id) throw new Error('İşletme seçilmedi.');
    isletme = await Api.get(`/api/isletmeler/${id}`);
  } catch (hata) {
    sayfa.innerHTML = `<div class="kart bos-durum">${esc(hata.message)}<br><br><a class="buton" href="/">Sahalara dön</a></div>`;
    return;
  }
  document.title = `${isletme.ad} · Randevu al`;

  let seciliTarih = new URLSearchParams(location.search).get('tarih') || bugunIso();
  const sonTarih = gunEkle(bugunIso(), isletme.enFazlaGun);
  if (seciliTarih < bugunIso() || seciliTarih > sonTarih) seciliTarih = bugunIso();

  // ---------- İskelet ----------
  sayfa.innerHTML = `
    <div class="detay-ust">
      <div>
        <a href="javascript:history.back()" class="kucuk">← Geri</a>
        <h1>${esc(isletme.ad)}</h1>
        <div class="ikincil">${esc(konumMetni(isletme))}</div>
        <div style="margin-top:.35rem">${puanMetni(isletme.ortalamaPuan, isletme.yorumSayisi)}</div>
      </div>
      <button type="button" class="ikinci" id="mesaj-at">💬 İşletmeye mesaj yaz</button>
    </div>

    ${isletme.fotograflar.length ? `<div class="galeri">${isletme.fotograflar.map((f) =>
      `<img src="${esc(f)}" alt="${esc(isletme.ad)} fotoğrafı" loading="lazy">`).join('')}</div>` : ''}

    <div class="detay-duzen">
      <div>
        <section class="kart">
          <div class="baslik-satiri" style="margin-bottom:.5rem">
            <h2 style="margin:0">Randevu al</h2>
            <input type="date" id="tarih" min="${bugunIso()}" max="${sonTarih}" value="${seciliTarih}" aria-label="Tarih seç">
          </div>
          <div class="gun-secici" id="gunler"></div>
          ${isletme.sahalar.length ? '' : '<div class="uyari sari">Bu işletme henüz randevuya açık saha eklememiş.</div>'}
          <div class="tablo-kap" id="musaitlik"></div>
          <div class="renk-aciklama"><span class="r-bos">Boş: tıklayıp randevu al</span><span class="r-dolu">Dolu</span><span class="r-gecmis">Saati geçti</span></div>
          ${ben && !kullanici ? '<div class="uyari mavi" style="margin:.75rem 0 0">İşletme ve yönetici hesaplarıyla randevu alınamaz. Randevu için kullanıcı hesabıyla giriş yapın.</div>' : ''}
        </section>

        <section class="kart">
          <h2>Yorumlar</h2>
          <div id="yorumlar"><p class="ikincil">Yükleniyor…</p></div>
        </section>
      </div>

      <aside>
        <section class="kart">
          <h2>Bilgiler</h2>
          <dl class="bilgi-listesi">
            <dt>Adres</dt><dd>${esc([isletme.adres, konumMetni(isletme)].filter(Boolean).join(', '))}</dd>
            ${isletme.telefon ? `<dt>Telefon</dt><dd><a href="tel:${esc(isletme.telefon)}">${esc(isletme.telefon)}</a></dd>` : ''}
            <dt>Çalışma</dt><dd>${esc(isletme.acilisSaati)} – ${esc(isletme.kapanisSaati)}</dd>
            <dt>Maç süresi</dt><dd>${esc(isletme.blokDakika)} dakika</dd>
          </dl>
          ${isletme.aciklama ? `<p style="white-space:pre-wrap;margin:.9rem 0 0">${esc(isletme.aciklama)}</p>` : ''}
          ${isletme.enlem != null ? '<div class="harita kucuk-harita" id="harita"></div>' : ''}
        </section>
        <section class="kart">
          <h2>Sahalar ve fiyatlar</h2>
          ${isletme.sahalar.length ? `<table><tbody>${isletme.sahalar.map((s) =>
            `<tr><td>${esc(s.ad)}</td><td class="sag sayi">${tl(s.fiyat)}</td></tr>`).join('')}</tbody></table>`
            : '<p class="ikincil">Saha yok.</p>'}
          <p class="kucuk ikincil" style="margin:.75rem 0 0">Ödeme sahada yapılır. Randevunuzu başlangıçtan en geç 3 saat önceye kadar iptal edebilirsiniz.</p>
        </section>
      </aside>
    </div>`;

  // ---------- Harita ----------
  if (isletme.enlem != null) {
    const k = [Number(isletme.enlem), Number(isletme.boylam)];
    const h = L.map('harita', { scrollWheelZoom: false }).setView(k, 15);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19, attribution: '&copy; OpenStreetMap katkıcıları',
    }).addTo(h);
    L.marker(k).addTo(h);
  }

  // ---------- Fotoğrafı büyüt ----------
  sayfa.querySelectorAll('.galeri img').forEach((img) => img.addEventListener('click', () => {
    const p = pencereAc(`<img class="buyuk-foto" src="${esc(img.getAttribute('src'))}" alt="">`);
    p.el.classList.add('genis');
    p.el.addEventListener('click', p.kapat);
  }));

  // ---------- Mesaj ----------
  document.getElementById('mesaj-at').addEventListener('click', async () => {
    if (!ben) { location.href = Ust.girisAdresi(); return; }
    if (!kullanici) { bildir('Mesaj göndermek için kullanıcı hesabıyla giriş yapın.', 'hata'); return; }
    try {
      const { sohbetId } = await Api.post(`/api/kullanici/isletmeler/${id}/sohbet`);
      location.href = `/mesajlarim.html?sohbet=${sohbetId}`;
    } catch (hata) { hataGoster(hata); }
  });

  // ---------- Gün seçici (bugünden itibaren 7 gün) + tarih kutusu ----------
  const tarihKutusu = document.getElementById('tarih');
  function gunleriCiz() {
    const gunler = [];
    for (let i = 0; i < 7; i++) gunler.push(gunEkle(bugunIso(), i));
    document.getElementById('gunler').innerHTML = gunler.map((g, i) => {
      const [y, a, d] = g.split('-').map(Number);
      const t = new Date(y, a - 1, d);
      const ust = i === 0 ? 'Bugün' : i === 1 ? 'Yarın' : t.toLocaleDateString('tr-TR', { weekday: 'short' });
      return `<button type="button" class="${g === seciliTarih ? '' : 'ikinci'}" data-tarih="${g}">
        ${ust}<small>${t.toLocaleDateString('tr-TR', { day: 'numeric', month: 'short' })}</small></button>`;
    }).join('');
    document.querySelectorAll('#gunler [data-tarih]').forEach((b) =>
      b.addEventListener('click', () => tarihSec(b.dataset.tarih)));
  }
  function tarihSec(t) {
    if (!t || t < bugunIso() || t > sonTarih) return;
    seciliTarih = t;
    tarihKutusu.value = t;
    const u = new URLSearchParams(location.search);
    u.set('tarih', t);
    history.replaceState(null, '', '?' + u);
    gunleriCiz();
    musaitlikYukle().catch(hataGoster);
  }
  tarihKutusu.addEventListener('change', () => tarihSec(tarihKutusu.value));

  // ---------- Müsaitlik tablosu: satırlar saat blokları, sütunlar sahalar ----------
  const kap = document.getElementById('musaitlik');
  let yuklemeSira = 0;
  async function musaitlikYukle() {
    if (!isletme.sahalar.length) return;
    const sira = ++yuklemeSira;
    const m = await Api.get(`/api/isletmeler/${id}/musaitlik?tarih=${seciliTarih}`);
    if (sira !== yuklemeSira) return;
    if (!m.bloklar.length) { kap.innerHTML = '<p class="ikincil">Bu işletmenin çalışma saatleri tanımlanmamış.</p>'; return; }
    const bosVar = m.sahalar.some((s) => s.bloklar.some((b) => b.durum === 'BOS'));
    kap.innerHTML = `
      ${bosVar ? '' : `<div class="uyari sari">${esc(tarihMetni(seciliTarih, true))} için boş saat kalmadı. Başka bir gün seçin.</div>`}
      <table class="musaitlik">
        <thead><tr><th></th>${m.sahalar.map((s) => `<th>${esc(s.ad)}<small>${tl(s.fiyat)}</small></th>`).join('')}</tr></thead>
        <tbody>${m.bloklar.map((b, i) => `
          <tr>
            <td class="saat">${esc(b.baslangic)} – ${esc(b.bitis)}</td>
            ${m.sahalar.map((s) => {
              const d = s.bloklar[i].durum;
              const yazi = d === 'BOS' ? 'Boş' : d === 'DOLU' ? 'Dolu' : '—';
              return `<td><button type="button" class="blok ${d}" ${d === 'BOS' ? '' : 'disabled'}
                data-saha="${s.id}" data-bas="${esc(b.baslangic)}" data-bit="${esc(b.bitis)}"
                aria-label="${esc(s.ad)} ${esc(b.baslangic)} ${yazi}">${yazi}</button></td>`;
            }).join('')}
          </tr>`).join('')}
        </tbody>
      </table>`;
    kap.querySelectorAll('.blok.BOS').forEach((b) => b.addEventListener('click', () =>
      randevuOnayi(m.sahalar.find((s) => s.id === Number(b.dataset.saha)), b.dataset.bas, b.dataset.bit)));
  }

  function randevuOnayi(saha, bas, bit) {
    if (!ben) {
      bildir('Randevu almak için giriş yapın.');
      setTimeout(() => { location.href = Ust.girisAdresi(); }, 700);
      return;
    }
    if (!kullanici) { bildir('İşletme ve yönetici hesaplarıyla randevu alınamaz.', 'hata'); return; }
    const p = pencereAc(`
      <h2>Randevuyu onayla</h2>
      <dl>
        <dt>İşletme</dt><dd>${esc(isletme.ad)}</dd>
        <dt>Saha</dt><dd>${esc(saha.ad)}</dd>
        <dt>Tarih</dt><dd>${esc(tarihMetni(seciliTarih, true))}</dd>
        <dt>Saat</dt><dd>${esc(bas)} – ${esc(bit)}</dd>
        <dt>Ücret</dt><dd><strong>${tl(saha.fiyat)}</strong> <span class="kucuk ikincil">(sahada ödenir)</span></dd>
      </dl>
      <p class="kucuk ikincil">Başlangıca 3 saatten az kalınca iptal edilemez.</p>
      <div class="form-alt">
        <button type="button" class="ikinci" data-kapat>Vazgeç</button>
        <button type="button" id="onayla">Randevuyu al</button>
      </div>`);
    const onay = p.el.querySelector('#onayla');
    onay.focus();
    onay.addEventListener('click', async () => {
      onay.disabled = true;
      try {
        await Api.post('/api/kullanici/randevular', { sahaId: saha.id, tarih: seciliTarih, baslangic: bas });
        p.kapat();
        pencereAc(`
          <h2>✅ Randevunuz alındı</h2>
          <p>${esc(isletme.ad)} · ${esc(saha.ad)}<br>${esc(tarihMetni(seciliTarih, true))}, ${esc(bas)} – ${esc(bit)}</p>
          <div class="form-alt">
            <button type="button" class="ikinci" data-kapat>Kapat</button>
            <a class="buton" href="/randevularim.html">Randevularım</a>
          </div>`);
      } catch (hata) {
        hataGoster(hata);
        p.kapat();
      }
      musaitlikYukle().catch(hataGoster);
    });
  }

  // ---------- Yorumlar ----------
  async function yorumlariYukle() {
    const yorumlar = await Api.get(`/api/isletmeler/${id}/yorumlar`);
    document.getElementById('yorumlar').innerHTML = yorumlar.length
      ? yorumlar.map((y) => `
        <div class="yorum">
          <div class="ust"><span>${yildizlar(y.puan)} <strong>${esc(y.kullanici)}</strong></span>
            <span class="kucuk ikincil">${esc(y.saha)} · ${esc(tarihMetni(y.olusturma))}</span></div>
          ${y.yorum ? `<p style="margin:.4rem 0 0;white-space:pre-wrap">${esc(y.yorum)}</p>` : ''}
        </div>`).join('')
      : '<p class="ikincil">Henüz yorum yok. Maçınızı oynadıktan sonra Randevularım sayfasından yorum yapabilirsiniz.</p>';
  }

  gunleriCiz();
  await Promise.all([musaitlikYukle(), yorumlariYukle()]).catch(hataGoster);
  // Başkası aynı saati alırsa tablo kendiliğinden güncellensin
  setInterval(() => { if (!document.querySelector('.pencere-arka')) musaitlikYukle().catch(() => {}); }, 30000);
})();
