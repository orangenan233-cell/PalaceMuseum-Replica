/* ==========================================================================
   Shared front-end code: header, menus, i18n, cookie bar, accessibility tools,
   feedback dialog, image viewer, slider and pagination helpers.
   Vanilla JS, no dependencies.
   ========================================================================== */
(function () {
  'use strict';
  var $ = function (s, r) { return (r || document).querySelector(s); };
  var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };
  var store = {
    get: function (k, d) { try { var v = localStorage.getItem(k); return v === null ? d : v; } catch (e) { return d; } },
    set: function (k, v) { try { localStorage.setItem(k, v); } catch (e) {} }
  };

  function esc(s) {
    return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
  }
  /* allow only <i>/<em> from trusted DB fields such as venue names */
  function safeInline(s) { return esc(s).replace(/&lt;(\/?)(i|em)&gt;/g, '<$1$2>'); }

  function api(path, opts) {
    opts = opts || {};
    var init = { method: opts.method || 'GET', headers: { 'Accept': 'application/json' }, credentials: 'same-origin' };
    if (opts.body) { init.headers['Content-Type'] = 'application/json'; init.body = JSON.stringify(opts.body); }
    return fetch(path, init).then(function (r) {
      return r.json().catch(function () { return {}; }).then(function (data) {
        if (!r.ok) { var e = new Error(data.error || ('HTTP ' + r.status)); e.status = r.status; e.data = data; throw e; }
        return data;
      });
    });
  }

  var toastTimer;
  function toast(msg, ms) {
    var t = $('#toast'); if (!t) return;
    t.textContent = msg; t.classList.add('show');
    clearTimeout(toastTimer); toastTimer = setTimeout(function () { t.classList.remove('show'); }, ms || 2600);
  }

  /* ------------------------------------------------------------ i18n */
  var lang = store.get('pm_lang', 'en') === 'zh' ? 'zh' : 'en';
  function t(key, en) { return lang === 'zh' && window.I18N_ZH && I18N_ZH[key] ? I18N_ZH[key] : en; }
  function applyI18n(root) {
    $$('[data-i18n]', root).forEach(function (el) {
      if (el.dataset.en === undefined) el.dataset.en = el.innerHTML;
      var zh = window.I18N_ZH && I18N_ZH[el.dataset.i18n];
      el.innerHTML = lang === 'zh' && zh ? zh : el.dataset.en;
    });
    $$('[data-i18n-ph]', root).forEach(function (el) {
      if (el.dataset.enPh === undefined) el.dataset.enPh = el.placeholder;
      el.placeholder = t(el.dataset.i18nPh, el.dataset.enPh);
    });
    document.documentElement.lang = lang === 'zh' ? 'zh-CN' : 'en';
    var lt = $('#langTxt'); if (lt) lt.textContent = lang === 'zh' ? '中文' : 'EN';
    $$('.lang .select-item').forEach(function (a) { a.classList.toggle('cur', a.dataset.lang === lang); });
  }
  function setLang(l) {
    lang = l; store.set('pm_lang', l); applyI18n();
    document.dispatchEvent(new CustomEvent('pm:lang', { detail: l }));
  }

  /* ------------------------------------------------------------ lazy images */
  var io = 'IntersectionObserver' in window ? new IntersectionObserver(function (entries) {
    entries.forEach(function (en) {
      if (!en.isIntersecting) return;
      var img = en.target; io.unobserve(img); loadImg(img);
    });
  }, { rootMargin: '300px 0px' }) : null;
  function loadImg(img) {
    var src = img.dataset.src; if (!src) return;
    img.onload = function () { img.classList.add('loaded'); };
    img.onerror = function () { img.classList.add('loaded'); markMissing(img); };
    img.src = src; img.removeAttribute('data-src');
  }
  var BLANK = 'data:image/gif;base64,R0lGODlhAQABAAAAACH5BAEKAAEALAAAAAABAAEAAAICTAEAOw==';
  function markMissing(img) {
    if (img.dataset.missing) return; img.dataset.missing = 1;
    img.onerror = null; img.src = BLANK; img.classList.add('ph-img');
  }
  function lazy(root) {
    $$('img[data-src]', root).forEach(function (img) {
      img.classList.add('lazy');
      if (io) io.observe(img); else loadImg(img);
    });
    /* static images that fail to load (assets not downloaded yet) get a neutral placeholder */
    $$('img:not([data-src])', root).forEach(function (img) {
      if (img.dataset.ph) return; img.dataset.ph = 1;
      var fail = function () { markMissing(img); };
      if (img.complete && img.naturalWidth === 0 && img.getAttribute('src')) fail(); else img.addEventListener('error', fail);
    });
  }

  /* ------------------------------------------------------------ header */
  function initHeader() {
    var header = $('#header');
    var nav = document.body.dataset.nav;
    $$('.nav-lv1-item').forEach(function (it) { if (it.dataset.nav === nav) it.classList.add('cur'); });
    var onScroll = function () {
      var y = window.pageYOffset;
      header.classList.toggle('scrolled', y > 10);
      var tt = $('#toTop'); if (tt) tt.classList.toggle('show', y > 600);
    };
    window.addEventListener('scroll', onScroll, { passive: true }); onScroll();

    var langBox = $('#lang');
    langBox.querySelector('.select-btn').addEventListener('click', function (e) { e.stopPropagation(); langBox.classList.toggle('open'); });
    $$('.select-item', langBox).forEach(function (a) {
      a.addEventListener('click', function () {
        if (a.classList.contains('off')) { toast('This language version is not part of the replica.'); return; }
        langBox.classList.remove('open'); setLang(a.dataset.lang);
      });
    });
    document.addEventListener('click', function () { langBox.classList.remove('open'); });

    /* FIX: replace the demo-only full-screen search overlay with the original inline header search. */
    var pm = $('#popMenu');
    var searchForm = $('#hdrSearch');
    var searchInput = searchForm ? searchForm.querySelector('input[name="keywords"]') : null;
    var searchTap = $('#searchTap');
    function setSearchOpen(open) {
      header.classList.toggle('search-open', open);
      if (searchTap) searchTap.setAttribute('aria-expanded', open ? 'true' : 'false');
      if (open && searchInput) setTimeout(function () { searchInput.focus(); }, 80);
    }
    searchTap.addEventListener('click', function (e) {
      e.stopPropagation();
      setSearchOpen(!header.classList.contains('search-open'));
    });
    document.addEventListener('click', function (e) {
      if (e.target.closest && e.target.closest('#kwAlert')) return;   // FIX v3: keep the search field open behind the dialog
      if (header.classList.contains('search-open') && !searchForm.contains(e.target) && !searchTap.contains(e.target)) {
        setSearchOpen(false);
      }
    });
    /* FIX v3: an empty keyword shows the original "Please enter keywords" dialog instead of
       submitting the form to /searchs/keywords.html?keywords= (an empty result page). */
    var kwAlert = $('#kwAlert');
    function openKwAlert() {
      if (!kwAlert) return;
      kwAlert.classList.add('show');
      kwAlert.setAttribute('aria-hidden', 'false');
      var ok = kwAlert.querySelector('.kw-alert-ok');
      if (ok) setTimeout(function () { ok.focus(); }, 30);
    }
    function closeKwAlert() {
      if (!kwAlert || !kwAlert.classList.contains('show')) return;
      kwAlert.classList.remove('show');
      kwAlert.setAttribute('aria-hidden', 'true');
      if (searchInput) searchInput.focus();
    }
    if (searchForm) {
      searchForm.addEventListener('submit', function (e) {
        if (!searchInput || !searchInput.value.trim()) { e.preventDefault(); openKwAlert(); }
      });
    }
    if (kwAlert) {
      $$('[data-close-kw]', kwAlert).forEach(function (b) { b.addEventListener('click', closeKwAlert); });
      kwAlert.addEventListener('click', function (e) { if (e.target === kwAlert) closeKwAlert(); });
    }

    function toggleMenu(show) { pm.classList.toggle('show', show); pm.setAttribute('aria-hidden', show ? 'false' : 'true'); document.body.style.overflow = show ? 'hidden' : ''; }
    $('#menuBtn').addEventListener('click', function () { toggleMenu(true); });
    $('#menuBtn').addEventListener('keydown', function (e) { if (e.key === 'Enter') toggleMenu(true); });
    $('[data-close-menu]').addEventListener('click', function () { toggleMenu(false); });
    $$('#popMenu a').forEach(function (a) { a.addEventListener('click', function () { toggleMenu(false); }); });
    document.addEventListener('keydown', function (e) {
      if (e.key !== 'Escape') return;
      setSearchOpen(false); closeKwAlert(); toggleMenu(false); closePop(); closeViewer();
    });
    /* FIX: the original site has no "/" search shortcut, so that handler was removed. */
  }

  /* ------------------------------------------------------------ accessibility toolbar */
  function initA11y() {
    var bar = $('#a11yBar'), btn = $('#wzaBtn');
    var st = {}; try { st = JSON.parse(store.get('pm_a11y', '{}')) || {}; } catch (e) {}
    function save() { store.set('pm_a11y', JSON.stringify(st)); }
    function apply() {
      document.documentElement.style.fontSize = st.size ? st.size + '%' : '';
      document.body.style.zoom = st.size ? st.size / 100 : '';
      ['contrast', 'gray', 'cursor', 'links'].forEach(function (k) {
        document.documentElement.classList.toggle('a11y-' + k, !!st[k]);
        var b = $('[data-a11y="' + k + '"]'); if (b) b.classList.toggle('on', !!st[k]);
      });
    }
    var toggle = function () { bar.classList.toggle('show'); };
    btn.addEventListener('click', toggle);
    btn.addEventListener('keydown', function (e) { if (e.key === 'Enter') toggle(); });
    $$('[data-a11y]', bar).forEach(function (b) {
      b.addEventListener('click', function () {
        var a = b.dataset.a11y;
        if (a === 'bigger') st.size = Math.min(150, (st.size || 100) + 10);
        else if (a === 'smaller') st.size = Math.max(90, (st.size || 100) - 10);
        else if (a === 'reset') st = {};
        else if (a === 'close') { bar.classList.remove('show'); return; }
        else if (a === 'read') {
          var txt = String(window.getSelection() || '').trim() || ($('main') ? $('main').innerText.slice(0, 600) : '');
          if (!('speechSynthesis' in window)) { toast('Speech is not supported by this browser.'); return; }
          speechSynthesis.cancel();
          var u = new SpeechSynthesisUtterance(txt); u.lang = lang === 'zh' ? 'zh-CN' : 'en-GB'; speechSynthesis.speak(u);
          toast(t('a11y.read', 'Reading…')); return;
        } else st[a] = !st[a];
        if (st.size === 100) delete st.size;
        save(); apply();
      });
    });
    apply();
  }

  /* ------------------------------------------------------------ cookie bar, floating buttons, share */
  function initMisc() {
    var cb = $('#cookieBar');
    if (!store.get('pm_cookie')) setTimeout(function () { cb.classList.add('show'); }, 600);
    $$('[data-cookie]', cb).forEach(function (b) {
      b.addEventListener('click', function () { store.set('pm_cookie', b.dataset.cookie); cb.classList.remove('show'); });
    });
    var tt = $('#toTop');
    tt.addEventListener('click', function () { window.scrollTo({ top: 0, behavior: 'smooth' }); });
    $('#feedBtn').addEventListener('click', function () { openFeedback({ kind: 'general' }); });
    $('#wechatShare').addEventListener('click', function () {
      var url = location.href;
      (navigator.clipboard ? navigator.clipboard.writeText(url) : Promise.reject()).then(function () {
        toast(t('ft.scan', 'Link copied — paste it in WeChat to share.'));
      }, function () { prompt('Copy this link:', url); });
    });
    $('#weiboShare').addEventListener('click', function () {
      window.open('http://service.weibo.com/share/share.php?url=' + encodeURIComponent(location.href) +
        '&title=' + encodeURIComponent(document.title), '_blank', 'noopener,width=640,height=520');
    });
  }

  /* ------------------------------------------------------------ dialogs */
  var lastFocus;
  function openPop(el) { lastFocus = document.activeElement; el.classList.add('show'); el.setAttribute('aria-hidden', 'false'); document.body.style.overflow = 'hidden'; var f = el.querySelector('select,input:not([type=hidden]),textarea,button'); f && setTimeout(function () { f.focus(); }, 100); }
  function closePop() { $$('.pop-mod.show').forEach(function (el) { el.classList.remove('show'); el.setAttribute('aria-hidden', 'true'); var v = el.querySelector('video'); v && v.pause(); }); document.body.style.overflow = ''; lastFocus && lastFocus.focus && lastFocus.focus(); }
  document.addEventListener('click', function (e) {
    if (e.target.closest('[data-close-pop]') || e.target.classList.contains('pop-mod')) closePop();
  });

  function refreshCaptcha(root) {
    $$('[data-captcha]', root).forEach(function (img) { img.src = '/api/captcha?' + Date.now(); });
    $$('input[name=captcha]', root).forEach(function (i) { i.value = ''; });
  }
  document.addEventListener('click', function (e) {
    var c = e.target.closest('[data-captcha],[data-captcha-refresh]');
    if (c) refreshCaptcha(c.closest('form') || document);
  });

  function showErrors(form, errors) {
    $$('.form-item', form).forEach(function (fi) { fi.classList.remove('err'); var m = $('.msg', fi); if (m) m.textContent = ''; });
    Object.keys(errors || {}).forEach(function (k) {
      var fi = form.querySelector('[data-f="' + k + '"]');
      if (fi) { fi.classList.add('err'); var m = $('.msg', fi); if (m) m.textContent = errors[k]; }
    });
    var first = form.querySelector('.form-item.err input, .form-item.err select, .form-item.err textarea');
    first && first.focus();
  }

  function openFeedback(opts) {
    var pop = $('#popFeedback'), form = $('#fbForm');
    form.reset(); showErrors(form, {});
    var sug = opts.kind !== 'general';
    form.kind.value = sug ? 'suggestion' : 'general';
    form.item_id.value = opts.itemId || '';
    $$('.only-sug', form).forEach(function (el) { el.style.display = sug ? '' : 'none'; });
    $('.h', pop).innerHTML = sug ? t('fb.title', 'Suggestion Feedback') : t('fb.general', 'Feedback');
    refreshCaptcha(form); openPop(pop);
  }
  function initFeedback() {
    var form = $('#fbForm');
    form.addEventListener('submit', function (e) {
      e.preventDefault();
      var data = {}; new FormData(form).forEach(function (v, k) { data[k] = v; });
      data.page = location.pathname;
      /* light client-side checks; the server validates everything again */
      var errs = {};
      if (data.kind === 'suggestion' && !data.part) errs.part = 'Please select which part of the page your feedback relates to.';
      if (data.kind === 'suggestion' && !data.type) errs.type = 'Please select the type of feedback.';
      if ((data.text || '').trim().length < 5) errs.text = 'Please enter your feedback (at least 5 characters).';
      if (data.email && !/^[^@\s]+@[^@\s]+\.[A-Za-z]{2,}$/.test(data.email)) errs.email = 'Please enter a valid email address.';
      if (!/^[A-Za-z0-9]{4}$/.test(data.captcha || '')) errs.captcha = 'Please enter the 4-character code.';
      if (Object.keys(errs).length) return showErrors(form, errs);
      var btn = $('.submit', form); btn.disabled = true;
      api('/api/feedback', { method: 'POST', body: data }).then(function (r) {
        closePop(); toast(r.message || 'Thank you for your feedback!');
      }).catch(function (err) {
        showErrors(form, (err.data && err.data.errors) || {});
        if (!err.data || !err.data.errors) toast(err.message);
        refreshCaptcha(form);
      }).then(function () { btn.disabled = false; });
    });
  }

  /* ------------------------------------------------------------ image viewer (zoom / pan / rotate) */
  var V = { s: 1, x: 0, y: 0, r: 0, w: 0, h: 0 };
  function vApply() {
    var img = $('#viewerImg');
    img.style.transform = 'translate(' + V.x + 'px,' + V.y + 'px) rotate(' + V.r + 'deg) scale(' + V.s + ') translate(-50%,-50%)';
    img.style.transformOrigin = '0 0';
    $('#viewerZoom').textContent = Math.round(V.s * 100) + '%';
  }
  function vFit() {
    var st = $('#viewerStage'), img = $('#viewerImg');
    V.w = img.naturalWidth || 800; V.h = img.naturalHeight || 600;
    img.style.width = V.w + 'px'; img.style.height = V.h + 'px'; img.style.left = '0'; img.style.top = '0';
    V.s = Math.min((st.clientWidth - 80) / V.w, (st.clientHeight - 140) / V.h, 1.5); V.r = 0;
    V.x = st.clientWidth / 2; V.y = st.clientHeight / 2; vApply();
  }
  function vZoom(f, cx, cy) {
    var st = $('#viewerStage');
    cx = cx == null ? st.clientWidth / 2 : cx; cy = cy == null ? st.clientHeight / 2 : cy;
    var ns = Math.max(0.1, Math.min(8, V.s * f)); f = ns / V.s;
    V.x = cx - (cx - V.x) * f; V.y = cy - (cy - V.y) * f; V.s = ns; vApply();
  }
  function openViewer(src, cap) {
    var v = $('#viewer'), img = $('#viewerImg');
    $('#viewerCap').textContent = cap || '';
    v.classList.add('show'); v.setAttribute('aria-hidden', 'false'); document.body.style.overflow = 'hidden';
    img.onload = vFit; img.src = src; if (img.complete && img.naturalWidth) vFit();
  }
  function closeViewer() { var v = $('#viewer'); if (!v.classList.contains('show')) return; v.classList.remove('show'); v.setAttribute('aria-hidden', 'true'); document.body.style.overflow = ''; }
  function initViewer() {
    var st = $('#viewerStage'), drag = null, pinch = null;
    $$('[data-viewer]').forEach(function (b) {
      b.addEventListener('click', function () {
        var a = b.dataset.viewer;
        if (a === 'close') closeViewer(); else if (a === 'in') vZoom(1.25); else if (a === 'out') vZoom(0.8);
        else if (a === 'rotate') { V.r = (V.r + 90) % 360; vApply(); } else if (a === 'fit') { if (Math.abs(V.s - 1) < 0.01) vFit(); else vZoom(1 / V.s); }
      });
    });
    st.addEventListener('wheel', function (e) { e.preventDefault(); var r = st.getBoundingClientRect(); vZoom(e.deltaY < 0 ? 1.12 : 0.89, e.clientX - r.left, e.clientY - r.top); }, { passive: false });
    st.addEventListener('pointerdown', function (e) { drag = { x: e.clientX, y: e.clientY, ox: V.x, oy: V.y }; st.classList.add('drag'); st.setPointerCapture(e.pointerId); });
    st.addEventListener('pointermove', function (e) { if (!drag || pinch) return; V.x = drag.ox + e.clientX - drag.x; V.y = drag.oy + e.clientY - drag.y; vApply(); });
    st.addEventListener('pointerup', function () { drag = null; st.classList.remove('drag'); });
    st.addEventListener('dblclick', function (e) { var r = st.getBoundingClientRect(); vZoom(2, e.clientX - r.left, e.clientY - r.top); });
    st.addEventListener('touchstart', function (e) { if (e.touches.length === 2) { var a = e.touches[0], b = e.touches[1]; pinch = Math.hypot(a.clientX - b.clientX, a.clientY - b.clientY); } }, { passive: true });
    st.addEventListener('touchmove', function (e) { if (pinch && e.touches.length === 2) { var a = e.touches[0], b = e.touches[1], d = Math.hypot(a.clientX - b.clientX, a.clientY - b.clientY); vZoom(d / pinch); pinch = d; } }, { passive: true });
    st.addEventListener('touchend', function () { pinch = null; });
    document.addEventListener('keydown', function (e) {
      if (!$('#viewer').classList.contains('show')) return;
      if (e.key === '+' || e.key === '=') vZoom(1.25); if (e.key === '-') vZoom(0.8);
    });
    window.addEventListener('resize', function () { if ($('#viewer').classList.contains('show')) vFit(); });
  }

  /* ------------------------------------------------------------ slider (used by several pages) */
  /* opts: {track, slides, prev, next, dots, auto, step(i) -> px offset, loop, onChange} */
  function Slider(root, opts) {
    opts = opts || {};
    var track = opts.track || $('.track', root), slides = Array.prototype.slice.call(track.children);
    var n = slides.length, i = 0, timer = null, self = this;
    if (!n) return;
    function offset(k) { return opts.step ? opts.step(k, slides) : -k * root.clientWidth; }
    function go(k, instant) {
      i = opts.loop === false ? Math.max(0, Math.min(n - 1, k)) : (k + n) % n;
      if (instant) track.style.transition = 'none';
      track.style.transform = 'translate3d(' + offset(i) + 'px,0,0)';
      if (instant) { track.offsetHeight; track.style.transition = ''; }
      slides.forEach(function (s, j) { s.classList.toggle('cur', j === i); s.setAttribute('aria-hidden', j === i ? 'false' : 'true'); });
      /* FIX v2: $$ -> all dot buttons; $ returns only the first element. */
      if (opts.dots) $$('button', opts.dots).forEach(function (d, j) { d.classList.toggle('on', j === i); d.classList.toggle('slick-active', j === i); });
      if (opts.prev && opts.loop === false) opts.prev.disabled = i === 0;
      if (opts.next && opts.loop === false) opts.next.disabled = i >= (opts.maxIndex ? opts.maxIndex() : n - 1);
      opts.onChange && opts.onChange(i);
    }
    this.go = go; this.index = function () { return i; };
    if (opts.dots) {
      opts.dots.innerHTML = slides.map(function (_, j) { return '<button type="button" aria-label="Slide ' + (j + 1) + '"></button>'; }).join('');
      $$('button', opts.dots).forEach(function (d, j) { d.addEventListener('click', function () { go(j); restart(); }); });
    }
    opts.prev && opts.prev.addEventListener('click', function () { go(i - 1); restart(); });
    opts.next && opts.next.addEventListener('click', function () { var mx = opts.maxIndex ? opts.maxIndex() : n - 1; go(opts.loop === false ? Math.min(i + 1, mx) : i + 1); restart(); });
    /* swipe */
    var sx = null;
    root.addEventListener('pointerdown', function (e) { if (e.pointerType !== 'mouse') sx = e.clientX; });
    root.addEventListener('pointerup', function (e) { if (sx === null) return; var dx = e.clientX - sx; sx = null; if (Math.abs(dx) > 40) { go(dx < 0 ? i + 1 : i - 1); restart(); } });
    function restart() { if (!opts.auto) return; clearInterval(timer); timer = setInterval(function () { if (!document.hidden) go(i + 1); }, opts.auto); }
    root.addEventListener('mouseenter', function () { clearInterval(timer); });
    root.addEventListener('mouseleave', restart);
    window.addEventListener('resize', function () { go(i, true); });
    go(0, true); restart();
  }

  /* ------------------------------------------------------------ pagination */
  function pagination(el, page, pages, onGo, withJump) {
    if (pages <= 1) { el.innerHTML = ''; return; }
    var nums = [], k;
    var add = function (p) { nums.push(p); };
    if (pages <= 7) for (k = 1; k <= pages; k++) add(k);
    else {
      var s = Math.max(1, Math.min(page - 2, pages - 4)), e2 = Math.min(pages, s + 4);
      if (s > 1) { add(1); if (s > 2) add('…'); }
      for (k = s; k <= e2; k++) add(k);
      if (e2 < pages) { if (e2 < pages - 1) add('…'); add(pages); }
    }
    var h = '<div class="paging-box">';
    h += '<a href="#" class="paging-item paging-arrow' + (page <= 1 ? ' off' : '') + '" data-p="' + (page - 1) + '" aria-label="Previous page"><svg class="icon"><use href="#i-left"/></svg></a>';
    nums.forEach(function (p) {
      h += p === '…' ? '<span class="paging-item paging-dot">…</span>'
        : '<a href="#" class="paging-item paging-link' + (p === page ? ' cur' : '') + '" data-p="' + p + '"' + (p === page ? ' aria-current="page"' : '') + '>' + p + '</a>';
    });
    h += '<a href="#" class="paging-item paging-arrow' + (page >= pages ? ' off' : '') + '" data-p="' + (page + 1) + '" aria-label="Next page"><svg class="icon"><use href="#i-right"/></svg></a>';
    if (withJump) h += '<form class="paging-go"><input type="number" min="1" max="' + pages + '" aria-label="Page number"><button type="submit">GO</button></form>';
    el.innerHTML = h + '</div>';
    $$('[data-p]', el).forEach(function (a) { a.addEventListener('click', function (e) { e.preventDefault(); onGo(+a.dataset.p); }); });
    var f = $('form', el);
    f && f.addEventListener('submit', function (e) {
      e.preventDefault(); var v = parseInt($('input', f).value, 10);
      if (!v) { toast('Please enter the page number'); return; }
      onGo(Math.max(1, Math.min(pages, v)));
    });
  }

  /* defence in depth: article HTML is sanitised on import, and again here with a tag whitelist */
  var OK_TAGS = /^(P|BR|EM|I|STRONG|B|UL|OL|LI|A|IMG|H3|H4|SPAN|SUP|SUB)$/;
  function cleanHtml(html) {
    var doc = new DOMParser().parseFromString('<div>' + (html || '') + '</div>', 'text/html');
    (function walk(node) {
      Array.prototype.slice.call(node.children).forEach(function (el) {
        if (!OK_TAGS.test(el.tagName)) {
          if (/^(SCRIPT|STYLE|IFRAME|OBJECT|EMBED|FORM)$/.test(el.tagName)) { el.remove(); return; }
          walk(el); while (el.firstChild) el.parentNode.insertBefore(el.firstChild, el); el.remove(); return;
        }
        Array.prototype.slice.call(el.attributes).forEach(function (a) {
          var keep = (el.tagName === 'A' && a.name === 'href' && /^(https?:|\/)/.test(a.value)) ||
            (el.tagName === 'IMG' && (a.name === 'alt' || (a.name === 'src' && /^(https?:|\/)/.test(a.value))));
          if (!keep) el.removeAttribute(a.name);
        });
        if (el.tagName === 'A') { el.target = '_blank'; el.rel = 'noopener'; }
        walk(el);
      });
    })(doc.body.firstChild);
    return doc.body.firstChild.innerHTML;
  }
  /* venue: plain text, or the original's link to the hall's panorama (sanitised) */
  function fmtVenue(s) { return /<a\s/i.test(s || '') ? cleanHtml(s) : safeInline(s); }
  function q(name) { return new URLSearchParams(location.search).get(name); }
  function idFromPath() { var m = location.pathname.match(/(\d+)\.html$/); return m ? +m[1] : null; }
  function itemUrl(it) { return '/' + (it.url_prefix || 'collection') + '/' + it.id + '.html'; }

  window.PM = {
    $: $, $$: $$, esc: esc, safeInline: safeInline, api: api, toast: toast, t: t, lang: function () { return lang; },
    lazy: lazy, Slider: Slider, pagination: pagination, openViewer: openViewer, openFeedback: openFeedback,
    openPop: openPop, closePop: closePop, showErrors: showErrors, refreshCaptcha: refreshCaptcha,
    fmtVenue: fmtVenue, cleanHtml: cleanHtml, q: q, idFromPath: idFromPath, itemUrl: itemUrl, applyI18n: applyI18n, store: store
  };

  document.addEventListener('DOMContentLoaded', function () {
    initHeader(); initA11y(); initMisc(); initFeedback(); initViewer();
    applyI18n(); lazy(document);
  });
})();
