/* Explore page: 3-D coverflow of building highlights, centred "peek" carousel of
   craft videos (played in a dialog), topic banner slider. */
(function () {
  var P = window.PM, $ = P.$, $$ = P.$$, esc = P.esc;

  /* Highlight cards follow the original hover interaction: pointing at or focusing
     a side card makes it the active centre card; arrows remain available as well. */
  function coverflow(root) {
    var items = $$('.cf-item', root), cur = Math.floor(items.length / 2);
    function go(k) {
      cur = Math.max(0, Math.min(items.length - 1, k));
      items.forEach(function (el, i) {
        var scale = 1 - Math.abs(i - cur) * .05;
        el.style.transform = 'scale(' + scale + ')';
        el.style.transformOrigin = i < cur ? 'left center' : 'right center';
        el.style.zIndex = i === cur ? 100 : Math.floor(scale * 100);
        el.style.filter = 'none';
        el.style.opacity = 1;
        el.classList.toggle('cur', i === cur);
      });
    }
    items.forEach(function (el, i) {
      el.addEventListener('mouseenter', function () { go(i); });
      el.addEventListener('focus', function () { go(i); });
    });
    $('.prev', root).addEventListener('click', function () { go(cur - 1); });
    $('.next', root).addEventListener('click', function () { go(cur + 1); });
    go(cur);
  }

  function culture(videos) {
    if (!videos || !videos.length) return;
    var root = $('#culture'), track = $('#cultureTrack'), n = videos.length;
    var index = 0, busy = false, finishTimer;
    // Two copies on each side keep neighbouring cards visible at the endpoints.
    var entries = [];
    for (var k = -2; k < n + 2; k++) entries.push((k + n * 2) % n);
    track.innerHTML = entries.map(function (i) {
      var v = videos[i];
      return '<div class="item" data-i="' + i + '"><div class="img"><img src="' + esc(v.poster) + '" alt=""><div class="mask"></div><button type="button" class="bf" aria-label="Play video"></button></div><div class="desc">' + esc(v.title) + '</div></div>';
    }).join('');
    var cards = $$('.item', track);
    function paint(instant) {
      track.style.transition = instant ? 'none' : '';
      var w = cards[0].offsetWidth;
      var gap = parseFloat(getComputedStyle(track).columnGap) || 0;
      track.style.transform = 'translate3d(' + ((root.clientWidth - w) / 2 - (index + 2) * (w + gap)) + 'px,0,0)';
      cards.forEach(function (el, j) {
        el.classList.toggle('cur', j === index + 2);
        var clone = j < 2 || j >= n + 2;
        el.setAttribute('aria-hidden', clone ? 'true' : 'false');
        $('.bf', el).tabIndex = clone ? -1 : 0;
      });
    }
    function finish() {
      clearTimeout(finishTimer);
      if (index < 0 || index >= n) { index = (index + n) % n; paint(true); }
      busy = false;
    }
    function move(d) {
      if (busy || n < 2) return;
      busy = true; index += d; paint(false);
      finishTimer = setTimeout(finish, 750);
    }
    track.addEventListener('transitionend', function (e) {
      if (e.target === track && e.propertyName === 'transform') finish();
    });
    $('.prev', root).addEventListener('click', function () { move(-1); });
    $('.next', root).addEventListener('click', function () { move(1); });
    cards.forEach(function (el) {
      function play() {
        var v = videos[+el.dataset.i];
        if (!v.src) { P.toast('This video is not included in the replica data.'); return; }
        var vid = $('#videoEl');
        vid.poster = v.poster;
        vid.src = /^https?:/.test(v.src) ? v.src : 'https://intl.dpm.org.cn' + v.src;
        $('#videoT').textContent = v.title;
        P.openPop($('#videoPop'));
        vid.play().catch(function () {});
      }
      el.addEventListener('click', play);
    });
    var startX = null;
    root.addEventListener('pointerdown', function (e) { if (e.pointerType !== 'mouse') startX = e.clientX; });
    root.addEventListener('pointerup', function (e) {
      if (startX === null) return;
      var dx = e.clientX - startX; startX = null;
      if (Math.abs(dx) > 40) move(dx < 0 ? 1 : -1);
    });
    window.addEventListener('resize', function () { finish(); paint(true); });
    paint(true);
  }

  document.addEventListener('DOMContentLoaded', function () {
    coverflow($('#coverflow'));
    var ts = $('#topicSlider');
    /* FIX: add the original dot controls and use its 5-second autoplay interval. */
    new P.Slider(ts, { prev: $('.prev', ts), next: $('.next', ts), dots: $('#topicDots'), auto: 5000 });
    P.api('/api/site').then(function (s) { culture(s.videos); });
  });
})();
