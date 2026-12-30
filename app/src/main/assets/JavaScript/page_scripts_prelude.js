function isDataSaverExcepted(host) {
  var h = String(host || "");
  for (var i = 0; i < DSX.length; i++) {
    var d = DSX[i];
    if (h === d || h.endsWith("." + d)) return true;
  }
  return false;
}
