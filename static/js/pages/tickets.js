/* Demo ticket booking: availability calendar, dynamic visitor rows, live order summary,
   server-side validation (closed days, daily quota, duplicate passports), lookup and cancel. */
(function () {
  var P = window.PM, $ = P.$, $$ = P.$$, esc = P.esc;
  var AV = null, chosen = null, max = 5;
  var TYPES = [['adult', 'Adult'], ['concession', 'Concession'], ['child', 'Child (free)']];

  function renderDays() {
    $('#days').innerHTML = AV.days.map(function (d) {
      var dt = new Date(d.date + 'T00:00:00');
      return '<button type="button" class="day' + (d.closed ? ' closed' : '') + (chosen === d.date ? ' cur' : '') + '" data-d="' + d.date + '"' + (d.closed ? ' disabled' : '') + '>' +
        '<div class="w">' + d.weekday + '</div><div class="dd">' + (dt.getMonth() + 1) + '/' + dt.getDate() + '</div>' +
        '<div class="r">' + (d.closed ? 'Closed' : (d.remaining.toLocaleString() + ' left')) + '</div></button>';
    }).join('');
    $$('#days .day').forEach(function (b) { b.addEventListener('click', function () { chosen = b.dataset.d; renderDays(); summary(); }); });
  }
  function addVisitor(v) {
    var n = $$('#visitors .visitor').length;
    if (n >= max) { P.toast('Up to ' + max + ' visitors per order.'); return; }
    var div = document.createElement('div');
    div.className = 'visitor';
    div.innerHTML = '<div data-f="visitors.' + n + '.name"><input class="f-input" name="vname" placeholder="Full name (as on passport)" value="' + esc(v && v.name || '') + '"><div class="msg"></div></div>' +
      '<div data-f="visitors.' + n + '.passport"><input class="f-input" name="vdoc" placeholder="Passport / ID number"><div class="msg"></div></div>' +
      '<select class="f-select" name="vtype">' + TYPES.map(function (t) { return '<option value="' + t[0] + '">' + t[1] + '</option>'; }).join('') + '</select>' +
      '<button type="button" class="rm" aria-label="Remove visitor">×</button>';
    $('#visitors').appendChild(div);
    $('.rm', div).addEventListener('click', function () { if ($$('#visitors .visitor').length > 1) { div.remove(); renumber(); summary(); } });
    $$('input,select', div).forEach(function (el) { el.addEventListener('input', summary); });
    summary();
  }
  function renumber() {
    $$('#visitors .visitor').forEach(function (row, i) {
      $$('[data-f]', row).forEach(function (el) { el.dataset.f = el.dataset.f.replace(/visitors\.\d+/, 'visitors.' + i); el.classList.add('form-item'); });
    });
  }
  function visitors() {
    return $$('#visitors .visitor').map(function (r) { return { name: r.querySelector('[name=vname]').value, passport: r.querySelector('[name=vdoc]').value, type: r.querySelector('[name=vtype]').value }; });
  }
  function summary() {
    var day = AV && AV.days.filter(function (d) { return d.date === chosen; })[0];
    var vs = visitors(), total = 0, rows = '';
    vs.forEach(function (v, i) {
      var p = day ? day.prices[v.type] : null; total += p || 0;
      rows += '<div class="row"><span>' + (i + 1) + '. ' + esc(v.name || 'Visitor') + ' · ' + v.type + '</span><span>' + (p == null ? '—' : 'CNY ' + p) + '</span></div>';
    });
    $('#sum').innerHTML = '<div class="row"><span>Date</span><span>' + (chosen || '—') + (day ? ' (' + day.season + ' season)' : '') + '</span></div>' + rows +
      '<div class="row tot"><span>Total</span><span>CNY ' + total + '</span></div>';
  }
  function showBooking(b, box) {
    box.innerHTML = '<div class="ticket-ok"><div style="color:#666">' + (b.status === 'paid' ? 'Booking confirmed' : 'Booking cancelled') + '</div>' +
      '<div class="code">' + esc(b.code) + '</div><p style="margin:12px 0">Visit date: <b>' + esc(b.visit_date) + '</b> · ' + b.quantity + ' visitor(s) · Total CNY ' + b.total + ' · Status: <b>' + esc(b.status) + '</b></p>' +
      '<ul style="font-size:14px;color:#555">' + b.visitors.map(function (v) { return '<li>' + esc(v.name) + ' — ' + esc(v.type) + ' — ' + esc(v.passport) + '</li>'; }).join('') + '</ul>' +
      '<p style="font-size:13px;color:#888;margin-top:12px">Please bring the passport / ID used for booking. (Demo — no real ticket is issued.)</p>' +
      (b.status === 'paid' ? '<button type="button" class="btn-line" style="margin-top:14px" data-cancel="' + esc(b.code) + '" data-email="' + esc(b.email) + '">Cancel this booking</button>' : '') + '</div>';
    var c = $('[data-cancel]', box);
    c && c.addEventListener('click', function () {
      if (!confirm('Cancel booking ' + c.dataset.cancel + '?')) return;
      P.api('/api/bookings/' + c.dataset.cancel + '/cancel', { method: 'POST', body: { email: c.dataset.email } })
        .then(function () { P.toast('Booking cancelled.'); return P.api('/api/bookings/' + c.dataset.cancel + '?email=' + encodeURIComponent(c.dataset.email)); })
        .then(function (b2) { showBooking(b2, box); load(); })
        .catch(function (e) { P.toast(e.message); });
    });
  }
  function load() { return P.api('/api/tickets/availability').then(function (a) { AV = a; max = a.max_per_order; renderDays(); summary(); }); }

  document.addEventListener('DOMContentLoaded', function () {
    load().then(function () { var first = AV.days.filter(function (d) { return !d.closed; })[0]; if (first) { chosen = first.date; renderDays(); summary(); } });
    addVisitor(); renumber();
    $('#addV').addEventListener('click', function () { addVisitor(); renumber(); });
    P.refreshCaptcha($('#tkForm'));
    $('#tkForm').addEventListener('submit', function (e) {
      e.preventDefault();
      var f = this, body = { date: chosen, visitors: visitors(), email: f.email.value.trim(), captcha: f.captcha.value.trim() };
      var btn = $('.submit', f); btn.disabled = true;
      P.api('/api/bookings', { method: 'POST', body: body }).then(function (b) {
        f.classList.add('hide'); var done = $('#tkDone'); done.classList.remove('hide'); showBooking(b, done);
        window.scrollTo({ top: 0, behavior: 'smooth' }); load();
      }).catch(function (err) {
        P.showErrors(f, (err.data && err.data.errors) || {});
        P.toast(err.message); P.refreshCaptcha(f);
      }).then(function () { btn.disabled = false; });
    });
    $('#lookForm').addEventListener('submit', function (e) {
      e.preventDefault();
      var code = this.code.value.trim(), email = this.email.value.trim();
      P.api('/api/bookings/' + encodeURIComponent(code) + '?email=' + encodeURIComponent(email))
        .then(function (b) { showBooking(b, $('#lookOut')); })
        .catch(function (err) { $('#lookOut').innerHTML = '<p style="color:#d33">' + esc(err.message) + '</p>'; });
    });
  });
})();
