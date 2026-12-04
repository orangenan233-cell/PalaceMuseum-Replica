/* Collection list: highlight strip, multi-select filters, keyword search, grid/list view,
   pagination. All state lives in the URL query string so filters survive reloads and the
   Back button restores the previous result set. */
(function () {
  var P = window.PM, $ = P.$, $$ = P.$$, esc = P.esc;
  var F = null;                       // filter metadata from /api/filters
  var state = { category: [], period: [], color: [], q: '', page: 1, view: 'grid' };
  var PAGESIZE = 12, reqSeq = 0, lastData = null;

  function readUrl() {
    var u = new URLSearchParams(location.search);
    var list = function (k) { return (u.getAll(k).join(',')).split(',').filter(Boolean); };
    state.category = list('category'); state.period = list('period'); state.color = list('color');
    state.q = u.get('q') || ''; state.page = Math.max(1, parseInt(u.get('page'), 10) || 1);
    state.view = u.get('view') === 'list' ? 'list' : (P.store.get('pm_view', 'grid') === 'list' ? 'list' : 'grid');
  }
  function writeUrl(push) {
    var u = new URLSearchParams();
    ['category', 'period', 'color'].forEach(function (k) { if (state[k].length) u.set(k, state[k].join(',')); });
    if (state.q) u.set('q', state.q);
    if (state.page > 1) u.set('page', state.page);
    if (state.view === 'list') u.set('view', 'list');
    var url = location.pathname + (u.toString() ? '?' + u : '');
    history[push ? 'pushState' : 'replaceState'](null, '', url);
  }

  /* ---------------------------------------------------------- highlights */
  function renderHighlights(items) {
    var box = $('#hlStrip');
    box.innerHTML = items.map(function (h, i) {
      return '<div class="hl-item' + (i === 0 ? ' on' : '') + '" tabindex="0" data-i="' + i + '" data-img="' + esc(h.image) + '">' +
        '<img src="' + esc(h.image) + '" alt=""><div class="p">' + P.safeInline(h.title_html) + '</div></div>';
    }).join('');
    $$('.hl-item', box).forEach(function (el, i) {
      var on = function () { $$('.hl-item', box).forEach(function (x) { x.classList.remove('on'); }); el.classList.add('on'); };
      el.addEventListener('mouseenter', on); el.addEventListener('focus', on);
      el.addEventListener('click', function () {
        var h = items[i];
        if (h.item_id) location.href = '/collection/' + h.item_id + '.html';
        else P.openViewer(h.image, el.querySelector('.p').textContent);
      });
    });
    P.lazy(box);
  }

  /* ---------------------------------------------------------- filters */
  function name(o) { return P.lang() === 'zh' ? (o.name_zh || o.name_en) : o.name_en; }
  function renderFilters() {
    var cb = function (kind, o) {
      var checked = state[kind].indexOf(o.slug) >= 0;
      return '<label class="fcheck' + (o.count ? '' : ' zero') + '"><input type="checkbox" data-kind="' + kind + '" value="' + esc(o.slug) + '"' +
        (checked ? ' checked' : '') + '><span class="box"></span><span class="c">' + esc(name(o)) + ' <span class="cnt">(' + o.count + ')</span></span></label>';
    };
    $('#fCategory').innerHTML = F.categories.map(function (o) { return cb('category', o); }).join('');
    $('#fPeriod').innerHTML = F.periods.map(function (o) { return cb('period', o); }).join('');
    $('#fColor').innerHTML = F.colors.map(function (c) {
      return '<button type="button" class="color-dot' + (state.color.indexOf(c.hex) >= 0 ? ' on' : '') + (c.count ? '' : ' zero') +
        '" data-hex="' + c.hex + '" style="background:#' + c.hex + '" title="#' + c.hex + ' (' + c.count + ')" aria-label="Colour #' + c.hex + '" aria-pressed="' +
        (state.color.indexOf(c.hex) >= 0) + '"></button>';
    }).join('');
    $$('input[data-kind]').forEach(function (inp) {
      inp.addEventListener('change', function () {
        var arr = state[inp.dataset.kind], i = arr.indexOf(inp.value);
        if (inp.checked && i < 0) arr.push(inp.value); else if (!inp.checked && i >= 0) arr.splice(i, 1);
        state.page = 1; load(true);
      });
    });
    $$('.color-dot').forEach(function (b) {
      b.addEventListener('click', function () {
        var i = state.color.indexOf(b.dataset.hex);
        if (i < 0) state.color.push(b.dataset.hex); else state.color.splice(i, 1);
        b.classList.toggle('on'); b.setAttribute('aria-pressed', i < 0);
        state.page = 1; load(true);
      });
    });
    updateBadges();
  }
  function updateBadges() {
    ['category', 'period', 'color'].forEach(function (k) {
      var n = $('.fpanel[data-panel="' + k + '"] .n');
      n.textContent = state[k].length; n.classList.toggle('hide', !state[k].length);
    });
  }
  function syncChecks() {
    $$('input[data-kind]').forEach(function (inp) { inp.checked = state[inp.dataset.kind].indexOf(inp.value) >= 0; });
    $$('.color-dot').forEach(function (b) { b.classList.toggle('on', state.color.indexOf(b.dataset.hex) >= 0); });
    $('#clSearch').q.value = state.q;
    $$('.cl-bar .b').forEach(function (b) { b.classList.toggle('on', b.dataset.view === state.view); });
    updateBadges();
  }
  function renderChips() {
    var chips = [];
    var lookup = function (arr, slug) { for (var i = 0; i < arr.length; i++) if (arr[i].slug === slug) return name(arr[i]); return slug; };
    state.category.forEach(function (s) { chips.push(['category', s, lookup(F.categories, s)]); });
    state.period.forEach(function (s) { chips.push(['period', s, lookup(F.periods, s)]); });
    state.color.forEach(function (s) { chips.push(['color', s, '<i style="display:inline-block;width:10px;height:10px;border-radius:50%;background:#' + s + ';border:1px solid #ccc"></i> #' + s]); });
    if (state.q) chips.push(['q', state.q, '“' + esc(state.q) + '”']);
    $('#clChips').innerHTML = chips.map(function (c) {
      return '<span class="chip">' + (c[0] === 'color' || c[0] === 'q' ? c[2] : esc(c[2])) + '<button type="button" data-k="' + c[0] + '" data-v="' + esc(c[1]) + '" aria-label="Remove filter">×</button></span>';
    }).join('');
    $$('#clChips button').forEach(function (b) {
      b.addEventListener('click', function () {
        if (b.dataset.k === 'q') state.q = '';
        else state[b.dataset.k] = state[b.dataset.k].filter(function (x) { return x !== b.dataset.v; });
        state.page = 1; syncChecks(); load(true);
      });
    });
  }

  /* ---------------------------------------------------------- results */
  function render(data) {
    lastData = data;
    var zh = P.lang() === 'zh';
    $('#clCount').textContent = zh ? ('共 ' + data.total + ' ' + P.t('cl.results', '')) : (data.total + (data.total === 1 ? ' object' : ' objects'));
    var box = $('#clResults');
    if (!data.items.length) { box.innerHTML = '<div class="empty-data"><b>0 results</b></div>'; $('#clPaging').innerHTML = ''; return; }
    if (state.view === 'grid') {
      /* masonry: put each card in the currently shortest column (heights estimated from thumbnail ratio) */
      var cols = window.innerWidth <= 768 ? 2 : 3, hs = [], html = [];
      for (var c = 0; c < cols; c++) { hs.push(0); html.push(''); }
      data.items.forEach(function (it) {
        var k = hs.indexOf(Math.min.apply(null, hs));
        var ratio = it.thumb_w && it.thumb_h ? it.thumb_h / it.thumb_w : 1;
        hs[k] += ratio + 0.25;
        html[k] += '<a class="m-item trans-scale" href="' + P.itemUrl(it) + '"><div class="pic" style="aspect-ratio:' + (it.thumb_w || 1) + '/' + (it.thumb_h || 1) + '">' +
          '<img data-src="' + esc(it.thumb) + '" alt="' + esc(it.title) + '" width="' + (it.thumb_w || '') + '" height="' + (it.thumb_h || '') + '"></div>' +
          '<div class="t">' + esc(it.title) + '</div><div class="p">' + esc(zh ? (it.period_zh || '') : (it.period_en || '')) + '</div></a>';
      });
      box.innerHTML = '<div class="masonry">' + html.map(function (h) { return '<div class="col">' + h + '</div>'; }).join('') + '</div>';
    } else {
      box.innerHTML = '<div class="list1">' + data.items.map(function (it) {
        var meta = [it.number, zh ? it.category_zh : it.category_en, zh ? it.period_zh : it.period_en].filter(Boolean).join(' / ');
        return '<a class="row" href="' + P.itemUrl(it) + '"><div class="th" style="background-image:url(\'' + esc(it.thumb) + '\')"></div>' +
          '<div class="desc"><div class="n1">' + esc(it.title) + '</div><div class="n2">' + esc(meta) + '</div></div></a>';
      }).join('') + '</div>';
    }
    P.lazy(box);
    P.pagination($('#clPaging'), data.page, data.pages, function (p) {
      state.page = p; load(true, true);
    }, true);
  }

  function load(push, scroll) {
    writeUrl(push); renderChips(); updateBadges();
    var u = new URLSearchParams();
    ['category', 'period', 'color'].forEach(function (k) { if (state[k].length) u.set(k, state[k].join(',')); });
    if (state.q) u.set('q', state.q);
    u.set('page', state.page); u.set('pagesize', PAGESIZE);
    var seq = ++reqSeq;
    $('#clResults').style.opacity = .5;
    P.api('/api/collections?' + u).then(function (data) {
      if (seq !== reqSeq) return;            // a newer request has been sent meanwhile
      $('#clResults').style.opacity = 1;
      if (data.page !== state.page) { state.page = data.page; writeUrl(false); }
      render(data);
      if (scroll) window.scrollTo({ top: $('#datalist').offsetTop - 90, behavior: 'smooth' });
    }).catch(function (e) {
      if (seq !== reqSeq) return;
      $('#clResults').style.opacity = 1;
      $('#clResults').innerHTML = '<div class="empty-data">' + esc(e.message) + '</div>';
    });
  }

  document.addEventListener('DOMContentLoaded', function () {
    readUrl();
    $$('.fpanel .ph').forEach(function (ph) {
      var t = function () { var p = ph.parentNode; p.classList.toggle('open'); ph.setAttribute('aria-expanded', p.classList.contains('open')); };
      ph.addEventListener('click', t); ph.addEventListener('keydown', function (e) { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); t(); } });
    });
    if (state.period.length) $('.fpanel[data-panel="period"]').classList.add('open');
    if (state.color.length) $('.fpanel[data-panel="color"]').classList.add('open');
    $('#clSearch').addEventListener('submit', function (e) { e.preventDefault(); state.q = this.q.value.trim(); state.page = 1; load(true); });
    var deb; $('#clSearch').q.addEventListener('input', function () {
      var v = this.value.trim(); clearTimeout(deb);
      deb = setTimeout(function () { if (v !== state.q) { state.q = v; state.page = 1; load(false); } }, 350);
    });
    $('#fClear').addEventListener('click', function (e) { e.preventDefault(); state.category = []; state.period = []; state.color = []; state.q = ''; state.page = 1; syncChecks(); load(true); });
    $$('.cl-bar .b').forEach(function (b) {
      b.addEventListener('click', function () {
        state.view = b.dataset.view; P.store.set('pm_view', state.view);
        $$('.cl-bar .b').forEach(function (x) { x.classList.toggle('on', x === b); });
        writeUrl(false); lastData && render(lastData);
      });
    });
    window.addEventListener('popstate', function () { readUrl(); syncChecks(); load(false); });
    var rs; window.addEventListener('resize', function () { clearTimeout(rs); rs = setTimeout(function () { lastData && state.view === 'grid' && render(lastData); }, 200); });
    document.addEventListener('pm:lang', function () { if (F) { renderFilters(); renderChips(); lastData && render(lastData); } });

    P.api('/api/collections/highlights').then(function (d) { renderHighlights(d.items); });
    P.api('/api/filters').then(function (f) { F = f; renderFilters(); syncChecks(); load(false); })
      .catch(function (e) { $('#clResults').innerHTML = '<div class="empty-data">' + esc(e.message) + '</div>'; });
  });
})();
