// İşletme bilgileri formu. Hem başvuru sayfası hem "İşletme bilgileri" sayfası kullanır.
//   const form = await IsletmeFormu.olustur(kapsayiciElement, mevcutIsletmeVeyaNull);
//   const govde = form.deger();   // hata varsa Error fırlatır
// Sayfada Leaflet (harita) yüklü olmalı.

const IsletmeFormu = (() => {
  function saatSecenekleri(secili, gunSonuDahil) {
    const dakikalar = [];
    for (let d = 0; d <= 1440; d += 30) {
      if (d === 1440 && !gunSonuDahil) break;
      dakikalar.push(d);
    }
    const seciliDk = saatDakika(secili);
    if (seciliDk !== null && !dakikalar.includes(seciliDk)) {
      dakikalar.push(seciliDk);
      dakikalar.sort((a, b) => a - b);
    }
    return dakikalar.map((d) => {
      const m = dakikaSaat(d);
      return `<option value="${m}" ${m === secili ? 'selected' : ''}>${m}</option>`;
    }).join('');
  }

  function saatDakika(s) {
    if (!s) return null;
    const [h, m] = s.split(':').map(Number);
    return h * 60 + m;
  }

  function dakikaSaat(d) {
    return `${String(Math.floor(d / 60)).padStart(2, '0')}:${String(d % 60).padStart(2, '0')}`;
  }

  function secenekler(liste, secili, bosYazi) {
    return `<option value="">${bosYazi}</option>` + liste.map((o) =>
      `<option value="${o.id}" ${o.id === secili ? 'selected' : ''}>${esc(o.ad)}</option>`).join('');
  }

  async function olustur(kap, mevcut) {
    const m = mevcut || {};
    kap.innerHTML = `
      <div class="form-izgara">
        <label class="alan">İşletme adı *
          <input name="ad" maxlength="150" required value="${esc(m.ad)}">
        </label>
        <label class="alan">Telefon
          <input name="telefon" maxlength="20" inputmode="tel" value="${esc(m.telefon)}" placeholder="0216 111 00 00">
        </label>
        <label class="alan tam">Açıklama <small>Tesisinizi tanıtın: kapalı/açık saha, otopark, duş, kafeterya...</small>
          <textarea name="aciklama" maxlength="5000">${esc(m.aciklama)}</textarea>
        </label>
      </div>

      <fieldset class="bolum">
        <legend>Konum</legend>
        <div class="form-izgara">
          <label class="alan">İl *<select name="il"></select></label>
          <label class="alan">İlçe *<select name="ilce" disabled><option value="">Önce il seçin</option></select></label>
          <label class="alan">Mahalle *<select name="mahalle" disabled><option value="">Önce ilçe seçin</option></select></label>
          <label class="alan tam">Açık adres
            <input name="adres" maxlength="255" value="${esc(m.adres)}" placeholder="Cadde, sokak, numara">
          </label>
          <div class="tam">
            <div class="ikincil kucuk" style="margin-bottom:.4rem">Mahalleyi seçince harita oraya gider ve işaretçi mahallenin ortasına konur.
              İşaretçiyi işletmenizin tam yerine sürükleyin ya da haritaya tıklayın. Haritadan seçerseniz il, ilçe ve mahalle kendiliğinden dolar.</div>
            <div class="harita" id="konum-haritasi"></div>
            <div class="kucuk ikincil" style="margin-top:.4rem">
              <span id="konum-yazi"></span> <span id="konum-durum"></span>
              <button type="button" class="bag kucuk" id="konum-temizle">Konumu kaldır</button>
            </div>
          </div>
        </div>
      </fieldset>

      <fieldset>
        <legend>Çalışma saatleri ve randevu blokları</legend>
        <div class="form-izgara">
          <label class="alan">Açılış<select name="acilis">${saatSecenekleri(m.acilisSaati || '09:00', false)}</select></label>
          <label class="alan">Kapanış<select name="kapanis">${saatSecenekleri(m.kapanisSaati || '24:00', true)}</select></label>
          <label class="alan">Blok süresi (dakika) <small>30 ile 180 arası</small>
            <input name="blok" type="number" min="30" max="180" step="15" value="${esc(m.blokDakika || 90)}">
          </label>
        </div>
        <p class="kucuk ikincil" id="blok-onizleme" style="margin:.75rem 0 0"></p>
      </fieldset>`;

    // --- Adres arama (OpenStreetMap Nominatim) ---
    // Kullanım kuralı: saniyede en fazla 1 istek. İstekler sıraya alınır, sonuçlar saklanır.
    const NOMINATIM = 'https://nominatim.openstreetmap.org';
    const onbellek = new Map();
    let sonIstek = Promise.resolve();
    function nominatim(yol) {
      if (onbellek.has(yol)) return onbellek.get(yol);
      const sonuc = sonIstek.then(async () => {
        const cevap = await fetch(`${NOMINATIM}${yol}&format=jsonv2&accept-language=tr`);
        if (!cevap.ok) throw new Error('Harita servisine ulaşılamadı.');
        return cevap.json();
      });
      sonIstek = sonuc.catch(() => {}).then(() => new Promise((r) => setTimeout(r, 1100)));
      onbellek.set(yol, sonuc);
      sonuc.catch(() => onbellek.delete(yol));
      return sonuc;
    }
    async function yerBul(parcalar) {
      const q = parcalar.filter(Boolean).join(', ');
      const liste = await nominatim(`/search?limit=1&countrycodes=tr&q=${encodeURIComponent(q)}`);
      return liste[0] || null;
    }

    // --- İl -> ilçe -> mahalle listeleri ---
    const $ = (ad) => kap.querySelector(`[name="${ad}"]`);
    const il = $('il');
    const ilce = $('ilce');
    const mahalle = $('mahalle');
    const durum = kap.querySelector('#konum-durum');
    const seciliAd = (sel) => (sel.value ? sel.selectedOptions[0].textContent : '');

    async function ilceleriYukle(ilId, seciliId) {
      mahalle.innerHTML = '<option value="">Önce ilçe seçin</option>';
      mahalle.disabled = true;
      if (!ilId) {
        ilce.innerHTML = '<option value="">Önce il seçin</option>';
        ilce.disabled = true;
        return;
      }
      ilce.innerHTML = secenekler(await Api.get(`/api/konum/iller/${ilId}/ilceler`), seciliId, 'İlçe seçin');
      ilce.disabled = false;
    }
    async function mahalleleriYukle(ilceId, seciliId) {
      if (!ilceId) {
        mahalle.innerHTML = '<option value="">Önce ilçe seçin</option>';
        mahalle.disabled = true;
        return;
      }
      mahalle.innerHTML = secenekler(await Api.get(`/api/konum/ilceler/${ilceId}/mahalleler`), seciliId, 'Mahalle seçin');
      mahalle.disabled = false;
    }

    const iller = await Api.get('/api/konum/iller');
    if (!iller.length) {
      kap.insertAdjacentHTML('afterbegin', `<div class="uyari kirmizi">Veritabanında il / ilçe / mahalle kaydı yok.
        Önce <code>veritabani/baslangic_verisi.sql</code> ve <code>konum_verisi.sql</code> dosyalarının çalıştırılması gerekiyor.</div>`);
    }
    il.innerHTML = secenekler(iller, m.ilId, 'İl seçin');
    if (m.ilId) {
      await ilceleriYukle(m.ilId, m.ilceId);
      await mahalleleriYukle(m.ilceId, m.mahalleId);
    }

    // --- Harita ---
    let konum = m.enlem != null && m.boylam != null ? [Number(m.enlem), Number(m.boylam)] : null;
    const konumYazi = kap.querySelector('#konum-yazi');
    const harita = L.map(kap.querySelector('#konum-haritasi')).setView(konum || [39.0, 35.2], konum ? 16 : 6);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap katkıcıları',
    }).addTo(harita);
    let isaret = null;
    function konumYaz() {
      konumYazi.textContent = konum
        ? `Seçilen konum: ${konum[0].toFixed(6)}, ${konum[1].toFixed(6)}.`
        : 'Konum seçilmedi (kullanıcılar haritada işletmenizi göremez).';
      kap.querySelector('#konum-temizle').classList.toggle('gizli', !konum);
    }
    function isaretKoy(latlng) {
      konum = [Number(latlng.lat), Number(latlng.lng)];
      if (!isaret) {
        isaret = L.marker(latlng, { draggable: true }).addTo(harita);
        isaret.on('dragend', () => { isaretKoy(isaret.getLatLng()); adresiDoldur(); });
      } else {
        isaret.setLatLng(latlng);
      }
      konumYaz();
    }
    const durumYaz = (yazi) => { durum.textContent = yazi; };

    // Listeden seçilen bölgeye git. Mahalle seçildiyse işaretçiyi mahallenin ortasına koy.
    let bolgeSira = 0;
    async function bolgeyeGit(isaretleKoy) {
      const sira = ++bolgeSira;
      const parantezsiz = (ad) => ad.replace(/\s*\(.*$/, '');
      const ilAd = seciliAd(il);
      const ilceAd = seciliAd(ilce) === 'Merkez' ? '' : seciliAd(ilce);
      const mahalleAd = parantezsiz(seciliAd(mahalle));
      if (!ilAd) return;
      durumYaz('Haritada aranıyor...');
      try {
        let yer = mahalleAd ? await yerBul([mahalleAd, ilceAd, ilAd]) : null;
        if (!yer && ilce.value) yer = await yerBul([ilceAd || ilAd, ilAd]);
        if (!yer) yer = await yerBul([ilAd]);
        if (sira !== bolgeSira) return; // bu arada başka bir seçim yapıldı
        if (!yer) { durumYaz('Bu bölge haritada bulunamadı, yeri elle işaretleyin.'); return; }
        const [g1, g2, b1, b2] = yer.boundingbox.map(Number);
        harita.fitBounds([[g1, b1], [g2, b2]], { maxZoom: 16 });
        if (isaretleKoy) {
          isaretKoy({ lat: yer.lat, lng: yer.lon });
          durumYaz('İşaretçi bölgenin ortasına kondu; işletmenizin tam yerine sürükleyin.');
        } else {
          durumYaz('');
        }
      } catch {
        if (sira === bolgeSira) durumYaz('Harita servisine ulaşılamadı, yeri elle işaretleyin.');
      }
    }

    il.addEventListener('change', async () => {
      await ilceleriYukle(Number(il.value) || null).catch(hataGoster);
      bolgeyeGit(false);
    });
    ilce.addEventListener('change', async () => {
      await mahalleleriYukle(Number(ilce.value) || null).catch(hataGoster);
      bolgeyeGit(false);
    });
    mahalle.addEventListener('change', () => bolgeyeGit(Boolean(mahalle.value)));

    // Haritadan seçilen noktanın il / ilçe / mahallesini bulup listeleri doldur.
    let adresSira = 0;
    async function adresiDoldur() {
      const sira = ++adresSira;
      bolgeSira++; // bekleyen "bölgeye git" işlemi artık işaretçiyi taşımasın
      durumYaz('Adres bulunuyor...');
      try {
        const yer = await nominatim(`/reverse?zoom=17&addressdetails=1&lat=${konum[0].toFixed(6)}&lon=${konum[1].toFixed(6)}`);
        const a = (yer && yer.address) || {};
        const plaka = Number(String(a['ISO3166-2-lvl4'] || '').replace('TR-', ''));
        if (!plaka || a.country_code !== 'tr') { durumYaz('Seçilen nokta Türkiye sınırları içinde değil.'); return; }
        const p = new URLSearchParams({ ilId: plaka });
        [a.town, a.county, a.city_district, a.district, a.municipality, a.city].filter(Boolean).forEach((x) => p.append('ilce', x));
        [a.suburb, a.neighbourhood, a.quarter, a.village, a.hamlet, a.residential].filter(Boolean).forEach((x) => p.append('mahalle', x));
        const e = await Api.get(`/api/konum/eslestir?${p}`);
        if (sira !== adresSira) return;
        if (!e.ilId) { durumYaz('Bu il listede bulunamadı.'); return; }
        il.value = e.ilId;
        await ilceleriYukle(e.ilId, e.ilceId);
        if (e.ilceId) await mahalleleriYukle(e.ilceId, e.mahalleId);
        if (sira !== adresSira) return;
        if (!$('adres').value.trim() && a.road) {
          $('adres').value = [a.road, a.house_number].filter(Boolean).join(' No:');
        }
        durumYaz(e.mahalleId ? 'İl, ilçe ve mahalle haritadan dolduruldu.'
          : e.ilceId ? 'Mahalle listede bulunamadı, lütfen listeden seçin.'
            : 'İlçe bulunamadı, lütfen listeden seçin.');
      } catch {
        if (sira === adresSira) durumYaz('Adres bulunamadı, il / ilçe / mahalleyi listeden seçin.');
      }
    }

    if (konum) isaretKoy({ lat: konum[0], lng: konum[1] });
    else if (m.mahalleId) bolgeyeGit(false);
    harita.on('click', (e) => { isaretKoy(e.latlng); adresiDoldur(); });
    kap.querySelector('#konum-temizle').addEventListener('click', () => {
      if (isaret) { harita.removeLayer(isaret); isaret = null; }
      konum = null;
      durumYaz('');
      konumYaz();
    });
    konumYaz();
    // Form gizli bir alanda çizilirse harita boyutu sonradan düzelsin
    setTimeout(() => harita.invalidateSize(), 200);

    // --- Blok önizleme ---
    const onizleme = kap.querySelector('#blok-onizleme');
    function blokOnizle() {
      const a = saatDakika($('acilis').value);
      const k = saatDakika($('kapanis').value);
      const b = Number($('blok').value);
      if (!(b >= 30 && b <= 180)) {
        onizleme.textContent = 'Blok süresi 30 ile 180 dakika arasında olmalı.';
        return;
      }
      if (k <= a) {
        onizleme.textContent = 'Kapanış saati açılıştan sonra olmalı.';
        return;
      }
      const bloklar = [];
      for (let s = a; s + b <= k; s += b) bloklar.push(`${dakikaSaat(s)}–${dakikaSaat(s + b)}`);
      const artan = (k - a) % b;
      onizleme.innerHTML = bloklar.length
        ? `Bu ayarlarla günde <strong>${bloklar.length} blok</strong> olur: ${bloklar.join(', ')}.`
          + (artan ? ` Son ${artan} dakika bloğa sığmadığı için boş kalır.` : '')
        : 'Bu saatler arasına hiç blok sığmıyor.';
    }
    ['acilis', 'kapanis', 'blok'].forEach((ad) => $(ad).addEventListener('input', blokOnizle));
    blokOnizle();

    return {
      deger() {
        const ad = $('ad').value.trim();
        if (!ad) throw new Error('İşletme adı boş olamaz.');
        if (!mahalle.value) throw new Error('İl, ilçe ve mahalle seçilmeli.');
        return {
          ad,
          aciklama: $('aciklama').value.trim(),
          telefon: $('telefon').value.trim(),
          adres: $('adres').value.trim(),
          mahalleId: Number(mahalle.value),
          enlem: konum ? Number(konum[0].toFixed(7)) : null,
          boylam: konum ? Number(konum[1].toFixed(7)) : null,
          acilisSaati: $('acilis').value,
          kapanisSaati: $('kapanis').value,
          blokDakika: Number($('blok').value),
        };
      },
    };
  }

  return { olustur };
})();
