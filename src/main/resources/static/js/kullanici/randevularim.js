// Randevularım: yaklaşan / geçmiş / iptal edilen. İptal ve yorum yapma buradan.
(async () => {
  await Ust.baslat('randevular', { girisGerekli: true });

  const liste = document.getElementById('liste');
  let randevular = [];
  let sekme = new URLSearchParams(location.search).get('sekme') || 'yaklasan';

  const SEKMELER = {
    yaklasan: (r) => r.durum === 'AKTIF' && r.gelecekte,
    gecmis: (r) => r.durum === 'AKTIF' && !r.gelecekte,
    iptal: (r) => r.durum !== 'AKTIF',
  };
  const BOS_MESAJ = {
    yaklasan: 'Yaklaşan randevunuz yok. <a href="/">Hemen bir saha bulun.</a>',
    gecmis: 'Henüz oynanmış maçınız yok.',
    iptal: 'İptal edilmiş randevunuz yok.',
  };

  function kartHtml(r) {
    const iptalBilgi = r.durum === 'ISLETME_IPTAL'
      ? `<div class="uyari kirmizi" style="margin:.6rem 0 0">İşletme bu randevuyu iptal etti${r.iptalSebebi ? `: <strong>${esc(r.iptalSebebi)}</strong>` : '.'}</div>`
      : '';
    const yorum = r.puan != null
      ? `<div style="margin-top:.5rem">${yildizlar(r.puan)} <span class="kucuk ikincil">Yorumunuz</span>
           ${r.yorum ? `<div class="kucuk" style="white-space:pre-wrap">${esc(r.yorum)}</div>` : ''}</div>`
      : '';
    const iptalNotu = r.durum === 'AKTIF' && r.gelecekte && !r.iptalEdilebilir
      ? '<span class="kucuk ikincil">3 saatten az kaldı, iptal edilemez</span>' : '';
    return `
      <div class="kart randevu-kart">
        <div>
          <div class="zaman">${esc(tarihMetni(r.tarih, true))} · ${esc(r.baslangic)} – ${esc(r.bitis)}</div>
          <div style="margin-top:.2rem"><a href="/saha.html?id=${r.isletmeId}"><strong>${esc(r.isletmeAd)}</strong></a>
            · ${esc(r.sahaAd)} · <span class="sayi">${tl(r.fiyat)}</span></div>
          <div class="kucuk ikincil">${esc(r.adres)}${r.isletmeTelefon ? ` · <a href="tel:${esc(r.isletmeTelefon)}">${esc(r.isletmeTelefon)}</a>` : ''}</div>
          ${iptalBilgi}${yorum}
        </div>
        <div class="islemler">
          ${durumRozeti(r.durum)}
          ${r.iptalEdilebilir ? `<button type="button" class="ikinci kucuk-buton" data-iptal="${r.id}">İptal et</button>` : iptalNotu}
          ${r.yorumYapilabilir ? `<button type="button" class="kucuk-buton" data-yorum="${r.id}">★ Yorum yap</button>` : ''}
        </div>
      </div>`;
  }

  function ciz() {
    document.querySelectorAll('[data-sekme]').forEach((b) => {
      b.classList.toggle('secili', b.dataset.sekme === sekme);
      const adet = randevular.filter(SEKMELER[b.dataset.sekme]).length;
      b.textContent = b.textContent.replace(/\s*\(\d+\)$/, '') + (adet ? ` (${adet})` : '');
    });
    let secilen = randevular.filter(SEKMELER[sekme]);
    // Yaklaşanlar en yakından, diğerleri en yeniden başlasın (sunucu yeniden eskiye gönderiyor)
    if (sekme === 'yaklasan') secilen = secilen.reverse();
    liste.innerHTML = secilen.length ? secilen.map(kartHtml).join('') : `<div class="kart bos-durum">${BOS_MESAJ[sekme]}</div>`;

    liste.querySelectorAll('[data-iptal]').forEach((b) => b.addEventListener('click', () =>
      iptalEt(randevular.find((r) => r.id === Number(b.dataset.iptal)))));
    liste.querySelectorAll('[data-yorum]').forEach((b) => b.addEventListener('click', () =>
      yorumYap(randevular.find((r) => r.id === Number(b.dataset.yorum)))));
  }

  async function yukle() {
    randevular = await Api.get('/api/kullanici/randevular');
    ciz();
  }

  function iptalEt(r) {
    const p = pencereAc(`
      <h2>Randevuyu iptal et</h2>
      <p>${esc(r.isletmeAd)} · ${esc(r.sahaAd)}<br>${esc(tarihMetni(r.tarih, true))}, ${esc(r.baslangic)} – ${esc(r.bitis)}</p>
      <p class="kucuk ikincil">İptal edilen saat başkaları tarafından alınabilir hale gelir. Bu işlem geri alınamaz.</p>
      <div class="form-alt">
        <button type="button" class="ikinci" data-kapat>Vazgeç</button>
        <button type="button" class="tehlike" id="evet">İptal et</button>
      </div>`);
    const evet = p.el.querySelector('#evet');
    evet.addEventListener('click', async () => {
      evet.disabled = true;
      try {
        await Api.post(`/api/kullanici/randevular/${r.id}/iptal`);
        p.kapat();
        bildir('Randevu iptal edildi.');
        await yukle();
      } catch (hata) {
        hataGoster(hata);
        evet.disabled = false;
      }
    });
  }

  function yorumYap(r) {
    let puan = 0;
    const p = pencereAc(`
      <h2>${esc(r.isletmeAd)} nasıldı?</h2>
      <p class="kucuk ikincil">${esc(r.sahaAd)} · ${esc(tarihMetni(r.tarih))} ${esc(r.baslangic)}</p>
      <div class="puan-secici" role="radiogroup" aria-label="Puan">
        ${[1, 2, 3, 4, 5].map((n) => `<button type="button" data-puan="${n}" aria-label="${n} yıldız">★</button>`).join('')}
      </div>
      <label class="alan">Yorumunuz <small>(isteğe bağlı)</small>
        <textarea id="yorum-metni" maxlength="1000" placeholder="Zemin, soyunma odası, ışıklandırma…"></textarea>
      </label>
      <div class="form-alt">
        <button type="button" class="ikinci" data-kapat>Vazgeç</button>
        <button type="button" id="gonder" disabled>Gönder</button>
      </div>`);
    const gonder = p.el.querySelector('#gonder');
    const yildizDugmeleri = p.el.querySelectorAll('[data-puan]');
    yildizDugmeleri.forEach((y) => y.addEventListener('click', () => {
      puan = Number(y.dataset.puan);
      yildizDugmeleri.forEach((x) => x.classList.toggle('secili', Number(x.dataset.puan) <= puan));
      gonder.disabled = false;
    }));
    gonder.addEventListener('click', async () => {
      gonder.disabled = true;
      try {
        await Api.post(`/api/kullanici/randevular/${r.id}/yorum`, { puan, yorum: p.el.querySelector('#yorum-metni').value });
        p.kapat();
        bildir('Yorumunuz için teşekkürler!');
        await yukle();
      } catch (hata) {
        hataGoster(hata);
        gonder.disabled = false;
      }
    });
  }

  document.querySelectorAll('[data-sekme]').forEach((b) => b.addEventListener('click', () => {
    sekme = b.dataset.sekme;
    history.replaceState(null, '', `?sekme=${sekme}`);
    ciz();
  }));

  try { await yukle(); } catch (hata) { liste.innerHTML = ''; hataGoster(hata); }
})();
