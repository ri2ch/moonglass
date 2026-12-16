#!/usr/bin/env python3
"""Generate app/src/main/assets/reactor/index.html from the verbatim base.html.

The reactor source is an unmodified third-party HTML file. This script adds the
launcher patches with exact string replacements and refuses to run if the base
file has drifted from the anchors it knows. CI runs it with --check and fails if
the committed output is not byte-identical to a fresh generation.
"""

from pathlib import Path
import hashlib
import sys

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "app" / "src" / "main" / "assets" / "reactor" / "base.html"
OUT = ROOT / "app" / "src" / "main" / "assets" / "reactor" / "index.html"
BOM = b"\xef\xbb\xbf"

# The reactor source is third-party and must stay byte-for-byte unmodified.
BASE_SHA256 = "3597f8828a99a5f2b3283c42c0373163d37c97f274f8e3786c8fb840d008d810"

HEAD_ANCHOR = '<head><meta charset="utf-8">'
HEAD_SCRIPT = r"""<script>
/* Moonglass launcher patch: local three.js, capped frame rate, capped dpr, native telemetry. */
(function () {
  'use strict';
  if (/wipe=1/.test(location.search)) {
    try { localStorage.clear(); sessionStorage.clear(); } catch (e) {}
  }
  var q = 'lite';
  try {
    q = (new URLSearchParams(location.search).get('q') || 'lite').toLowerCase();
  } catch (e) {}
  if (q !== 'balanced' && q !== 'full') q = 'lite';
  var target = q === 'full' ? 60 : q === 'balanced' ? 45 : 30;
  var cap = q === 'lite' ? 1.25 : q === 'balanced' ? 1.5 : 0;
  window.CITADEL_LOCAL = 'three/';
  window.CITADEL_LAUNCHER = true;
  window.__citadelQuality = q;

  function native(method, a, b) {
    var n = window.CitadelNative;
    if (!n || typeof n[method] !== 'function') return;
    try { n[method](a, b); } catch (e) {}
  }
  window.__citadelNative = native;

  if (cap) {
    try {
      var real = window.devicePixelRatio || 1;
      Object.defineProperty(window, 'devicePixelRatio', {
        configurable: true,
        get: function () { return Math.min(real, cap); }
      });
    } catch (e) {
      native('log', 'warn', 'dpr override failed: ' + e);
    }
  }

  var raf = window.requestAnimationFrame ? window.requestAnimationFrame.bind(window) : null;
  var frames = 0, from = performance.now();
  if (raf) {
    var interval = 1000 / target, next = 0, lastFrame = -1;
    window.requestAnimationFrame = function (cb) {
      return raf(function (t) {
        if (t !== lastFrame) {
          if (t + 0.5 < next) { window.requestAnimationFrame(cb); return; }
          lastFrame = t;
          next = t + interval;
          frames++;
        }
        try { cb(t); } catch (e) { native('log', 'error', 'raf: ' + e); throw e; }
      });
    };
  }

  setInterval(function () {
    var now = performance.now(), dt = now - from;
    if (dt <= 0) return;
    if (dt > 5000) { frames = 0; from = now; return; }
    var fps = Math.round(frames * 1000 / dt);
    frames = 0; from = now;
    window.__citadelFps = fps;
    native('fps', fps);
  }, 2000);

  var prevError = window.onerror;
  window.onerror = function (msg, src, line, col, err) {
    native('log', 'error', String(msg) + ' @ ' + (src || '?') + ':' + line + ':' + col +
      (err && err.stack ? '\n' + err.stack : ''));
    if (typeof prevError === 'function') {
      try { return prevError.apply(this, arguments); } catch (e) {}
    }
    return false;
  };
  window.addEventListener('unhandledrejection', function (e) {
    var r = e && e.reason;
    native('log', 'error', 'unhandled rejection: ' + (r && r.stack ? r.stack : String(r)));
  });

  var prevConsoleError = console.error;
  console.error = function () {
    var args = Array.prototype.slice.call(arguments).map(function (v) {
      if (v instanceof Error) return v.stack || String(v);
      if (v && typeof v === 'object') {
        try { return JSON.stringify(v); } catch (e) { return String(v); }
      }
      return String(v);
    });
    native('log', 'console', args.join(' '));
    return prevConsoleError.apply(console, arguments);
  };
})();
</script>"""

HEAD_STYLE = """<style>
html,body{background:#000!important;margin:0!important;overflow:hidden!important}
#cp,#term,#mind,#selfline,#cap6,#v12hud,#gly,#hp,#vox,#pal,#hud,#mp,#dock,#ctl,#map{display:none!important}
html,body,canvas{pointer-events:none!important}
</style>"""

BODY_ANCHOR = "</body>"
BODY_SCRIPT = '<script src="launcher_bridge.js"></script>'


def replace_once(text, needle, replacement, label):
    count = text.count(needle)
    if count != 1:
        raise SystemExit(
            "make_reactor: expected exactly one %s anchor, found %d" % (label, count)
        )
    return text.replace(needle, replacement, 1)


def generate():
    raw = BASE.read_bytes()
    digest = hashlib.sha256(raw).hexdigest()
    if digest != BASE_SHA256:
        raise SystemExit(
            "make_reactor: base.html is not the expected verbatim source "
            "(sha256 %s); do not edit it by hand" % digest
        )
    try:
        text = raw.decode("utf-8-sig")
    except UnicodeDecodeError as exc:
        raise SystemExit("make_reactor: base.html is not valid UTF-8: %s" % exc)

    text = replace_once(text, HEAD_ANCHOR, HEAD_ANCHOR + "\n" + HEAD_SCRIPT, "head")
    text = replace_once(text, "</head>", HEAD_STYLE + "\n</head>", "head close")
    text = replace_once(text, BODY_ANCHOR, BODY_SCRIPT + "\n" + BODY_ANCHOR, "body close")

    if text.count('src="launcher_bridge.js"') != 1:
        raise SystemExit("make_reactor: launcher_bridge.js was not injected exactly once")
    if "window.CITADEL_LOCAL = 'three/'" not in text:
        raise SystemExit("make_reactor: local three.js flag is missing")
    return BOM + text.encode("utf-8")


def main(argv):
    if not BASE.is_file():
        raise SystemExit("make_reactor: missing %s" % BASE)
    data = generate()
    check = "--check" in argv
    if check:
        current = OUT.read_bytes() if OUT.is_file() else b""
        if current != data:
            print(
                "make_reactor: %s is stale; run python tools/make_reactor.py"
                % OUT.relative_to(ROOT),
                file=sys.stderr,
            )
            return 1
        print("make_reactor: index.html is up to date")
        return 0
    OUT.write_bytes(data)
    print("make_reactor: wrote %s (%d bytes)" % (OUT.relative_to(ROOT), len(data)))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
