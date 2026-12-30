var W = window.wrappedJSObject;
var isTop = window === window.top;
var GUARD_HOSTS = ["challenges.cloudflare.com", "hcaptcha.com", "recaptcha.net", "arkoselabs.com", "funcaptcha.com", "arkoselabs.cn", "geetest.com"];
var GUARD_PATHS = ["/recaptcha/", "/cdn-cgi/challenge-platform/", "/turnstile/"];
var guarded = isGuardedFrame();
var seq = 0;
var port = null;
var takeover = null;

function isGuardedFrame() {
  var host = "", path = "";
  try {
    var origin = window.origin;
    if (origin && origin !== "null") host = new URL(origin).hostname.toLowerCase();
  } catch (e) {}
  try {
    if (!host) host = String(location.hostname || "").toLowerCase();
    path = String(location.pathname || "").toLowerCase();
  } catch (e) {}
  for (var i = 0; i < GUARD_HOSTS.length; i++) {
    var h = GUARD_HOSTS[i];
    if (host === h || host.endsWith("." + h)) return true;
  }
  if (isTop) return false;
  for (var j = 0; j < GUARD_PATHS.length; j++) {
    if (path.indexOf(GUARD_PATHS[j]) !== -1) return true;
  }
  return false;
}

function post(msg) {
  try { return browser.runtime.sendNativeMessage("clint", msg); } catch (e) { return Promise.reject(e); }
}

function ser(v) {
  try {
    var s = JSON.stringify(v);
    return s === undefined ? "null" : s;
  } catch (e) { return "null"; }
}

function injectElement(code) {
  var run = function () {
    var s = document.createElement("script");
    s.textContent = code;
    (document.head || document.documentElement).appendChild(s);
    s.remove();
  };
  if (document.documentElement) { run(); return; }
  var mo = new MutationObserver(function () {
    if (document.documentElement) { mo.disconnect(); run(); }
  });
  mo.observe(document, { childList: true });
}

function pageEval(code) {
  if (guarded) return { ok: false };
  try {
    return { ok: true, v: W.eval(code) };
  } catch (e) {
    var msg = String(e && e.message ? e.message : e);
    if (/CSP|unsafe-eval|call to eval|EvalError|blocked/i.test(msg)) {
      try { injectElement(code); } catch (e2) {}
    }
    return { ok: false };
  }
}

function toArgs(list) {
  var out = [];
  for (var i = 0; i < list.length; i++) {
    var a = list[i];
    out.push(a !== null && typeof a === "object" ? String(a) : (a === undefined ? null : a));
  }
  return out;
}

function invoke(iface, method, args) {
  post({ k: "call", i: iface, m: method, a: toArgs(args) });
}

function exposeObject(name, obj) {
  try {
    Object.defineProperty(W, name, { value: obj, writable: true, configurable: true, enumerable: false });
  } catch (e) {
    W[name] = obj;
  }
}

function exposeInterface(spec) {
  var obj = new W.Object();
  spec.m.forEach(function (name) {
    exportFunction(function () {
      return invoke(spec.n, name, Array.prototype.slice.call(arguments));
    }, obj, { defineAs: name });
  });
  exposeObject(spec.n, obj);
}

function isDataSaverExcepted(host) {
  var h = String(host || "");
  for (var i = 0; i < CFG.dsx.length; i++) {
    var d = CFG.dsx[i];
    if (h === d || h.endsWith("." + d)) return true;
  }
  return false;
}

function exposeDataSaver() {
  var obj = new W.Object();
  exportFunction(isDataSaverExcepted, obj, { defineAs: "isExcepted" });
  exposeObject("ClintDataSaverBridge", obj);
}

function shadowOf(el) {
  try { return el.openOrClosedShadowRoot || el.shadowRoot || null; } catch (e) { return null; }
}

function collectVideos(root, out) {
  if (!root || !root.querySelectorAll) return out;
  if (root.tagName === "VIDEO") out.push(root);
  var videos = root.querySelectorAll("video");
  for (var i = 0; i < videos.length; i++) out.push(videos[i]);
  var own = shadowOf(root);
  if (own) collectVideos(own, out);
  var all = root.querySelectorAll("*");
  for (var j = 0; j < all.length; j++) {
    var sr = shadowOf(all[j]);
    if (sr) collectVideos(sr, out);
  }
  return out;
}

function fullscreenTarget() {
  var el = document.fullscreenElement || document.mozFullScreenElement || null;
  while (el) {
    var sr = shadowOf(el);
    if (!sr || !sr.fullscreenElement) break;
    el = sr.fullscreenElement;
  }
  return el;
}

function visibleArea(v) {
  var r = v.getBoundingClientRect();
  var w = Math.min(r.right, window.innerWidth) - Math.max(r.left, 0);
  var h = Math.min(r.bottom, window.innerHeight) - Math.max(r.top, 0);
  return w > 0 && h > 0 ? w * h : 0;
}

function pickVideo(list) {
  var best = null, bestScore = -1, bestArea = -1;
  for (var i = 0; i < list.length; i++) {
    var v = list[i], a = visibleArea(v), s = 0;
    if (v.videoWidth > 0 && v.videoHeight > 0) s += 8;
    if (!v.paused && !v.ended) s += 4;
    if (a > 0) s += 2;
    if (s > bestScore || (s === bestScore && a > bestArea)) { best = v; bestScore = s; bestArea = a; }
  }
  return best;
}

function videoSize() {
  var fs = fullscreenTarget();
  if (!fs || fs.tagName === "IFRAME" || fs.tagName === "FRAME") return null;
  var v = pickVideo(collectVideos(fs, []));
  if (!v) return "none";
  return v.videoWidth > 0 && v.videoHeight > 0 ? v.videoWidth + "," + v.videoHeight : "0,0";
}

var findRanges = [];

function findCompile(q, regex, matchCase, wholeWord) {
  var src = regex ? q : q.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  if (wholeWord && !regex) src = "(?<![\\p{L}\\p{N}_])" + src + "(?![\\p{L}\\p{N}_])";
  return new RegExp(src, (matchCase ? "g" : "gi") + (regex ? "" : "u"));
}

function findVisible(el) {
  try {
    return el.checkVisibility ? el.checkVisibility({ checkVisibilityCSS: true }) : el.offsetParent !== null;
  } catch (e) { return true; }
}

function findScan(m) {
  findRanges = [];
  var out = { n: 0, y: [], items: [], err: false };
  var q = String(m.q || "");
  if (!q || !document.body) return out;
  var re;
  try { re = findCompile(q, !!m.regex, !!m.mc, !!m.ww); } catch (e) { out.err = true; return out; }
  var maxY = m.maxY || 1000, maxItems = m.maxItems || 200, cap = 5000;
  var height = Math.max(document.documentElement.scrollHeight, 1);
  var top = window.scrollY || 0;
  var visibility = new Map();
  var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, {
    acceptNode: function (n) {
      var p = n.parentElement;
      if (!p || !/\S/.test(n.nodeValue)) return NodeFilter.FILTER_REJECT;
      var tag = p.tagName;
      if (tag === "SCRIPT" || tag === "STYLE" || tag === "NOSCRIPT" || tag === "TEXTAREA" || tag === "TEMPLATE") return NodeFilter.FILTER_REJECT;
      var v = visibility.get(p);
      if (v === undefined) { v = findVisible(p); visibility.set(p, v); }
      return v ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT;
    }
  });
  var node;
  while (out.n < cap && (node = walker.nextNode())) {
    var text = node.nodeValue, mt;
    re.lastIndex = 0;
    while (out.n < cap && (mt = re.exec(text)) !== null) {
      if (mt[0].length === 0) { re.lastIndex++; continue; }
      var idx = out.n++;
      var range = document.createRange();
      range.setStart(node, mt.index);
      range.setEnd(node, mt.index + mt[0].length);
      findRanges.push(range);
      if (idx < maxY) out.y.push(Math.min(1, Math.max(0, (range.getBoundingClientRect().top + top) / height)));
      if (idx < maxItems) {
        var s = Math.max(0, mt.index - 40), e = mt.index + mt[0].length;
        out.items.push({
          b: (s > 0 ? "…" : "") + text.slice(s, mt.index).replace(/\s+/g, " "),
          m: mt[0].replace(/\s+/g, " "),
          a: text.slice(e, e + 60).replace(/\s+/g, " ") + (e + 60 < text.length ? "…" : "")
        });
      }
    }
  }
  return out;
}

function findGo(i) {
  var r = findRanges[i];
  if (!r) return false;
  try {
    var sel = window.getSelection();
    sel.removeAllRanges();
    sel.addRange(r);
    var el = r.startContainer.parentElement;
    if (el) el.scrollIntoView({ block: "center", inline: "nearest" });
    return true;
  } catch (e) { return false; }
}

var lastLink = { t: "", h: "", a: null };

function cleanText(v) {
  return String(v || "").trim().replace(/\s+/g, " ").substring(0, 200);
}

function urlLike(x) {
  return /^(https?:\/\/|www\.)/i.test(x) || x.indexOf("\u203a") >= 0;
}

function bestText(list) {
  var best = "";
  for (var i = 0; i < list.length; i++) {
    var x = list[i];
    if (!x) continue;
    if (!best || (urlLike(best) && !urlLike(x)) || (urlLike(best) === urlLike(x) && x.length > best.length)) best = x;
  }
  return best;
}

function pickFrom(a, sel) {
  try {
    var nodes = a.querySelectorAll(sel);
    var texts = [];
    for (var i = 0; i < nodes.length; i++) texts.push(cleanText(nodes[i].innerText || nodes[i].textContent));
    var t = bestText(texts);
    return t && !urlLike(t) ? t : "";
  } catch (e) { return ""; }
}

function linkLabel(a) {
  var t = pickFrom(a, "h1, h2, h3, h4, h5, h6, [role='heading']");
  if (!t) t = pickFrom(a, "[class*='title' i]");
  if (!t) t = cleanText(a.getAttribute("aria-label") || a.getAttribute("title"));
  if (!t) t = bestText(String(a.innerText || a.textContent || "").split("\n").map(cleanText));
  return t;
}

function trackLink(e) {
  try {
    var el = e.target;
    while (el && el.nodeType !== 1) el = el.parentNode;
    var a = el && el.closest ? el.closest("a[href], area[href]") : null;
    if (!a) return;
    if (e.type !== "touchstart" && lastLink.a === a) return;
    lastLink = { t: linkLabel(a), h: a.href || "", a: a };
  } catch (err) {}
}

try {
  document.addEventListener("touchstart", trackLink, { capture: true, passive: true });
  document.addEventListener("mousedown", trackLink, true);
  document.addEventListener("contextmenu", trackLink, true);
} catch (e) {}

var CFX_OVERLAY = "__clint_cfx";
var CFX_FILTERS = { grayscale: "grayscale(1)", sepia: "sepia(1)", black_white: "grayscale(1) contrast(300%)" };
var CFX_LAYERS = {
  grayscale: [["color", "rgb(128,128,128)"]],
  sepia: [["color", "rgb(172,153,120)"]],
  black_white: [
    ["color", "rgb(128,128,128)"],
    ["color-burn", "rgb(170,170,170)"],
    ["color-dodge", "rgb(128,128,128)"]
  ]
};
var cfxCfg = null;
var cfxKey = "";
var cfxApplied = "";
var cfxFor = "";
var cfxObserver = null;
var cfxRoot = null;
var CFX_MEDIA = "img, video, canvas, input[type=image]";
var CFX_MAX_HOLES = 300;
var cfxFrame = 0;
var cfxMeasure = true;
var cfxSize = null;
var cfxTracking = false;
var cfxContent = null;
var cfxSizer = null;

function cfxChannel(v) {
  var n = Number(v);
  if (!(n >= 0)) n = 0;
  if (n > 1) n = 1;
  return Math.round(n * 255);
}

function cfxLayerSpecs(cfg) {
  if (cfg.m === "monochrome") {
    var t = cfg.t || [0.5, 0.5, 0.5];
    return [["color", "rgb(" + cfxChannel(t[0]) + "," + cfxChannel(t[1]) + "," + cfxChannel(t[2]) + ")"]];
  }
  return CFX_LAYERS[cfg.m] || [];
}

function cfxBuildOverlay(cfg, spec, index) {
  var el = document.createElement("div");
  el.setAttribute("id", CFX_OVERLAY + index);
  el.setAttribute("aria-hidden", "true");
  el.setAttribute("data-cfx", "1");
  el.setAttribute("data-k", cfxKey);
  var props = [
    ["top", "0"], ["left", "0"], ["margin", "0"], ["padding", "0"], ["border", "0"],
    ["z-index", "2147483647"], ["pointer-events", "none"], ["display", "block"], ["opacity", "1"],
    ["background", spec[1]], ["mix-blend-mode", spec[0]]
  ];
  if (cfg.i) {
    props.push(["position", "absolute"], ["width", "0"], ["height", "0"]);
  } else {
    props.push(["position", "fixed"], ["inset", "0"], ["right", "0"], ["bottom", "0"], ["width", "auto"], ["height", "auto"]);
  }
  props.forEach(function (p) { el.style.setProperty(p[0], p[1], "important"); });
  return el;
}

function cfxOverlays() {
  return Array.prototype.slice.call(document.querySelectorAll("[data-cfx]"));
}

function cfxShown(n, r, vw, vh) {
  var s = getComputedStyle(n);
  if (s.visibility === "hidden" || s.opacity === "0") return false;
  var cx = r.left + r.width / 2;
  var cy = r.top + r.height / 2;
  if (cx < 0 || cy < 0 || cx >= vw || cy >= vh) return true;
  var top = document.elementFromPoint(cx, cy);
  return !top || top === n || n.contains(top);
}

function cfxLayout(measure) {
  var els = cfxOverlays();
  var root = document.documentElement;
  if (!els.length || !root || !cfxCfg || !cfxCfg.i) return;
  var vw = window.innerWidth;
  var vh = window.innerHeight;
  if (measure || !cfxSize) {
    els.forEach(function (el) { el.style.setProperty("display", "none", "important"); });
    var body = document.body;
    cfxSize = {
      w: Math.max(root.scrollWidth, body ? body.scrollWidth : 0, vw),
      h: Math.max(root.scrollHeight, body ? body.scrollHeight : 0, vh)
    };
    els.forEach(function (el) {
      el.style.setProperty("display", "block", "important");
      el.style.setProperty("width", cfxSize.w + "px", "important");
      el.style.setProperty("height", cfxSize.h + "px", "important");
    });
  }
  var w = cfxSize.w;
  var h = cfxSize.h;
  var sx = window.pageXOffset;
  var sy = window.pageYOffset;
  var list = document.querySelectorAll(CFX_MEDIA);
  var holes = [];
  for (var i = 0; i < list.length && holes.length < CFX_MAX_HOLES; i++) {
    var n = list[i];
    var r = n.getBoundingClientRect();
    if (r.width < 2 || r.height < 2) continue;
    if (r.bottom < -vh || r.top > vh * 2 || r.right < -vw || r.left > vw * 2) continue;
    var x1 = Math.max(0, Math.round(r.left + sx));
    var y1 = Math.max(0, Math.round(r.top + sy));
    var x2 = Math.min(w, Math.round(r.right + sx));
    var y2 = Math.min(h, Math.round(r.bottom + sy));
    if (x2 <= x1 || y2 <= y1) continue;
    var covered = false;
    for (var j = 0; j < holes.length; j++) {
      var o = holes[j];
      if (x1 >= o[0] && y1 >= o[1] && x2 <= o[2] && y2 <= o[3]) {
        covered = true;
        break;
      }
    }
    if (covered || !cfxShown(n, r, vw, vh)) continue;
    holes.push([x1, y1, x2, y2]);
  }
  var path = "M0 0H" + w + "V" + h + "H0Z";
  holes.forEach(function (o) {
    path += "M" + o[0] + " " + o[1] + "H" + o[2] + "V" + o[3] + "H" + o[0] + "Z";
  });
  var clip = 'path(evenodd, "' + path + '")';
  els.forEach(function (el) { el.style.setProperty("clip-path", clip, "important"); });
}

function cfxSchedule(measure) {
  if (measure) cfxMeasure = true;
  if (cfxFrame) return;
  cfxFrame = requestAnimationFrame(function () {
    cfxFrame = 0;
    var m = cfxMeasure;
    cfxMeasure = false;
    try { cfxLayout(m); } catch (e) {}
  });
}

function cfxOnScroll() { cfxSchedule(false); }

function cfxOnChange() { cfxSchedule(true); }

function cfxTrack(root) {
  if (cfxTracking) return;
  cfxTracking = true;
  window.addEventListener("scroll", cfxOnScroll, { capture: true, passive: true });
  window.addEventListener("resize", cfxOnChange, true);
  window.addEventListener("load", cfxOnChange, true);
  if (window.MutationObserver) {
    cfxContent = new MutationObserver(cfxOnChange);
    cfxContent.observe(root, { childList: true, subtree: true });
  }
  if (window.ResizeObserver) {
    cfxSizer = new ResizeObserver(cfxOnChange);
    cfxSizer.observe(root);
  }
}

function cfxUntrack() {
  if (!cfxTracking) return;
  cfxTracking = false;
  window.removeEventListener("scroll", cfxOnScroll, true);
  window.removeEventListener("resize", cfxOnChange, true);
  window.removeEventListener("load", cfxOnChange, true);
  if (cfxContent) {
    cfxContent.disconnect();
    cfxContent = null;
  }
  if (cfxSizer) {
    cfxSizer.disconnect();
    cfxSizer = null;
  }
  if (cfxFrame) {
    cancelAnimationFrame(cfxFrame);
    cfxFrame = 0;
  }
  cfxSize = null;
  cfxMeasure = true;
}

function cfxRemoveOverlay() {
  cfxOverlays().forEach(function (el) { el.remove(); });
}

function cfxClearFilter(root) {
  if (root && cfxApplied && root.style.getPropertyValue("filter") === cfxApplied) root.style.removeProperty("filter");
  cfxApplied = "";
  cfxFor = "";
}

function cfxEnsure() {
  var root = document.documentElement;
  if (!root || !cfxCfg) return;
  if (root !== cfxRoot && cfxObserver) {
    cfxRoot = root;
    cfxObserver.observe(root, { attributes: true, attributeFilter: ["style"], childList: true });
  }
  if (cfxCfg.m === "monochrome" || cfxCfg.i) {
    cfxClearFilter(root);
    var specs = cfxLayerSpecs(cfxCfg);
    var els = cfxOverlays();
    var valid = els.length === specs.length && els.every(function (el) { return el.getAttribute("data-k") === cfxKey; });
    if (!valid) {
      cfxRemoveOverlay();
      els = specs.map(function (spec, index) { return cfxBuildOverlay(cfxCfg, spec, index); });
    }
    els.forEach(function (el) {
      if (el.parentNode !== root) root.appendChild(el);
    });
    if (cfxCfg.i) {
      cfxTrack(root);
      cfxSchedule(true);
    } else {
      cfxUntrack();
    }
    return;
  }
  cfxUntrack();
  cfxRemoveOverlay();
  var value = CFX_FILTERS[cfxCfg.m];
  if (!value) return;
  if (cfxFor === value && cfxApplied && root.style.getPropertyValue("filter") === cfxApplied && root.style.getPropertyPriority("filter") === "important") return;
  root.style.setProperty("filter", value, "important");
  cfxApplied = root.style.getPropertyValue("filter");
  cfxFor = value;
}

function cfxClear() {
  if (cfxObserver) {
    cfxObserver.disconnect();
    cfxObserver = null;
  }
  cfxRoot = null;
  cfxUntrack();
  cfxRemoveOverlay();
  cfxClearFilter(document.documentElement);
}

function cfxWatch() {
  if (cfxObserver) return;
  cfxObserver = new MutationObserver(function () { cfxEnsure(); });
  cfxObserver.observe(document, { childList: true });
  cfxRoot = null;
  document.addEventListener("DOMContentLoaded", function () { if (cfxCfg) cfxEnsure(); });
}

function cfxSet(cfg) {
  if (!isTop) return;
  if (!cfg || !cfg.m) {
    cfxCfg = null;
    cfxKey = "";
    cfxClear();
    return;
  }
  var key = cfg.m + ":" + (cfg.t || []).join(",") + ":" + (cfg.i ? 1 : 0);
  if (cfxCfg && key === cfxKey) return;
  cfxCfg = cfg;
  cfxKey = key;
  cfxFor = "";
  cfxWatch();
  cfxEnsure();
}

function grabCollect(doc, out, seen, depth) {
  var base = doc.baseURI;
  function add(raw, kind) {
    if (!raw || out.length >= 6000) return;
    var href;
    try { href = new URL(String(raw).trim(), base).href; } catch (e) { return; }
    if (href.indexOf("http") !== 0) return;
    var hash = href.indexOf("#");
    if (hash > -1) href = href.slice(0, hash);
    var key = kind + "|" + href;
    if (seen[key]) return;
    seen[key] = 1;
    out.push([href, kind]);
  }
  function addSet(set) {
    if (!set || set.indexOf("data:") === 0) return;
    set.split(/,\s+/).forEach(function (part) { add(part.trim().split(/\s+/)[0], "img"); });
  }
  var nodes = doc.querySelectorAll("a[href],area[href],img,video,audio,source,track,iframe,frame,embed,object,link[href],meta[content],[style*='url(']");
  for (var i = 0; i < nodes.length; i++) {
    var el = nodes[i];
    var tag = el.tagName.toLowerCase();
    if (tag === "a" || tag === "area") {
      add(el.getAttribute("href"), "a");
    } else if (tag === "img") {
      add(el.currentSrc || el.getAttribute("src"), "img");
      ["data-src", "data-original", "data-lazy-src"].forEach(function (n) { add(el.getAttribute(n), "img"); });
      addSet(el.getAttribute("srcset"));
      addSet(el.getAttribute("data-srcset"));
    } else if (tag === "video") {
      add(el.currentSrc || el.getAttribute("src"), "video");
      add(el.getAttribute("poster"), "img");
    } else if (tag === "audio") {
      add(el.currentSrc || el.getAttribute("src"), "audio");
    } else if (tag === "source") {
      var type = (el.getAttribute("type") || "").toLowerCase();
      var parent = el.parentElement ? el.parentElement.tagName.toLowerCase() : "";
      var kind = "media";
      if (type.indexOf("video/") === 0 || parent === "video") kind = "video";
      else if (type.indexOf("audio/") === 0 || parent === "audio") kind = "audio";
      else if (type.indexOf("image/") === 0 || parent === "picture") kind = "img";
      add(el.getAttribute("src"), kind);
      addSet(el.getAttribute("srcset"));
    } else if (tag === "track") {
      add(el.getAttribute("src"), "track");
    } else if (tag === "iframe" || tag === "frame") {
      add(el.getAttribute("src"), "frame");
      if (depth < 1) {
        try { if (el.contentDocument) grabCollect(el.contentDocument, out, seen, depth + 1); } catch (e) {}
      }
    } else if (tag === "embed") {
      add(el.getAttribute("src"), "media");
    } else if (tag === "object") {
      add(el.getAttribute("data"), "media");
    } else if (tag === "link") {
      var rel = (el.getAttribute("rel") || "").toLowerCase();
      if (/icon|image_src/.test(rel)) add(el.getAttribute("href"), "img");
    } else if (tag === "meta") {
      var key = (el.getAttribute("property") || el.getAttribute("name") || "").toLowerCase();
      var content = el.getAttribute("content");
      if (/^(og:image|twitter:image)/.test(key)) add(content, "img");
      else if (/^(og:video|twitter:player:stream)/.test(key)) add(content, "video");
      else if (/^og:audio/.test(key)) add(content, "audio");
    }
    var style = el.getAttribute("style");
    if (style && style.indexOf("url(") > -1) {
      var re = /url\(\s*['"]?([^'")]+)['"]?\s*\)/g;
      var found;
      while ((found = re.exec(style))) add(found[1], "img");
    }
  }
}

function onNative(m) {
  if (!m) return;
  if (m.k === "linkText") {
    var cur = "";
    try { cur = lastLink.a ? lastLink.a.href || "" : ""; } catch (e) {}
    if (m.id) post({ k: "evalRes", id: m.id, v: ser({ t: lastLink.t, h: lastLink.h, c: cur }) });
    return;
  }
  if (m.k === "find") {
    var fo = { n: 0, y: [], items: [], err: true };
    try { fo = findScan(m); } catch (e) {}
    if (m.id) post({ k: "evalRes", id: m.id, v: JSON.stringify(fo) });
    return;
  }
  if (m.k === "findGo") {
    var ok = false;
    try { ok = findGo(m.i); } catch (e) {}
    if (m.id) post({ k: "evalRes", id: m.id, v: ok ? "1" : "0" });
    return;
  }
  if (m.k === "findClear") {
    findRanges = [];
    try { window.getSelection().removeAllRanges(); } catch (e) {}
    return;
  }
  if (m.k === "videoSize") {
    var vs = null;
    try { vs = videoSize(); } catch (e) {}
    if (m.id && vs) post({ k: "evalRes", id: m.id, v: ser(vs) });
    return;
  }
  if (m.k === "mediaScan") {
    try { mediaScan(m); } catch (e) {}
    return;
  }
  if (m.k === "reader") {
    var rout = "null";
    try {
      var art = new Readability(document.cloneNode(true)).parse();
      if (art && art.content) {
        rout = JSON.stringify({ title: art.title || document.title || "", content: art.content });
      }
    } catch (e) {}
    if (m.id) post({ k: "evalRes", id: m.id, v: rout });
    return;
  }
  if (m.k === "grab") {
    var gout = "null";
    try {
      var items = [];
      grabCollect(document, items, {}, 0);
      gout = JSON.stringify({ u: location.href, t: document.title || "", l: items });
    } catch (e) {}
    if (m.id) post({ k: "evalRes", id: m.id, v: gout });
    return;
  }
  if (m.k === "source") {
    var sout = "null";
    try {
      var doctype = document.doctype ? new XMLSerializer().serializeToString(document.doctype) + "\n" : "";
      sout = JSON.stringify(doctype + document.documentElement.outerHTML);
    } catch (e) {}
    if (m.id) post({ k: "evalRes", id: m.id, v: sout });
    return;
  }
  if (m.k === "snapshot") {
    var send = function (html) { if (m.id) post({ k: "evalRes", id: m.id, v: html }); };
    try { clintPageSnapshot().then(send, function () { send(""); }); } catch (e) { send(""); }
    return;
  }
  if (m.k === "storage") {
    var tout = "null";
    try { tout = JSON.stringify(JSON.stringify(clintDevToolsStorage(JSON.parse(m.req)))); } catch (e) {}
    if (m.id) post({ k: "evalRes", id: m.id, v: tout });
    return;
  }
  if (m.k === "dom") {
    var dout = "null";
    try { dout = JSON.stringify(JSON.stringify(clintDevToolsDom(JSON.parse(m.req)))); } catch (e) {}
    if (m.id) post({ k: "evalRes", id: m.id, v: dout });
    return;
  }
  if (m.k === "cfx") {
    try { cfxSet(m.cfx); } catch (e) {}
    return;
  }
  if (m.k === "video") {
    if (takeover) takeover[m.f](m.a, m.x);
    return;
  }
  if (m.k === "eval") {
    var out = "null";
    var r = pageEval(m.code);
    if (r.ok) out = ser(r.v);
    if (m.id) post({ k: "evalRes", id: m.id, v: out });
  }
}

try {
  if (!guarded) {
    CFG.ifaces.forEach(exposeInterface);
    exposeDataSaver();
  }
} catch (e) {}

function connect(attempt) {
  try {
    var p = browser.runtime.connectNative("clint");
    port = p;
    p.onMessage.addListener(onNative);
    p.onDisconnect.addListener(function () {
      if (port === p) port = null;
      if (p.error && attempt < 40) setTimeout(function () { connect(attempt + 1); }, 250);
    });
  } catch (e) {
    if (attempt < 40) setTimeout(function () { connect(attempt + 1); }, 250);
  }
}
connect(0);

function sendNonce(nonce, attempt) {
  post({ k: "nonce", n: nonce }).catch(function () {
    if (attempt < 40) setTimeout(function () { sendNonce(nonce, attempt + 1); }, 250);
  });
}

function sendWho(nonce, attempt) {
  var retry = function () {
    if (attempt < 40) setTimeout(function () { sendWho(nonce, attempt + 1); }, 250);
  };
  try { browser.runtime.sendMessage({ k: "who", n: nonce }).catch(retry); } catch (e) { retry(); }
}

if (isTop) {
  var nonce = Math.random().toString(36).slice(2) + Date.now().toString(36);
  sendNonce(nonce, 0);
  sendWho(nonce, 0);
}

function clintDevToolsEmit(parts) {
  post({ k: "dt", d: JSON.stringify(parts) });
}

if (!guarded) {
  window.addEventListener("__clint_dt", function (e) {
    var raw = e.detail;
    if (typeof raw === "string") post({ k: "dt", d: raw });
  }, true);
}

CFG.scripts.forEach(function (s) {
  if (guarded || (s.top && !isTop)) return;
  pageEval(s.c);
});

try { if (CFG.vt && !guarded) takeover = clintVideoTakeover(CFG.vt.site); } catch (e) {}

try { if (CFG.cfx) cfxSet(CFG.cfx); } catch (e) {}
