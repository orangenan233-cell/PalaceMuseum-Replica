/* Visit page: current-season highlight, visitor trails, interactive service map
   (legend -> pins, using the original site's pixel coordinates on a 1027x1602 map). */
(function () {
  var P = window.PM, $ = P.$, $$ = P.$$, esc = P.esc;
  var SM = null, scale = 1, curLegend = null;
  var BASE = '/Public/static/themes/image/wmy/tu.png';

  function name(row) { return P.lang() === 'zh' ? row[4] : row[3]; }

  function renderLegend() {
    $('#legend').innerHTML = SM.legend.map(function (r) {
      return '<div class="legend-item' + (curLegend === r[0] ? ' cur' : '') + '" role="button" tabindex="0" data-id="' + r[0] + '">' +
        '<img src="' + esc(r[2]) + '" alt=""><div class="p">' + esc(name(r)) + '</div></div>';
    }).join('');
    $$('.legend-item').forEach(function (el) {
      var act = function () { showPins(el.dataset.id); };
      el.addEventListener('click', act);
      el.addEventListener('keydown', function (e) { if (e.key === 'Enter') act(); });
    });
    $('#trails').innerHTML = SM.trails.map(function (t, i) {
      return '<div class="trail-item" role="button" tabindex="0" data-i="' + i + '">' + esc(P.lang() === 'zh' ? t[1] : t[0]) + '</div>';
    }).join('');
    $$('.trail-item').forEach(function (el) {
      var act = function () { showTrail(+el.dataset.i); };
      el.addEventListener('click', act);
      el.addEventListener('keydown', function (e) { if (e.key === 'Enter') act(); });
    });
    P.lazy($('#legend'));
  }

  function showPins(id) {
    curLegend = id;
    var row = SM.legend.filter(function (r) { return r[0] === id; })[0];
    $('#mapBase').src = BASE; $('#mapDown').href = BASE;
    $$('.trail-item').forEach(function (t) { t.classList.remove('cur'); });
    $$('.legend-item').forEach(function (l) { l.classList.toggle('cur', l.dataset.id === id); });
    var W = SM.nat[0], H = SM.nat[1];
    $('#pins').innerHTML = (SM.coor[id] || []).map(function (c, k) {
      /* same transform as the original page: pin tip sits on the coordinate */
      var left = (c[0] - 22) * 100 / W, top = (c[1] - 57) * 100 / H;
      return '<div class="pin" style="left:' + left + '%;top:' + top + '%;animation-delay:' + (k * 40) + 'ms"><img src="' + esc(row[1]) + '" alt=""><span>' + esc(name(row)) + '</span></div>';
    }).join('') || '';
    if (!(SM.coor[id] || []).length) P.toast(name(row) + ': ' + (P.lang() === 'zh' ? '暂无标注' : 'no locations marked'));
  }

  function showTrail(i) {
    curLegend = null;
    $$('.legend-item').forEach(function (l) { l.classList.remove('cur'); });
    $$('.trail-item').forEach(function (t, k) { t.classList.toggle('cur', k === i); });
    $('#pins').innerHTML = '';
    $('#mapBase').src = SM.trails[i][2]; $('#mapDown').href = SM.trails[i][2];
    if (window.innerWidth < 1100) $('#map').scrollIntoView({ behavior: 'smooth' });
  }

  function zoom(d) {
    scale = Math.max(1, Math.min(3, scale + d * 0.5));
    var mi = $('#mapIn');
    mi.style.transform = 'scale(' + scale + ')';
    $('.map-vp').style.overflow = scale > 1 ? 'auto' : 'hidden';
    $('.map-vp').style.maxHeight = scale > 1 ? '1353px' : '';
  }

  document.addEventListener('DOMContentLoaded', function () {
    var m = new Date().getMonth() + 1, season = m >= 4 && m <= 10 ? 'high' : 'low';
    $$('tr[data-season="' + season + '"]').forEach(function (tr) { tr.style.color = '#9d0e00'; tr.title = 'Current season'; });
    P.api('/api/site').then(function (s) {
      SM = s.servicemap; renderLegend(); showPins('198');
    });
    $$('.map .zoom button').forEach(function (b) { b.addEventListener('click', function () { zoom(+b.dataset.z); }); });
    $('#planBtn').addEventListener('click', function (e) { e.preventDefault(); showTrail(0); $('#map').scrollIntoView({ behavior: 'smooth', block: 'start' }); });
    document.addEventListener('pm:lang', function () { if (SM) { renderLegend(); if (curLegend) showPins(curLegend); } });
  });
})();
