// Panel ana sayfası (özet).
const AY_ADLARI = ['Oca', 'Şub', 'Mar', 'Nis', 'May', 'Haz', 'Tem', 'Ağu', 'Eyl', 'Eki', 'Kas', 'Ara'];

function ayAdi(anahtar) {
  const [y, a] = anahtar.split('-').map(Number);
  return `${AY_ADLARI[a - 1]} ${String(y).slice(2)}`;
}

function kart(etiket, deger, not = '') {
  return `<div class="kart stat"><div class="etiket">${esc(etiket)}</div>
    <div class="deger">${esc(deger)}</div>${not ? `<div class="not">${esc(not)}</div>` : ''}</div>`;
}

// Tek serili sütun grafik: her sütunun üstünde değeri, üzerine gelince ayrıntı, altında tablo görünümü.
function sutunGrafik(kap, veriler) {
  const enBuyuk = Math.max(1, ...veriler.map((v) => Number(v.aktif)));
  kap.innerHTML = `
    <div class="sutunlar" role="img" aria-label="Aylara göre aktif randevu sayısı">
      ${veriler.map((v) => {
        const yuzde = (Number(v.aktif) / enBuyuk) * 100;
        return `<div class="sutun-kap" data-ipucu="${esc(ayAdi(v.ay))}: ${esc(v.aktif)} aktif randevu, ${esc(tl(v.gelir))} tahmini gelir">
          <span class="sutun-deger" style="bottom:calc(${yuzde}% + 2px)">${esc(v.aktif)}</span>
          <div class="sutun" style="height:${yuzde}%"></div>
        </div>`;
      }).join('')}
    </div>
    <div class="sutun-etiketler">${veriler.map((v) => `<span>${esc(ayAdi(v.ay))}</span>`).join('')}</div>
    <details class="tablo-gorunum"><summary>Tablo olarak göster</summary>
      <table><thead><tr><th>Ay</th><th class="sag">Aktif</th><th class="sag">Kullanıcı iptali</th><th class="sag">İşletme iptali</th><th class="sag">Tahmini gelir</th></tr></thead>
      <tbody>${veriler.map((v) => `<tr><td>${esc(ayAdi(v.ay))}</td><td class="sag sayi">${esc(v.aktif)}</td>
        <td class="sag sayi">${esc(v.kullaniciIptal)}</td><td class="sag sayi">${esc(v.isletmeIptal)}</td>
        <td class="sag sayi">${esc(tl(v.gelir))}</td></tr>`).join('')}</tbody></table>
      <p class="kucuk ikincil">Gelir, sahaların güncel fiyatıyla hesaplanır.</p>
    </details>`;
  ipucuBagla(kap);
}

// Tek serili yatay çubuk grafik.
function cubukGrafik(kap, veriler) {
  if (!veriler.length) {
    kap.innerHTML = '<p class="bos-durum">Henüz randevu yok.</p>';
    return;
  }
  const enBuyuk = Math.max(...veriler.map((v) => Number(v.adet)));
  kap.innerHTML = `<div class="cubuklar">
    ${veriler.map((v) => `<div class="cubuk-satir" data-ipucu="${esc(v.saat)} bloğu: ${esc(v.adet)} randevu">
      <span class="ad">${esc(v.saat)}</span>
      <span class="cubuk-yol"><span class="cubuk" style="width:${(Number(v.adet) / enBuyuk) * 100}%"></span>
      <span class="kucuk sayi">${esc(v.adet)}</span></span>
    </div>`).join('')}</div>`;
  ipucuBagla(kap);
}

Panel.baslat('ozet', async (isletme) => {
  document.getElementById('baslik').textContent = isletme.ad;
  document.getElementById('bugun').textContent = tarihMetni(bugunIso(), true);

  const bugun = bugunIso();
  const [ozet, bugunRandevular] = await Promise.all([
    Api.get(`/api/panel/isletmeler/${isletme.id}/ozet`),
    Api.get(`/api/panel/isletmeler/${isletme.id}/randevular?baslangic=${bugun}&bitis=${bugun}&durum=AKTIF`),
  ]);

  const k = ozet.kartlar;
  document.getElementById('kartlar').innerHTML = [
    kart('Bugünkü randevu', k.bugunRandevu),
    kart('İleri tarihli randevu', k.ileriRandevu, 'Yarından itibaren'),
    kart('Bu ay randevu', k.buAyRandevu),
    kart('Bu ay tahmini gelir', tl(k.buAyGelir), 'Sahaların güncel fiyatıyla'),
    kart('Ortalama puan', k.ortalamaPuan != null ? Number(k.ortalamaPuan).toFixed(1) + ' / 5' : '—', `${k.yorumSayisi} yorum`),
    kart('Okunmamış mesaj', k.okunmamisMesaj),
  ].join('');

  document.getElementById('bugun-liste').innerHTML = bugunRandevular.length
    ? `<div class="tablo-kap"><table><thead><tr><th>Saat</th><th>Saha</th><th>Kullanıcı</th><th>Telefon</th></tr></thead><tbody>
        ${bugunRandevular.map((r) => `<tr><td class="sayi">${esc(r.baslangic)}–${esc(r.bitis)}</td><td>${esc(r.sahaAd)}</td>
          <td>${esc(r.kullaniciAd)}</td><td>${esc(r.kullaniciTelefon || '—')}</td></tr>`).join('')}
      </tbody></table></div>`
    : '<p class="bos-durum">Bugün için randevu yok.</p>';

  sutunGrafik(document.getElementById('aylik'), ozet.aylik);
  cubukGrafik(document.getElementById('saatler'), ozet.saatler);

  document.getElementById('sahalar').innerHTML = ozet.sahalar.length
    ? `<table><thead><tr><th>Saha</th><th class="sag">Aktif randevu</th><th class="sag">Tahmini gelir</th></tr></thead><tbody>
        ${ozet.sahalar.map((s) => `<tr><td>${esc(s.ad)} ${s.aktif ? '' : durumRozeti('PASIF')}</td>
          <td class="sag sayi">${esc(s.randevu)}</td><td class="sag sayi">${esc(tl(s.gelir))}</td></tr>`).join('')}
      </tbody></table>`
    : '<p class="bos-durum">Henüz saha eklenmedi. <a href="/isletme/sahalar.html">Saha ekleyin</a></p>';

  document.getElementById('musteriler').innerHTML = ozet.enCokRandevu.length
    ? `<table><thead><tr><th>Kullanıcı</th><th>Telefon</th><th class="sag">Randevu</th><th>Son randevu</th></tr></thead><tbody>
        ${ozet.enCokRandevu.map((m) => `<tr><td>${esc(m.adSoyad)}</td><td>${esc(m.telefon || '—')}</td>
          <td class="sag sayi">${esc(m.randevu)}</td><td>${esc(tarihMetni(m.sonRandevu))}</td></tr>`).join('')}
      </tbody></table>`
    : '<p class="bos-durum">Henüz randevu yok.</p>';
});
