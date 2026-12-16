/* Moonglass launcher bridge: reports the first live reactor frames to native. */
(function () {
  'use strict';
  var done = false, live = 0, start = performance.now();
  function send(method, text) {
    var n = window.CitadelNative;
    if (!n || typeof n[method] !== 'function') return;
    try { n[method](text); } catch (e) {}
  }
  function check() {
    if (done) return;
    var cv = document.getElementById('stage');
    var up = !!(window.stage && cv && cv.width > 1 && cv.height > 1);
    live = up ? live + 1 : 0;
    if (live >= 3) {
      done = true;
      send('ready', 'stage ' + cv.width + 'x' + cv.height +
        ' q=' + (window.__citadelQuality || '?'));
      return;
    }
    if (performance.now() - start > 7000) {
      done = true;
      send('fail', 'no drawable stage after 7 s (stage=' + !!window.stage +
        ' canvas=' + (cv ? cv.width + 'x' + cv.height : 'missing') + ')');
      return;
    }
    requestAnimationFrame(check);
  }
  requestAnimationFrame(check);
})();
