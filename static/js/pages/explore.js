/* Explore page: 3-D coverflow of building highlights, centred "peek" carousel of
   craft videos (played in a dialog), topic banner slider. */
(function () {
  var P = window.PM, $ = P.$, $$ = P.$$, esc = P.esc;

  /* Highlight cards follow the original hover interaction: pointing at or focusing
     a side card makes it the active centre card; arrows remain available as well. */
  function coverflow(root) {
    var items = $$('.cf-item', root), n = items.length, cur = Math.floor(n / 2);

    function layout() {
      var w = items[0].offsetWidth;
      items.forEach(function (el, i) {
        var d = i - cur;
        if (d > n / 2) d -= n;
        if (d < -n / 2) d += n;
        var a = Math.abs(d);
        var x = d * w * 0.22 + (d === 0 ? 0 : Math.sign(d) * w * 0.12);
        var s = d === 0 ? 1 : (a === 1 ? 0.95 : 0.9);
        el.style.transform = 'translate(-50%,-50%) translateX(' + x + 'px) scale(' + s + ') rotateY(' + (-d * 8) + 'deg)';
        el.style.zIndex = 10 - a;
        el.style.filter = d === 0 ? 'none' : 'brightness(.82)';
        el.style.opacity = a > 2 ? 0 : 1;
        el.classList.toggle('cur', d === 0);
      });
    }

    function go(k) {
      cur = (k + n) % n;
      layout();
    }

    $('.prev', root).addEventListener('click', function () { go(cur - 1); });
    $('.next', root).addEventListener('click', function () { go(cur + 1); });
    items.forEach(function (el, i) {
      el.addEventListener('mouseenter', function () { if (i !== cur) go(i); });
      el.addEventListener('focus', function () { if (i !== cur) go(i); });
    });
    window.addEventListener('resize', layout);
    layout();
  }

  function culture(videos) {
    var track = $('#cultureTrack');
    track.innerHTML = videos.map(function (v, i) {
      return '<div class="item" data-i="' + i + '"><div class="img"><img src="' + esc(v.poster) + '" alt=""><div class="mask"></div><div class="bf" role="button" aria-label="Play video" tabindex="0"></div></div>' +
        '<div class="desc">' + esc(v.title) + '</div></div>';
    }).join('');
    P.lazy(track);
    var root = $('#culture'), slider;
    slider = new P.Slider(root, {
      track: track, prev: $('.prev', root), next: $('.next', root),
      step: function (k, slides) {
        var w = slides[0].offsetWidth, gap = 30;
        return (root.clientWidth - w) / 2 - k * (w + gap);
      }
    });
    $$('.item', track).forEach(function (el) {
      el.addEventListener('click', function () {
        var i = +el.dataset.i;
        if (i !== slider.index()) { slider.go(i); return; }
        var v = videos[i];
        if (!v.src) { P.toast(P.lang() === 'zh' ? '该视频未包含在复刻数据中' : 'This video is not included in the replica data.'); return; }
        var vid = $('#videoEl');
        vid.poster = v.poster;
        vid.src = /^https?:/.test(v.src) ? v.src : 'https://intl.dpm.org.cn' + v.src;   // streamed from the original site
        $('#videoT').textContent = v.title;
        P.openPop($('#videoPop'));
        vid.play().catch(function () {});
      });
    });
  }

  document.addEventListener('DOMContentLoaded', function () {
    coverflow($('#coverflow'));
    var ts = $('#topicSlider');
    /* FIX: add the original dot controls and use its 5-second autoplay interval. */
    new P.Slider(ts, { prev: $('.prev', ts), next: $('.next', ts), dots: $('#topicDots'), auto: 5000 });
    P.api('/api/site').then(function (s) { culture(s.videos); });
  });
})();
