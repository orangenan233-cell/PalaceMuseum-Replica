(function () {
  var P = window.PM, $ = P.$, esc = P.esc;
  function galleryLink(g) { return g.id ? '/galleries/details/' + g.id + '.html' : 'javascript:;'; }
  document.addEventListener('DOMContentLoaded', function () {
    P.api('/api/news?pagesize=4').then(function (d) {
      $('#woNews').innerHTML = d.items.map(function (n) {
        return '<a href="/news/detail/' + n.id + '.html" class="trans-scale"><div class="img ratio"><img data-src="' + esc(n.image) + '" alt=""></div>' +
          '<div><div class="t clamp-3">' + esc(n.title) + '</div><div class="d">' + esc(n.date) + '</div></div></a>';
      }).join('');
      P.lazy($('#woNews'));
    });
    P.api('/api/exhibitions?status=current&pagesize=10').then(function (d) {
      $('#exTrack').innerHTML = d.items.map(function (e) {
        var url = '/exhibition/details/' + e.id + '.html';
        return '<div class="item"><a class="img ratio trans-scale" href="' + url + '"><img data-src="' + esc(e.image) + '" alt=""></a>' +
          '<div class="t fft"><a href="' + url + '">' + esc(e.title) + '</a></div><div class="s">' + P.fmtVenue(e.venue_html || e.venue) + '</div></div>';
      }).join('');
      P.lazy($('#exTrack'));
      var car = $('#exCar'), n = d.items.length;
      car.classList.toggle('single', n <= 1);
      if (n > 1) {
        new P.Slider(car, {
          track: $('#exTrack'), prev: $('.prev', car), next: $('.next', car), loop: false,
          step: function (k, s) { return -k * (s[0].offsetWidth + 20); }
        });
      }
    });
    P.api('/api/site').then(function (s) {
      $('#halls').innerHTML = s.halls.map(function (h) {
        return '<a href="/hallsinfo/' + h.id + '.html" class="trans-scale"><img data-src="' + esc(h.image) + '" alt=""><div class="h">' + P.safeInline(h.title.replace(/\((\w[\w ]*)\)/, '(<i>$1</i>)')) + '</div></a>';
      }).join('');
      $('#galleries').innerHTML = s.galleries.map(function (g) {
        return '<a href="' + galleryLink(g) + '" class="trans-scale"' + (g.id ? '' : ' aria-disabled="true"') + '><div class="img ratio"><img data-src="' + esc(g.image) + '" alt=""></div><div class="t">' + esc(g.title) + '</div></a>';
      }).join('');
      P.lazy(document);
    });
  });
})();
