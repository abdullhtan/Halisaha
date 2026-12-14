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
          <label class="alan">İlçe *
            <input name="ilce" list="ilce-onerileri" maxlength="100" autocomplete="off" disabled placeholder="Önce il seçin" value="${esc(m.ilce)}">
            <datalist id="ilce-onerileri"></datalist>
          </label>
          <label class="alan">Mahalle *
            <input name="mahalle" list="mahalle-onerileri" maxlength="150" autocomplete="off" disabled placeholder="Önce ilçe yazın" value="${esc(m.mahalle)}">
            <datalist id="mahalle-onerileri"></datalist>
          </label>
          <p class="tam kucuk ikincil" style="margin:-.4rem 0 0">İlçe ve mahalleyi yazın. Daha önce girilmişse öneri olarak çıkar, listede yoksa yazdığınız yeni olarak eklenir.</p>
          <label class="alan tam">Açık adres
            <input name="adres" maxlength="255" value="${esc(m.adres)}" placeholder="Cadde, sokak, numara">
          </label>
          <div class="tam">
            <div class="ikincil kucuk" style="margin-bottom:.4rem">Haritada işletmenizin yerine tıklayın. İşaretçiyi sürükleyerek düzeltebilirsiniz.</div>
            <div class="harita" id="konum-haritasi"></div>
            <div class="kucuk ikincil" style="margin-top:.4rem">
              <span id="konum-yazi"></span>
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

    const $ = (ad) => kap.querySelector(`[name="${ad}"]`);
    const il = $('il');
    const ilce = $('ilce');
    const mahalle = $('mahalle');

    // --- İl (listeden) / ilçe ve mahalle (yazılır, var olanlar öneri olarak çıkar) ---
    const ilceOneri = kap.querySelector('#ilce-onerileri');
    const mahalleOneri = kap.querySelector('#mahalle-onerileri');
    const ayni = (a, b) => a.trim().toLocaleLowerCase('tr') === b.trim().toLocaleLowerCase('tr');
    const oneriYaz = (datalist, liste) => {
      datalist.innerHTML = liste.map((o) => `<option value="${esc(o.ad)}"></option>`).join('');
    };
    let ilceler = [];

    async function ilceleriYukle(ilId) {
      ilceler = ilId ? await Api.get(`/api/konum/iller/${ilId}/ilceler`) : [];
      oneriYaz(ilceOneri, ilceler);
      ilce.disabled = !ilId;
      ilce.placeholder = ilId ? 'Örn. Kadıköy' : 'Önce il seçin';
      await mahalleleriYukle();
    }
    async function mahalleleriYukle() {
      const bulunan = ilceler.find((x) => ayni(x.ad, ilce.value));
      const liste = bulunan ? await Api.get(`/api/konum/ilceler/${bulunan.id}/mahalleler`) : [];
      oneriYaz(mahalleOneri, liste);
      mahalle.disabled = !ilce.value.trim();
      mahalle.placeholder = ilce.value.trim() ? 'Örn. Caferağa' : 'Önce ilçe yazın';
    }
    il.addEventListener('change', () => {
      ilce.value = '';
      mahalle.value = '';
      ilceleriYukle(Number(il.value) || null).catch(hataGoster);
    });
    let bekleme;
    ilce.addEventListener('input', () => {
      clearTimeout(bekleme);
      bekleme = setTimeout(() => mahalleleriYukle().catch(hataGoster), 250);
    });

    const iller = await Api.get('/api/konum/iller');
    if (!iller.length) {
      kap.insertAdjacentHTML('afterbegin', `<div class="uyari kirmizi">Veritabanında il kaydı yok.
        Önce <code>veritabani/baslangic_verisi.sql</code> dosyasının çalıştırılması gerekiyor.</div>`);
    }
    il.innerHTML = secenekler(iller, m.ilId, 'İl seçin');
    if (m.ilId) await ilceleriYukle(m.ilId);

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
        ? `Seçilen konum: ${konum[0].toFixed(6)}, ${konum[1].toFixed(6)}`
        : 'Konum seçilmedi (kullanıcılar haritada işletmenizi göremez).';
      kap.querySelector('#konum-temizle').classList.toggle('gizli', !konum);
    }
    function isaretKoy(latlng) {
      konum = [latlng.lat, latlng.lng];
      if (!isaret) {
        isaret = L.marker(latlng, { draggable: true }).addTo(harita);
        isaret.on('dragend', () => isaretKoy(isaret.getLatLng()));
      } else {
        isaret.setLatLng(latlng);
      }
      konumYaz();
    }
    if (konum) isaretKoy({ lat: konum[0], lng: konum[1] });
    harita.on('click', (e) => isaretKoy(e.latlng));
    kap.querySelector('#konum-temizle').addEventListener('click', () => {
      if (isaret) { harita.removeLayer(isaret); isaret = null; }
      konum = null;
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
        if (!il.value || !ilce.value.trim() || !mahalle.value.trim()) throw new Error('İl seçilmeli, ilçe ve mahalle yazılmalı.');
        return {
          ad,
          aciklama: $('aciklama').value.trim(),
          telefon: $('telefon').value.trim(),
          adres: $('adres').value.trim(),
          ilId: Number(il.value),
          ilce: ilce.value.trim(),
          mahalle: mahalle.value.trim(),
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
