// Ortak yardımcılar: API çağrıları, CSRF, bildirimler, biçimlendirme.
// Kullanıcı tarafı sayfaları da bu dosyayı kullanabilir.

function csrfCerezi() {
  const m = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/);
  return m ? decodeURIComponent(m[1]) : null;
}

const Api = {
  async istek(yontem, url, govde) {
    const secenek = { method: yontem, headers: { Accept: 'application/json' }, credentials: 'same-origin' };
    if (yontem !== 'GET') {
      if (!csrfCerezi()) {
        // Çerez henüz yoksa bir GET ile alınır (sunucu her yanıtta yazar).
        await fetch('/api/konum/iller', { credentials: 'same-origin' });
      }
      secenek.headers['X-XSRF-TOKEN'] = csrfCerezi() || '';
    }
    if (govde instanceof FormData) {
      secenek.body = govde;
    } else if (govde !== undefined) {
      secenek.headers['Content-Type'] = 'application/json';
      secenek.body = JSON.stringify(govde);
    }

    const yanit = await fetch(url, secenek);
    if (yanit.status === 401 && !url.startsWith('/api/auth/')) {
      location.href = '/giris.html?geri=' + encodeURIComponent(location.pathname + location.search);
      throw new Error('Oturum süresi doldu, lütfen tekrar giriş yapın.');
    }
    const metin = await yanit.text();
    let veri = null;
    if (metin) {
      try { veri = JSON.parse(metin); } catch { veri = null; }
    }
    if (!yanit.ok) {
      const hata = new Error((veri && veri.mesaj) || (yanit.status === 403 ? 'Bu işlem için yetkiniz yok.' : 'İşlem başarısız oldu.'));
      hata.durum = yanit.status;
      throw hata;
    }
    return veri;
  },
  get(url) { return this.istek('GET', url); },
  post(url, govde) { return this.istek('POST', url, govde === undefined ? {} : govde); },
  put(url, govde) { return this.istek('PUT', url, govde); },
  sil(url) { return this.istek('DELETE', url); },
};

// --- HTML'e güvenli yazı (XSS'e karşı her kullanıcı verisi bundan geçmeli) ---
function esc(deger) {
  if (deger === null || deger === undefined) return '';
  return String(deger)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}

// --- Biçimlendirme ---
const paraBicimi = new Intl.NumberFormat('tr-TR', { style: 'currency', currency: 'TRY', maximumFractionDigits: 2 });
function tl(deger) { return paraBicimi.format(Number(deger || 0)); }

function tarihMetni(iso, uzun = false) {
  if (!iso) return '';
  const [y, a, g] = String(iso).slice(0, 10).split('-').map(Number);
  const t = new Date(y, a - 1, g);
  return t.toLocaleDateString('tr-TR', uzun
    ? { day: 'numeric', month: 'long', year: 'numeric', weekday: 'long' }
    : { day: 'numeric', month: 'short', year: 'numeric', weekday: 'short' });
}

function zamanMetni(iso) {
  if (!iso) return '';
  const t = new Date(iso);
  return t.toLocaleString('tr-TR', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
}

function bugunIso() {
  const t = new Date();
  return `${t.getFullYear()}-${String(t.getMonth() + 1).padStart(2, '0')}-${String(t.getDate()).padStart(2, '0')}`;
}

function gunEkle(iso, gun) {
  const [y, a, g] = iso.split('-').map(Number);
  const t = new Date(y, a - 1, g + gun);
  return `${t.getFullYear()}-${String(t.getMonth() + 1).padStart(2, '0')}-${String(t.getDate()).padStart(2, '0')}`;
}

const DURUM_ADI = {
  AKTIF: 'Aktif', KULLANICI_IPTAL: 'Kullanıcı iptali', ISLETME_IPTAL: 'İşletme iptali',
  BEKLEMEDE: 'Onay bekliyor', ONAYLI: 'Onaylı', REDDEDILDI: 'Reddedildi', PASIF: 'Pasif',
};
function durumRozeti(durum) {
  return `<span class="rozet ${esc(durum)}">${esc(DURUM_ADI[durum] || durum)}</span>`;
}

function yildizlar(puan) {
  const p = Math.round(Number(puan) || 0);
  return `<span class="yildiz" aria-label="${p} / 5">${'★'.repeat(p)}${'☆'.repeat(5 - p)}</span>`;
}

// --- Bildirim ---
function bildir(mesaj, tur = 'basari') {
  let kap = document.getElementById('bildirimler');
  if (!kap) {
    kap = document.createElement('div');
    kap.id = 'bildirimler';
    kap.setAttribute('role', 'status');
    document.body.appendChild(kap);
  }
  const el = document.createElement('div');
  el.className = 'bildirim ' + tur;
  el.textContent = mesaj;
  kap.appendChild(el);
  setTimeout(() => el.remove(), tur === 'hata' ? 6000 : 3500);
}
function hataGoster(e) { bildir(e.message || String(e), 'hata'); }

// --- Basit pencere (modal). icerikHtml güvenli olmalı (esc ile hazırlanmış). ---
function pencereAc(icerikHtml) {
  const arka = document.createElement('div');
  arka.className = 'pencere-arka';
  arka.innerHTML = `<div class="pencere" role="dialog" aria-modal="true">${icerikHtml}</div>`;
  const kapat = () => { arka.remove(); document.removeEventListener('keydown', tus); };
  const tus = (e) => { if (e.key === 'Escape') kapat(); };
  arka.addEventListener('click', (e) => { if (e.target === arka) kapat(); });
  document.addEventListener('keydown', tus);
  document.body.appendChild(arka);
  arka.querySelectorAll('[data-kapat]').forEach((b) => b.addEventListener('click', kapat));
  return { el: arka.querySelector('.pencere'), kapat };
}

// --- Grafik ipucu (hover) ---
function ipucuBagla(kapsayici) {
  let ipucu = document.querySelector('.ipucu');
  if (!ipucu) {
    ipucu = document.createElement('div');
    ipucu.className = 'ipucu gizli';
    document.body.appendChild(ipucu);
  }
  kapsayici.querySelectorAll('[data-ipucu]').forEach((el) => {
    el.addEventListener('mousemove', (e) => {
      ipucu.textContent = el.dataset.ipucu;
      ipucu.classList.remove('gizli');
      ipucu.style.left = (e.clientX + 12) + 'px';
      ipucu.style.top = (e.clientY - 30) + 'px';
    });
    el.addEventListener('mouseleave', () => ipucu.classList.add('gizli'));
  });
}
