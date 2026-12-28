(function() {
    if (window.__clintDevToolsInstalled) return;
    window.__clintDevToolsInstalled = true;

    function emit(parts) {
        try {
            window.dispatchEvent(new CustomEvent('__clint_dt', { detail: JSON.stringify(parts) }));
        } catch (e) {}
    }

    var D = {
        log: function(level, message, source, line) { emit(['log', level, message, source, line]); },
        page: function() { emit(['page']); },
        body: function(url, method, status, text) { emit(['body', url, method, status, text]); },
        evalDone: function(id) { emit(['evalDone', id]); }
    };
    Object.defineProperty(window, '__clintDevTools', { value: D });

    var MAX_DEPTH = 10;
    var NODE_BUDGET = 200000;

    function describeNode(node) {
        var html = node.outerHTML;
        if (typeof html === 'string') return html;
        return String(node);
    }

    function walk(value, depth, seen, budget) {
        var type = typeof value;
        if (value === null) return 'null';
        if (type === 'undefined') return 'undefined';
        if (type === 'string') return depth ? JSON.stringify(value) : value;
        if (type === 'bigint') return value + 'n';
        if (type === 'number' || type === 'boolean') return String(value);
        if (type === 'symbol') return value.toString();
        if (type === 'function') return 'ƒ ' + (value.name || 'anonymous') + '()';
        if (value instanceof Error) return value.stack ? String(value.stack) : String(value);
        if (value.nodeType) return describeNode(value);
        if (seen.indexOf(value) !== -1) return '[Circular]';
        if (depth > MAX_DEPTH || --budget.left < 0) return Array.isArray(value) ? '[…]' : '{…}';
        seen.push(value);
        var out;
        try {
            if (Array.isArray(value)) {
                var items = value.map(function(item) { return walk(item, depth + 1, seen, budget); });
                out = '[' + items.join(', ') + ']';
            } else {
                var keys = Object.keys(value);
                var parts = keys.map(function(key) {
                    return key + ': ' + walk(value[key], depth + 1, seen, budget);
                });
                var name = value.constructor && value.constructor.name;
                out = (name && name !== 'Object' ? name + ' ' : '') + '{' + parts.join(', ') + '}';
            }
        } catch (e) {
            out = String(value);
        }
        seen.pop();
        return out;
    }

    function format(value) {
        try {
            return walk(value, 0, [], { left: NODE_BUDGET });
        } catch (e) {
            return '[unprintable]';
        }
    }

    Object.defineProperty(window, '__clintDevToolsFormat', { value: format });

    ['log', 'info', 'warn', 'error', 'debug'].forEach(function(level) {
        var original = console[level];
        if (typeof original !== 'function') return;
        console[level] = function() {
            try {
                D.log(level, Array.prototype.map.call(arguments, format).join(' '), '', 0);
            } catch (e) {}
            return original.apply(this, arguments);
        };
    });

    window.addEventListener('error', function(event) {
        var target = event.target;
        if (target && target !== window && target.tagName) {
            D.log('error', 'Failed to load <' + target.tagName.toLowerCase() + '> ' + (target.currentSrc || target.src || target.href || ''), '', 0);
            return;
        }
        D.log('error', event.error && event.error.stack ? String(event.error.stack) : String(event.message), event.filename || '', event.lineno || 0);
    }, true);

    window.addEventListener('unhandledrejection', function(event) {
        D.log('error', 'Uncaught (in promise) ' + format(event.reason), '', 0);
    });

    function absolute(url) {
        try { return new URL(url, location.href).href; } catch (e) { return String(url); }
    }

    function textual(type) {
        return /json|text|xml|javascript|html|urlencoded|svg/i.test(type || '');
    }

    function sendBody(url, method, status, text) {
        try {
            D.body(url, method, status, text);
        } catch (e) {}
    }

    if (typeof window.fetch === 'function') {
        var originalFetch = window.fetch;
        window.fetch = function(input, init) {
            var promise = originalFetch.apply(this, arguments);
            try {
                var url = absolute(input && input.url ? input.url : input);
                var method = String((init && init.method) || (input && input.method) || 'GET').toUpperCase();
                promise.then(function(response) {
                    try {
                        if (!textual(response.headers.get('content-type'))) return;
                        response.clone().text().then(function(text) {
                            sendBody(url, method, response.status, text);
                        }).catch(function() {});
                    } catch (e) {}
                }, function() {});
            } catch (e) {}
            return promise;
        };
    }

    if (window.XMLHttpRequest) {
        var proto = window.XMLHttpRequest.prototype;
        var originalOpen = proto.open;
        var originalSend = proto.send;
        proto.open = function(method, url) {
            try {
                this.__clintMethod = String(method).toUpperCase();
                this.__clintUrl = absolute(url);
            } catch (e) {}
            return originalOpen.apply(this, arguments);
        };
        proto.send = function() {
            var xhr = this;
            try {
                xhr.addEventListener('loadend', function() {
                    try {
                        if (!xhr.__clintUrl || !textual(xhr.getResponseHeader('content-type'))) return;
                        var type = xhr.responseType;
                        var text = type === '' || type === 'text' ? xhr.responseText : (type === 'json' ? JSON.stringify(xhr.response) : null);
                        if (typeof text === 'string') sendBody(xhr.__clintUrl, xhr.__clintMethod || 'GET', xhr.status, text);
                    } catch (e) {}
                });
            } catch (e) {}
            return originalSend.apply(this, arguments);
        };
    }

    if (window === window.top) D.page();
})();
