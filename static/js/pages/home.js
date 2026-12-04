(function () {
  var P = window.PM, $ = P.$, $$ = P.$$;
  document.addEventListener('DOMContentLoaded', function () {
    new P.Slider($('#heroSlider'), { dots: $('#heroDots'), auto: 5000 });

    var car = $('#woCar');
    new P.Slider(car, {
      track: $('.track', car), prev: $('.prev', car), next: $('.next', car), loop: false,
      step: function (k, slides) { var w = slides[0].offsetWidth + 20; return -k * w; }
    });

    /* opening hours and price depend on the season (Apr–Oct high season) */
    var m = new Date().getMonth() + 1, high = m >= 4 && m <= 10;
    $('#todayHours').textContent = high ? '8:30 - 17:00' : '8:30 - 16:30';
    $('#todayPrice').textContent = 'CNY ' + (high ? 60 : 40);

    /* collection teasers: link to our detail page only if the object is in the database */
    $$('[data-item]').forEach(function (a) {
      P.api('/api/collections/' + a.dataset.item).then(function (it) { a.href = P.itemUrl(it); })
        .catch(function () { a.href = '/collection_list.html'; });
    });
  });
})();
