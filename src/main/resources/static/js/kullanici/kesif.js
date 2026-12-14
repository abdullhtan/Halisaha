// Ana sayfa: il / ilçe / mahalle ve metinle arama, sonuç listesi ve harita.
(async () => {
  await Ust.baslat('kesif');

  const form = document.getElementById('arama');
  const liste = document.getElementById('liste');
  const baslik = document.getElementById('sonuc-baslik');
  const { il, ilce, mahalle, q } = form;

  let sonuclar = [];
  let benimKonum = null; // [enlem, boylam] "Yakınımda" düğmesine basılınca

  // ---------- Harita ----------
  const harita = L.map('harita').setView([39.0, 35.2], 6);
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; OpenStreetMap katkıcıları',
  }).addTo(harita);
  const isaretKatmani = L.layerGroup().addTo(harita);
  const isaretler = new Map(); // işletme id -> marker
  let benimIsaret = null;

  // ---------- Açılır listeler ----------
  const secenekler = (dizi, ilk) =>
    `<option value="">${ilk}</option>` + dizi.map((x) => `<option value="${x.id}">${esc(x.ad)}</option>`).join('');

  async function illeriYukle() {
    il.innerHTML = secenekler(await Api.get('/api/konum/iller'), 'Tüm iller');
  }
  async function ilceleriYukle() {
    mahalle.innerHTML = secenekler([], 'Tüm mahalleler');
    mahalle.disabled = true;
    if (!il.value) { ilce.innerHTML = secenekler([], 'Tüm ilçeler'); ilce.disabled = true; return; }
    ilce.innerHTML = secenekler(await Api.get(`/api/konum/iller/${il.value}/ilceler`), 'Tüm ilçeler');
    ilce.disabled = false;
  }
  async function mahalleleriYukle() {
    if (!ilce.value) { mahalle.innerHTML = secenekler([], 'Tüm mahalleler'); mahalle.disabled = true; return; }
    mahalle.innerHTML = secenekler(await Api.get(`/api/konum/ilceler/${ilce.value}/mahalleler`), 'Tüm mahalleler');
    mahalle.disabled = false;
  }

  // ---------- Mesafe (kuş uçuşu, km) ----------
  function mesafeKm([e1, b1], [e2, b2]) {
    const r = (d) => (d * Math.PI) / 180;
    const a = Math.sin(r(e2 - e1) / 2) ** 2 + Math.cos(r(e1)) * Math.cos(r(e2)) * Math.sin(r(b2 - b1) / 2) ** 2;
    return 6371 * 2 * Math.asin(Math.sqrt(a));
  }
  const konumu = (i) => (i.enlem != null && i.boylam != null ? [Number(i.enlem), Number(i.boylam)] : null);

  // ---------- Çizim ----------
  function kartHtml(i) {
    const kapak = i.kapak
      ? `<img class="kapak" src="/${esc(i.kapak)}" alt="" loading="lazy">`
      : '<div class="kapak" aria-hidden="true">⚽</div>';
    const fiyat = i.enDusukFiyat != null
      ? `<span class="fiyat">${tl(i.enDusukFiyat)}'den başlayan</span>` : '<span>Saha eklenmemiş</span>';
    const mesafe = benimKonum && konumu(i)
      ? `<span>📍 ${mesafeKm(benimKonum, konumu(i)).toLocaleString('tr-TR', { maximumFractionDigits: 1 })} km</span>` : '';
    return `
      <a class="isletme-kart" href="/saha.html?id=${i.id}" data-id="${i.id}">
        ${kapak}
        <div>
          <h3>${esc(i.ad)}</h3>
          <div class="kucuk ikincil">${esc(konumMetni(i))}</div>
          <div class="satir">${puanMetni(i.ortalamaPuan, i.yorumSayisi)}</div>
          <div class="satir">${fiyat}<span>${esc(i.sahaSayisi)} saha</span>${mesafe}</div>
        </div>
      </a>`;
  }

  function ciz() {
    let gosterilen = sonuclar;
    if (benimKonum) {
      gosterilen = [...sonuclar].sort((a, b) => {
        const ka = konumu(a); const kb = konumu(b);
        if (!ka) return 1;
        if (!kb) return -1;
        return mesafeKm(benimKonum, ka) - mesafeKm(benimKonum, kb);
      });
    }
    baslik.textContent = `${sonuclar.length} halı saha bulundu${benimKonum ? ' · yakından uzağa' : ''}`;
    liste.innerHTML = gosterilen.length
      ? gosterilen.map(kartHtml).join('')
      : '<div class="kart bos-durum">Bu aramaya uygun halı saha bulunamadı. Filtreleri değiştirmeyi deneyin.</div>';

    // Harita işaretleri
    isaretKatmani.clearLayers();
    isaretler.clear();
    const sinirlar = [];
    for (const i of sonuclar) {
      const k = konumu(i);
      if (!k) continue;
      const m = L.marker(k).addTo(isaretKatmani);
      m.bindPopup(`<strong>${esc(i.ad)}</strong><br>${esc(konumMetni(i))}<br>
        ${i.enDusukFiyat != null ? esc(tl(i.enDusukFiyat)) + "'den başlayan<br>" : ''}
        <a href="/saha.html?id=${i.id}">İncele ve randevu al →</a>`);
      isaretler.set(i.id, m);
      sinirlar.push(k);
    }
    if (benimKonum) sinirlar.push(benimKonum);
    if (sinirlar.length === 1) harita.setView(sinirlar[0], 14);
    else if (sinirlar.length > 1) harita.fitBounds(sinirlar, { padding: [30, 30], maxZoom: 15 });

    // Listede üstüne gelince haritadaki işareti göster
    liste.querySelectorAll('.isletme-kart').forEach((kart) => {
      const m = isaretler.get(Number(kart.dataset.id));
      if (!m) return;
      kart.addEventListener('mouseenter', () => m.openPopup());
    });
  }

  let aramaSira = 0;
  async function ara() {
    const sira = ++aramaSira;
    const p = new URLSearchParams();
    if (q.value.trim()) p.set('q', q.value.trim());
    if (mahalle.value) p.set('mahalleId', mahalle.value);
    else if (ilce.value) p.set('ilceId', ilce.value);
    else if (il.value) p.set('ilId', il.value);
    // Seçimleri adres çubuğunda tut: sayfa yenilenince / geri gelince kaybolmasın
    const durum = new URLSearchParams();
    if (q.value.trim()) durum.set('q', q.value.trim());
    if (il.value) durum.set('il', il.value);
    if (ilce.value) durum.set('ilce', ilce.value);
    if (mahalle.value) durum.set('mahalle', mahalle.value);
    history.replaceState(null, '', durum.toString() ? '?' + durum : location.pathname);

    const veri = await Api.get('/api/isletmeler' + (p.toString() ? '?' + p : ''));
    if (sira !== aramaSira) return; // bu arada yeni arama başladı
    sonuclar = veri;
    ciz();
  }

  // ---------- Olaylar ----------
  il.addEventListener('change', () => ilceleriYukle().then(ara).catch(hataGoster));
  ilce.addEventListener('change', () => mahalleleriYukle().then(ara).catch(hataGoster));
  mahalle.addEventListener('change', () => ara().catch(hataGoster));
  let gecikme;
  q.addEventListener('input', () => { clearTimeout(gecikme); gecikme = setTimeout(() => ara().catch(hataGoster), 300); });
  form.addEventListener('submit', (e) => { e.preventDefault(); ara().catch(hataGoster); });

  document.getElementById('yakinimda').addEventListener('click', (e) => {
    const dugme = e.currentTarget;
    if (!navigator.geolocation) { bildir('Tarayıcınız konum desteklemiyor.', 'hata'); return; }
    dugme.disabled = true;
    navigator.geolocation.getCurrentPosition((p) => {
      dugme.disabled = false;
      benimKonum = [p.coords.latitude, p.coords.longitude];
      if (benimIsaret) benimIsaret.remove();
      benimIsaret = L.circleMarker(benimKonum, { radius: 8, color: '#2563eb', fillOpacity: .8 })
        .addTo(harita).bindPopup('Buradasınız');
      ciz();
    }, () => {
      dugme.disabled = false;
      bildir('Konum alınamadı. Tarayıcıdan konum iznini verin.', 'hata');
    }, { timeout: 10000 });
  });

  // ---------- Başlangıç: adres çubuğundaki seçimleri geri yükle ----------
  try {
    const u = new URLSearchParams(location.search);
    await illeriYukle();
    q.value = u.get('q') || '';
    if (u.get('il')) {
      il.value = u.get('il');
      await ilceleriYukle();
      if (u.get('ilce')) {
        ilce.value = u.get('ilce');
        await mahalleleriYukle();
        if (u.get('mahalle')) mahalle.value = u.get('mahalle');
      }
    }
    await ara();
  } catch (hata) {
    liste.innerHTML = '';
    hataGoster(hata);
  }
})();
