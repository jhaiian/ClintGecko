function clintDevToolsStorage(req) {
    function area(name) {
        try {
            return name === 'session' ? window.sessionStorage : window.localStorage;
        } catch (e) {
            return null;
        }
    }

    function cookies() {
        var out = [];
        String(document.cookie || '').split(';').forEach(function(part) {
            var text = part.replace(/^\s+/, '');
            if (!text) return;
            var at = text.indexOf('=');
            out.push(at < 0 ? [text, ''] : [text.slice(0, at), text.slice(at + 1)]);
        });
        return out;
    }

    function entries(store) {
        var out = [];
        if (!store) return out;
        for (var i = 0; i < store.length; i++) {
            var key = store.key(i);
            out.push([key, String(store.getItem(key))]);
        }
        return out;
    }

    function expire(name) {
        document.cookie = name + '=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
    }

    try {
        var store = area(req.area);
        if (req.op === 'set') {
            if (req.area === 'cookies') document.cookie = req.key + '=' + req.value + '; path=/';
            else if (store) store.setItem(req.key, req.value);
        } else if (req.op === 'remove') {
            if (req.area === 'cookies') expire(req.key);
            else if (store) store.removeItem(req.key);
        } else if (req.op === 'clear') {
            if (req.area === 'cookies') cookies().forEach(function(pair) { expire(pair[0]); });
            else if (store) store.clear();
        }
    } catch (e) {}

    return { cookies: cookies(), local: entries(area('local')), session: entries(area('session')) };
}
