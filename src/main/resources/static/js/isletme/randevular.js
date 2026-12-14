// Randevular: günlük tablo (sahalar x saat blokları) ve filtreli liste.
Panel.baslat('randevular', async (isletme) => {
  const gunInput = document.getElementById('gun');
  const adrestekiGun = new URLSearchParams(location.search).get('tarih');
  let gun = /^\d{4}-\d{2}-\d{2}$/.test(adrestekiGun || '') ? adrestekiGun : bugunIso();

  // ---------- Randevu ayrıntısı + iptal penceresi ----------
  function detayAc(r, sonra) {
    const iptalEdilebilir = r.durum === 'AKTIF' && r.gelecekte;
    const p = pencereAc(`
      <h2>Randevu #${esc(r.id)}</h2>
      <dl>
        <dt>Durum</dt><dd>${durumRozeti(r.durum)}</dd>
        <dt>Tarih</dt><dd>${esc(tarihMetni(r.tarih, true))}</dd>
        <dt>Saat</dt><dd>${esc(r.baslangic)} – ${esc(r.bitis)}</dd>
        <dt>Saha</dt><dd>${esc(r.sahaAd)} · ${esc(tl(r.fiyat))}</dd>
        <dt>Kullanıcı</dt><dd>${esc(r.kullaniciAd)}</dd>
        <dt>Telefon</dt><dd>${r.kullaniciTelefon ? `<a href="tel:${esc(r.kullaniciTelefon)}">${esc(r.kullaniciTelefon)}</a>` : '—'}</dd>
        <dt>E-posta</dt><dd>${esc(r.kullaniciEposta)}</dd>
        <dt>Alındığı an</dt><dd>${esc(zamanMetni(r.olusturma))}</dd>
        ${r.iptalSebebi ? `<dt>İptal sebebi</dt><dd>${esc(r.iptalSebebi)}</dd>` : ''}
        ${r.puan ? `<dt>Yorum puanı</dt><dd>${yildizlar(r.puan)}</dd>` : ''}
      </dl>
      ${iptalEdilebilir ? `
        <form id="iptal-formu">
          <label class="alan">İptal sebebi <small>Kullanıcı bu sebebi görecek</small>
            <textarea name="sebep" maxlength="255" required placeholder="Örn. zemin bakımı"></textarea>
          </label>
          <div class="form-alt">
            <button type="button" class="ikinci" data-kapat>Vazgeç</button>
            <button type="submit" class="tehlike">Randevuyu iptal et</button>
          </div>
        </form>`
        : `<div class="form-alt"><button type="button" class="ikinci" data-kapat>Kapat</button></div>`}
    `);
    const form = p.el.querySelector('#iptal-formu');
    if (form) {
      form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const sebep = form.sebep.value.trim();
        if (!sebep) { bildir('İptal sebebi yazılmalı.', 'hata'); return; }
        form.querySelector('button[type=submit]').disabled = true;
        try {
          await Api.post(`/api/panel/randevular/${r.id}/iptal`, { sebep });
          bildir('Randevu iptal edildi.');
          p.kapat();
          sonra();
        } catch (hata) {
          hataGoster(hata);
          form.querySelector('button[type=submit]').disabled = false;
        }
      });
    }
  }

  // ---------- Günlük tablo ----------
  async function takvimYukle() {
    gunInput.value = gun;
    document.getElementById('gun-yazi').textContent = tarihMetni(gun, true);
    history.replaceState(null, '', `?tarih=${gun}`);
    const t = await Api.get(`/api/panel/isletmeler/${isletme.id}/takvim?tarih=${gun}`);
    const kap = document.getElementById('takvim');

    if (!t.sahalar.length) {
      kap.innerHTML = '<p class="bos-durum">Henüz aktif saha yok. <a href="/isletme/sahalar.html">Saha ekleyin</a></p>';
      document.getElementById('uymayan').innerHTML = '';
      return;
    }

    const randevular = {};
    kap.innerHTML = `
      <table class="takvim">
        <thead><tr><th></th>${t.sahalar.map((s) => `<th>${esc(s.ad)}${s.aktif ? '' : ' ' + durumRozeti('PASIF')}
          <div class="kucuk ikincil" style="font-weight:400">${esc(tl(s.fiyat))}</div></th>`).join('')}</tr></thead>
        <tbody>
          ${t.bloklar.map((b, i) => `<tr>
            <td class="saat">${esc(b.baslangic)}<br>${esc(b.bitis)}</td>
            ${t.sahalar.map((s) => {
              const h = s.hucreler[i];
              if (h.randevu) {
                randevular[h.randevu.id] = h.randevu;
                return `<td><button type="button" class="hucre dolu ${h.gecmis ? 'gecti' : ''}" data-randevu="${h.randevu.id}" style="width:100%">
                  ${esc(h.randevu.kullaniciAd)}<span class="alt-yazi">${esc(h.randevu.kullaniciTelefon || '')}</span></button></td>`;
              }
              return `<td><div class="hucre ${h.gecmis ? 'gecmis' : 'bos'}">${h.gecmis ? '—' : 'Boş'}</div></td>`;
            }).join('')}
          </tr>`).join('')}
        </tbody>
      </table>
      <p class="kucuk ikincil">Çalışma saatleri ${esc(t.acilisSaati)}–${esc(t.kapanisSaati)}, blok süresi ${esc(t.blokDakika)} dakika.
        Ayrıntı ve iptal için dolu bir hücreye tıklayın.</p>`;
    kap.querySelectorAll('[data-randevu]').forEach((b) =>
      b.addEventListener('click', () => detayAc(randevular[b.dataset.randevu], takvimYukle)));

    const uymayan = document.getElementById('uymayan');
    uymayan.innerHTML = t.bloklaraUymayan.length
      ? `<div class="uyari sari bolum">Şu randevular bugünkü blok ayarlarına oturmuyor (eski ayarlarla alınmış):
          ${t.bloklaraUymayan.map((r) => `<button type="button" class="bag" data-uymayan="${r.id}">${esc(r.sahaAd)} ${esc(r.baslangic)}–${esc(r.bitis)} (${esc(r.kullaniciAd)})</button>`).join(', ')}</div>`
      : '';
    t.bloklaraUymayan.forEach((r) => { randevular[r.id] = r; });
    uymayan.querySelectorAll('[data-uymayan]').forEach((b) =>
      b.addEventListener('click', () => detayAc(randevular[b.dataset.uymayan], takvimYukle)));
  }

  gunInput.addEventListener('change', () => { if (gunInput.value) { gun = gunInput.value; takvimYukle().catch(hataGoster); } });
  document.getElementById('onceki-gun').addEventListener('click', () => { gun = gunEkle(gun, -1); takvimYukle().catch(hataGoster); });
  document.getElementById('sonraki-gun').addEventListener('click', () => { gun = gunEkle(gun, 1); takvimYukle().catch(hataGoster); });
  document.getElementById('bugun-dugme').addEventListener('click', () => { gun = bugunIso(); takvimYukle().catch(hataGoster); });

  // ---------- Liste ----------
  const filtre = document.getElementById('filtre');
  filtre.baslangic.value = bugunIso();
  filtre.bitis.value = gunEkle(bugunIso(), 30);
  const sahalar = await Api.get(`/api/panel/isletmeler/${isletme.id}/sahalar`);
  filtre.sahaId.insertAdjacentHTML('beforeend',
    sahalar.map((s) => `<option value="${s.id}">${esc(s.ad)}</option>`).join(''));

  let listeYuklendi = false;
  async function listeYukle() {
    const q = new URLSearchParams();
    ['baslangic', 'bitis', 'sahaId', 'durum'].forEach((ad) => { if (filtre[ad].value) q.set(ad, filtre[ad].value); });
    const liste = await Api.get(`/api/panel/isletmeler/${isletme.id}/randevular?${q}`);
    listeYuklendi = true;
    const aktif = liste.filter((r) => r.durum === 'AKTIF');
    document.getElementById('liste-ozet').textContent =
      `${liste.length} randevu (${aktif.length} aktif). Aktif randevuların tahmini tutarı: ${tl(aktif.reduce((t, r) => t + Number(r.fiyat), 0))}`
      + (liste.length >= 1000 ? ' — ilk 1000 kayıt gösteriliyor, aralığı daraltın.' : '');
    const kayitlar = {};
    document.getElementById('liste').innerHTML = liste.length
      ? `<table><thead><tr><th>Tarih</th><th>Saat</th><th>Saha</th><th>Kullanıcı</th><th>Telefon</th><th>Durum</th><th class="sag">Fiyat</th><th></th></tr></thead><tbody>
        ${liste.map((r) => {
          kayitlar[r.id] = r;
          return `<tr>
            <td>${esc(tarihMetni(r.tarih))}</td>
            <td class="sayi">${esc(r.baslangic)}–${esc(r.bitis)}</td>
            <td>${esc(r.sahaAd)}</td>
            <td>${esc(r.kullaniciAd)}</td>
            <td>${esc(r.kullaniciTelefon || '—')}</td>
            <td>${durumRozeti(r.durum)}${r.iptalSebebi ? `<div class="kucuk ikincil">${esc(r.iptalSebebi)}</div>` : ''}</td>
            <td class="sag sayi">${esc(tl(r.fiyat))}</td>
            <td class="islem">
              <button type="button" class="ikinci kucuk-buton" data-detay="${r.id}">Ayrıntı</button>
              ${r.durum === 'AKTIF' && r.gelecekte ? `<button type="button" class="tehlike kucuk-buton" data-detay="${r.id}">İptal et</button>` : ''}
            </td></tr>`;
        }).join('')}</tbody></table>`
      : '<p class="bos-durum">Bu filtrelere uyan randevu yok.</p>';
    document.querySelectorAll('#liste [data-detay]').forEach((b) =>
      b.addEventListener('click', () => detayAc(kayitlar[b.dataset.detay], () => listeYukle().catch(hataGoster))));
  }
  filtre.addEventListener('submit', (e) => { e.preventDefault(); listeYukle().catch(hataGoster); });

  // ---------- Sekmeler ----------
  document.querySelectorAll('[data-sekme]').forEach((b) => b.addEventListener('click', () => {
    document.querySelectorAll('[data-sekme]').forEach((x) => x.classList.toggle('secili', x === b));
    document.getElementById('sekme-gunluk').classList.toggle('gizli', b.dataset.sekme !== 'gunluk');
    document.getElementById('sekme-liste').classList.toggle('gizli', b.dataset.sekme !== 'liste');
    if (b.dataset.sekme === 'liste' && !listeYuklendi) listeYukle().catch(hataGoster);
    if (b.dataset.sekme === 'gunluk') takvimYukle().catch(hataGoster);
  }));

  await takvimYukle();
});
