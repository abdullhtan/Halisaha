Panel.baslat('sahalar', async (isletme) => {
  document.getElementById('blok-bilgi').textContent =
    `Fiyat bir blok içindir (${isletme.blokDakika} dakika).`;

  async function yukle() {
    const sahalar = await Api.get(`/api/panel/isletmeler/${isletme.id}/sahalar`);
    const kap = document.getElementById('liste');
    if (!sahalar.length) {
      kap.innerHTML = '<p class="bos-durum">Henüz saha yok. Randevu alınabilmesi için en az bir saha ekleyin.</p>';
      return;
    }
    kap.innerHTML = `<table class="mobil-kart">
      <thead><tr><th>Saha adı</th><th>Blok fiyatı (₺)</th><th>Durum</th><th class="sag">İleri tarihli randevu</th><th class="sag">Toplam randevu</th><th></th></tr></thead>
      <tbody>${sahalar.map((s) => `
        <tr data-id="${s.id}">
          <td data-etiket="Saha adı"><input name="ad" maxlength="100" value="${esc(s.ad)}" aria-label="Saha adı"></td>
          <td data-etiket="Blok fiyatı (₺)"><input name="fiyat" type="number" min="1" step="0.01" value="${esc(s.fiyat)}" style="width:8rem" aria-label="Fiyat"></td>
          <td data-etiket="Durum">${durumRozeti(s.aktif ? 'AKTIF' : 'PASIF')}</td>
          <td class="sag sayi" data-etiket="İleri tarihli randevu">${esc(s.gelecekRandevu)}</td>
          <td class="sag sayi" data-etiket="Toplam randevu">${esc(s.toplamRandevu)}</td>
          <td class="islem">
            <button type="button" class="kucuk-buton" data-islem="kaydet">Kaydet</button>
            <button type="button" class="ikinci kucuk-buton" data-islem="aktiflik">${s.aktif ? 'Pasif yap' : 'Aktif yap'}</button>
            ${s.toplamRandevu === 0 ? '<button type="button" class="tehlike kucuk-buton" data-islem="sil">Sil</button>' : ''}
          </td>
        </tr>`).join('')}
      </tbody></table>`;

    kap.querySelectorAll('tr[data-id]').forEach((satir) => {
      const saha = sahalar.find((s) => s.id === Number(satir.dataset.id));
      const govde = (aktif) => ({ ad: satir.querySelector('[name=ad]').value.trim(), fiyat: Number(satir.querySelector('[name=fiyat]').value), aktif });
      satir.querySelectorAll('[data-islem]').forEach((b) => b.addEventListener('click', async () => {
        try {
          if (b.dataset.islem === 'kaydet') {
            await Api.put(`/api/panel/sahalar/${saha.id}`, govde(saha.aktif));
            bildir('Saha kaydedildi.');
          } else if (b.dataset.islem === 'aktiflik') {
            await Api.put(`/api/panel/sahalar/${saha.id}`, { ad: saha.ad, fiyat: saha.fiyat, aktif: !saha.aktif });
            bildir(saha.aktif ? 'Saha pasif yapıldı.' : 'Saha aktif yapıldı.');
          } else if (b.dataset.islem === 'sil') {
            if (!confirm(`"${saha.ad}" silinsin mi?`)) return;
            await Api.sil(`/api/panel/sahalar/${saha.id}`);
            bildir('Saha silindi.');
          }
          await yukle();
        } catch (hata) {
          hataGoster(hata);
        }
      }));
    });
  }

  const form = document.getElementById('yeni-saha');
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      await Api.post(`/api/panel/isletmeler/${isletme.id}/sahalar`, {
        ad: form.ad.value.trim(), fiyat: Number(form.fiyat.value),
      });
      form.reset();
      bildir('Saha eklendi.');
      await yukle();
    } catch (hata) {
      hataGoster(hata);
    }
  });

  await yukle();
});
