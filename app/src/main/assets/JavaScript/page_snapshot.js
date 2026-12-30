var SNAPSHOT_MAX_FILE = 8 * 1024 * 1024;
var SNAPSHOT_MAX_TOTAL = 40 * 1024 * 1024;
var SNAPSHOT_TIMEOUT = 20000;
var SNAPSHOT_CSS_URL = /url\(\s*(?:"((?:\\.|[^"\\])*)"|'((?:\\.|[^'\\])*)'|([^"'()\s]+))\s*\)/g;
var SNAPSHOT_CSS_IMPORT = /@import\s+(?:url\(\s*)?(?:"([^"]*)"|'([^']*)'|([^"'()\s;]+))\s*\)?([^;]*);/g;

function snapshotAbsolute(url, base) {
  try { return new URL(url, base || document.baseURI).href; } catch (e) { return url; }
}

function clintPageSnapshot() {
  var left = SNAPSHOT_MAX_TOTAL;
  var cache = new Map();
  var tasks = [];

  function load(url) {
    var abort = new AbortController();
    var timer = setTimeout(function () { abort.abort(); }, SNAPSHOT_TIMEOUT);
    return fetch(url, { credentials: "include", cache: "force-cache", signal: abort.signal })
      .then(function (res) {
        if (!res.ok) throw new Error(res.status);
        return res.blob();
      })
      .finally(function () { clearTimeout(timer); });
  }

  function dataUrl(url) {
    if (!/^(https?|blob):/i.test(url)) return Promise.resolve(url);
    if (!cache.has(url)) {
      cache.set(url, load(url).then(function (blob) {
        if (blob.size > SNAPSHOT_MAX_FILE || blob.size > left) return url;
        left -= blob.size;
        return new Promise(function (resolve) {
          var reader = new FileReader();
          reader.onload = function () { resolve(reader.result); };
          reader.onerror = function () { resolve(url); };
          reader.readAsDataURL(blob);
        });
      }).catch(function () { return url; }));
    }
    return cache.get(url);
  }

  function stylesheet(url, depth) {
    return load(url)
      .then(function (blob) { return blob.text(); })
      .then(function (text) { return inlineCss(text, url, depth); })
      .catch(function () { return null; });
  }

  function inlineCss(text, base, depth) {
    var imports = [];
    var body = text.replace(SNAPSHOT_CSS_IMPORT, function (all, a, b, c, media) {
      imports.push({ url: snapshotAbsolute(a || b || c || "", base), media: media.trim() });
      return "";
    });
    var found = new Map();
    body.replace(SNAPSHOT_CSS_URL, function (all, a, b, c) {
      var raw = a || b || c || "";
      if (raw && raw.charAt(0) !== "#" && raw.indexOf("data:") !== 0) found.set(all, snapshotAbsolute(raw, base));
      return all;
    });
    var imported = imports.map(function (item) {
      if (depth > 2) return "";
      return stylesheet(item.url, depth + 1).then(function (css) {
        if (css === null) return "";
        if (!item.media || /^(layer|supports)/.test(item.media)) return css;
        return "@media " + item.media + " {\n" + css + "\n}";
      });
    });
    var assets = Array.from(found, function (pair) {
      return dataUrl(pair[1]).then(function (value) { found.set(pair[0], 'url("' + value + '")'); });
    });
    return Promise.all([Promise.all(imported), Promise.all(assets)]).then(function (parts) {
      return parts[0].join("\n") + body.replace(SNAPSHOT_CSS_URL, function (all) { return found.get(all) || all; });
    });
  }

  var inert = document.implementation.createHTMLDocument("");
  var root = inert.importNode(document.documentElement, true);
  var live = document.documentElement.querySelectorAll("*");
  var copy = root.querySelectorAll("*");
  var removed = [];

  function embed(node, name, url) {
    tasks.push(dataUrl(url).then(function (value) { node.setAttribute(name, value); }));
  }

  function absolute(node, name) {
    var value = node.getAttribute(name);
    if (value && value.charAt(0) !== "#") node.setAttribute(name, snapshotAbsolute(value));
  }

  function styleElement(node, css, media) {
    var style = inert.createElement("style");
    if (media) style.setAttribute("media", media);
    style.textContent = css.replace(/<\/style/gi, "<\\/style");
    node.replaceWith(style);
  }

  function styleText(source) {
    if (source.textContent.trim()) return source.textContent;
    try {
      return Array.from(source.sheet.cssRules, function (rule) { return rule.cssText; }).join("\n");
    } catch (e) {
      return "";
    }
  }

  function snapshotElement(source, node) {
    var tag = source.localName;
    var rel = (source.getAttribute("rel") || "").toLowerCase();
    var equiv = (source.getAttribute("http-equiv") || "").toLowerCase();

    if (tag === "script" || tag === "noscript" || tag === "base" ||
        source.hasAttribute("data-cfx") || (source.id || "").indexOf("__clint") === 0 ||
        (tag === "meta" && (source.hasAttribute("charset") || equiv === "content-security-policy" || equiv === "refresh")) ||
        (tag === "link" && /preload|prefetch|preconnect/.test(rel)) ||
        (tag === "source" && source.parentNode && source.parentNode.localName === "picture")) {
      removed.push(node);
      return;
    }

    Array.from(node.attributes).forEach(function (attr) {
      if (attr.name.indexOf("on") === 0) node.removeAttribute(attr.name);
    });
    var inline = node.getAttribute("style");
    if (inline && inline.indexOf("url(") !== -1) {
      tasks.push(inlineCss(inline, document.baseURI, 3).then(function (css) { node.setAttribute("style", css); }));
    }

    if (tag === "link" && rel.indexOf("stylesheet") !== -1) {
      if (source.disabled || rel.indexOf("alternate") !== -1) {
        removed.push(node);
        return;
      }
      absolute(node, "href");
      tasks.push(stylesheet(source.href, 0).then(function (css) {
        if (css !== null) styleElement(node, css, source.getAttribute("media"));
      }));
      return;
    }
    if (tag === "style") {
      tasks.push(inlineCss(styleText(source), document.baseURI, 0).then(function (css) {
        styleElement(node, css, source.getAttribute("media"));
      }));
      return;
    }
    if (tag === "img") {
      var url = source.currentSrc || source.src;
      var lazy = source.getAttribute("data-src");
      if (lazy && (!url || url.indexOf("data:") === 0)) url = snapshotAbsolute(lazy);
      ["srcset", "sizes", "loading"].forEach(function (name) { node.removeAttribute(name); });
      if (url) embed(node, "src", url);
      return;
    }
    if (tag === "canvas") {
      try {
        var image = inert.createElement("img");
        Array.from(node.attributes).forEach(function (attr) { image.setAttribute(attr.name, attr.value); });
        image.setAttribute("src", source.toDataURL());
        node.replaceWith(image);
      } catch (e) {}
      return;
    }
    if (tag === "input") {
      if (source.type === "password" || source.type === "hidden" || source.type === "file") {
        node.removeAttribute("value");
      } else if (source.type === "checkbox" || source.type === "radio") {
        node.toggleAttribute("checked", source.checked);
      } else if (source.type === "image") {
        embed(node, "src", source.src);
      } else {
        node.setAttribute("value", source.value);
      }
      return;
    }
    if (tag === "textarea") node.textContent = source.value;
    if (tag === "option") node.toggleAttribute("selected", source.selected);
    if (tag === "link" && rel.indexOf("icon") !== -1) embed(node, "href", source.href);
    else if (tag === "a" || tag === "area" || tag === "link") absolute(node, "href");
    if (tag === "video" && source.poster) embed(node, "poster", source.poster);
    if (tag === "form") absolute(node, "action");
    if (tag === "iframe") node.removeAttribute("srcdoc");
    absolute(node, "src");
  }

  for (var i = 0; i < live.length && i < copy.length; i++) snapshotElement(live[i], copy[i]);
  removed.forEach(function (node) { node.remove(); });
  if (cfxApplied) root.style.removeProperty("filter");

  var head = root.querySelector("head");
  if (head) {
    var charset = inert.createElement("meta");
    charset.setAttribute("charset", "utf-8");
    head.insertBefore(charset, head.firstChild);
    try {
      Array.from(document.adoptedStyleSheets || []).forEach(function (sheet) {
        var css = Array.from(sheet.cssRules, function (rule) { return rule.cssText; }).join("\n");
        var slot = head.appendChild(inert.createElement("style"));
        tasks.push(inlineCss(css, document.baseURI, 0).then(function (value) { styleElement(slot, value, null); }));
      });
    } catch (e) {}
  }

  var doctype = document.doctype ? new XMLSerializer().serializeToString(document.doctype) + "\n" : "";
  return Promise.all(tasks).then(function () { return doctype + root.outerHTML; });
}
