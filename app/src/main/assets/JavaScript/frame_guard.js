var isTop = window === window.top;
var GUARD_HOSTS = ["challenges.cloudflare.com", "hcaptcha.com", "recaptcha.net", "arkoselabs.com", "funcaptcha.com", "arkoselabs.cn", "geetest.com"];
var GUARD_PATHS = ["/recaptcha/", "/cdn-cgi/challenge-platform/", "/turnstile/"];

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
