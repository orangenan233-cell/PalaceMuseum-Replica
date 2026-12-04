(function () {
  var P = window.PM, $ = P.$, esc = P.esc, item = null;

  function render() {
    var it = item, zh = P.lang() === 'zh';
    document.title = it.title + '_The Palace Museum';
    var cat = zh ? it.category_zh : it.category_en;
    $('#bcCat').textContent = cat; $('#bcCat').href = '/collection_list.html?category=' + it.category;
    var img = $('#mainImg'); img.src = it.image; img.alt = it.title;
    img.onerror = function () { img.style.visibility = 'hidden'; img.parentNode.classList.add('ph-img'); };
    var f = it.fields || {}, extra = '';
    Object.keys(f).forEach(function (k) {
      if (/^(category|period|title)$/i.test(k) || !f[k]) return;
      extra += '<div class="dl"><div class="dt">' + esc(k) + ':</div><div class="dd">' + esc(f[k]) + '</div></div>';
    });
    var desc = it.description_html || '';
    $('#detailBox').innerHTML =
      '<div class="tit fft">' + esc(it.title) + '</div>' +
      '<div class="dl"><div class="dt">' + P.t('cd.category', 'Category:') + '</div><div class="dd"><a href="/collection_list.html?category=' + esc(it.category) + '">' + esc(cat) + '</a></div></div>' +
      (it.period ? '<div class="dl"><div class="dt">' + P.t('cd.period', 'Period:') + '</div><div class="dd"><a href="/collection_list.html?period=' + esc(it.period) + '">' + esc(zh ? it.period_zh : it.period_en) + '</a></div></div>' : '') +
      (it.number ? '<div class="dl"><div class="dt">' + P.t('cd.number', 'Object Number:') + '</div><div class="dd">' + esc(it.number) + '</div></div>' : '') + extra +
      '<div class="desc" id="desc">' + (desc || '<p>' + P.t('cd.noDesc', 'No description is available for this object yet.') + '</p>') + '</div>' +
      '<button type="button" class="btn-pill s1 hide" id="showAll">' + P.t('cd.showAll', 'Show All Details') + '</button>' +
      '<div class="meta-line"><span>' + P.t('cd.source', 'Source: The Palace Museum website') + (it.source_url ? ' · <a href="' + esc(it.source_url) + '" target="_blank" rel="noopener">' + esc(it.source_url.replace(/^https?:\/\//, '')) + '</a>' : '') + '</span>' +
      '<button type="button" class="btn-line" id="sugBtn">' + P.t('cd.feedback', 'Suggest Feedback') + '</button></div>';
    var d = $('#desc'), btn = $('#showAll');
    if (d.scrollHeight > d.clientHeight + 8) {
      d.classList.add('clip'); btn.classList.remove('hide');
      btn.addEventListener('click', function () {
        var open = d.classList.toggle('open');
        btn.textContent = open ? P.t('cd.showLess', 'Show Less') : P.t('cd.showAll', 'Show All Details');
      });
    }
    $('#sugBtn').addEventListener('click', function () { P.openFeedback({ kind: 'suggestion', itemId: it.id }); });

    $('#recList').innerHTML = (it.recommendations || []).map(function (r) {
      return '<a href="' + P.itemUrl(r) + '" class="trans-scale"><div class="pic" style="aspect-ratio:' + (r.thumb_w || 1) + '/' + (r.thumb_h || 1) + '"><img data-src="' + esc(r.thumb) + '" alt=""></div><div class="t">' + esc(r.title) + '</div></a>';
    }).join('');
    P.lazy($('#recList'));
    [['prev', '#navPrev'], ['next', '#navNext']].forEach(function (p) {
      var n = it[p[0]], a = $(p[1]);
      if (n) { a.href = P.itemUrl(n); a.title = n.title; a.classList.remove('hide'); } else a.classList.add('hide');
    });
  }

  document.addEventListener('DOMContentLoaded', function () {
    var id = P.idFromPath();
    P.api('/api/collections/' + id).then(function (it) {
      item = it; render();
    }).catch(function (e) {
      $('#detailBox').innerHTML = '<div class="empty-data">' + esc(e.status === 404 ? 'This object is not in the replica database.' : e.message) +
        '<br><br><a class="btn-pill" href="/collection_list.html">' + P.t('nav.collection', 'Collection') + '</a></div>';
      document.querySelector('.collection_detail1').style.display = 'none';
      document.querySelector('.collection_detail3').style.display = 'none';
    });
    var open = function () { item && P.openViewer(item.image, item.title); };
    $('#fullBtn').addEventListener('click', open);
    $('#mainImg').addEventListener('click', open);
    document.addEventListener('pm:lang', function () { item && render(); });
  });
})();
