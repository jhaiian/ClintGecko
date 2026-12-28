function clintDevToolsDom(req) {
    var HL = '__clint_devtools_hl';
    var STYLES = [
        'display', 'position', 'width', 'height', 'color', 'background-color', 'font-size', 'font-family',
        'font-weight', 'line-height', 'text-align', 'opacity', 'overflow', 'z-index', 'visibility',
        'flex-direction', 'justify-content', 'align-items', 'box-sizing', 'cursor'
    ];
    var SIDES = ['top', 'right', 'bottom', 'left'];

    function elementChildren(node) {
        var out = [];
        for (var i = 0; i < node.children.length; i++) {
            if (node.children[i].id !== HL) out.push(node.children[i]);
        }
        return out;
    }

    function resolve(path) {
        var node = document.documentElement;
        for (var i = 0; i < path.length; i++) {
            node = elementChildren(node)[path[i]];
            if (!node) return null;
        }
        return node;
    }

    function ownText(node) {
        var text = '';
        for (var i = 0; i < node.childNodes.length; i++) {
            if (node.childNodes[i].nodeType === 3) text += node.childNodes[i].nodeValue;
        }
        return text;
    }

    function setOwnText(node, value) {
        var first = null;
        var nodes = Array.prototype.slice.call(node.childNodes);
        nodes.forEach(function(child) {
            if (child.nodeType !== 3) return;
            if (!first) first = child;
            else node.removeChild(child);
        });
        if (first) first.nodeValue = value;
        else node.insertBefore(document.createTextNode(value), node.firstChild);
    }

    function directText(node) {
        var text = '';
        for (var i = 0; i < node.childNodes.length; i++) {
            if (node.childNodes[i].nodeType === 3) text += node.childNodes[i].nodeValue;
        }
        return text.replace(/\s+/g, ' ').trim();
    }

    function className(node) {
        return typeof node.className === 'string' ? node.className : (node.getAttribute('class') || '');
    }

    function summary(node, path) {
        return {
            p: path,
            t: node.tagName.toLowerCase(),
            i: node.id || '',
            c: className(node),
            n: elementChildren(node).length,
            x: directText(node).slice(0, 80)
        };
    }

    function unhighlight() {
        var overlay = document.getElementById(HL);
        if (overlay) overlay.remove();
    }

    function highlight(node, keepScroll) {
        unhighlight();
        if (!keepScroll) {
            try { node.scrollIntoView({ block: 'center', inline: 'nearest' }); } catch (e) {}
        }
        var r = node.getBoundingClientRect();
        var overlay = document.createElement('div');
        overlay.id = HL;
        overlay.style.cssText = 'position:fixed;pointer-events:none;z-index:2147483647;background:rgba(66,133,244,.35);outline:2px solid rgb(66,133,244);' +
            'left:' + r.left + 'px;top:' + r.top + 'px;width:' + r.width + 'px;height:' + r.height + 'px';
        document.documentElement.appendChild(overlay);
    }

    function detail(node, path) {
        var attrs = [];
        for (var i = 0; i < node.attributes.length; i++) {
            attrs.push([node.attributes[i].name, String(node.attributes[i].value)]);
        }
        var styles = [];
        try {
            var computed = window.getComputedStyle(node);
            STYLES.forEach(function(name) {
                var value = computed.getPropertyValue(name);
                if (value) styles.push([name, value]);
            });
            ['margin', 'padding'].forEach(function(prefix) {
                styles.push([prefix, SIDES.map(function(side) { return computed.getPropertyValue(prefix + '-' + side) || '0px'; }).join(' ')]);
            });
        } catch (e) {}
        var rect = node.getBoundingClientRect();
        return {
            s: summary(node, path),
            a: attrs,
            x: ownText(node),
            h: String(node.outerHTML || ''),
            st: styles,
            w: Math.round(rect.width),
            ht: Math.round(rect.height)
        };
    }

    function deliver(path) {
        if (typeof clintDevToolsEmit === 'function') clintDevToolsEmit(['pick', path]);
        else if (window.ClintDevTools && window.ClintDevTools.pick) window.ClintDevTools.pick(JSON.stringify(path));
    }

    function pathOf(target) {
        var out = [];
        var node = target;
        while (node && node !== document.documentElement) {
            var parent = node.parentElement;
            if (!parent) return null;
            out.unshift(elementChildren(parent).indexOf(node));
            node = parent;
        }
        return node === document.documentElement ? out : null;
    }

    function stopPick() {
        var state = window.__clintDevToolsPick;
        if (!state) return;
        window.__clintDevToolsPick = null;
        state.events.forEach(function(name) { window.removeEventListener(name, state.handler, true); });
        unhighlight();
    }

    function startPick() {
        stopPick();
        var events = ['touchstart', 'touchmove', 'touchend', 'touchcancel', 'pointerdown', 'pointermove', 'pointerup', 'mousedown', 'mouseup', 'click'];
        var done = false;
        var handler = function(e) {
            e.preventDefault();
            e.stopPropagation();
            e.stopImmediatePropagation();
            if (done) return;
            var point = e.changedTouches && e.changedTouches[0] ? e.changedTouches[0] : e;
            var el = document.elementFromPoint(point.clientX, point.clientY);
            if (!el || el.id === HL) return;
            if (e.type === 'touchstart' || e.type === 'touchmove' || e.type === 'pointerdown' || e.type === 'pointermove') {
                highlight(el, true);
                return;
            }
            if (e.type === 'touchend' || e.type === 'pointerup' || e.type === 'click') {
                var found = pathOf(el);
                if (!found) return;
                done = true;
                highlight(el, true);
                deliver(found);
                setTimeout(stopPick, 500);
            }
        };
        events.forEach(function(name) { window.addEventListener(name, handler, { capture: true, passive: false }); });
        window.__clintDevToolsPick = { events: events, handler: handler };
    }

    if (req.op === 'pickStart') {
        startPick();
        return { ok: true };
    }
    if (req.op === 'pickStop') {
        stopPick();
        return { ok: true };
    }

    var path = req.path || [];
    var node = resolve(path);
    if (req.op === 'unhighlight') {
        unhighlight();
        return { ok: true };
    }
    if (!node) return { missing: true };

    try {
        if (req.op === 'children') {
            var kids = elementChildren(node).map(function(child, index) {
                return summary(child, path.concat(index));
            });
            return { s: summary(node, path), k: kids };
        }
        if (req.op === 'remove') {
            unhighlight();
            node.remove();
            return { removed: true };
        }
        if (req.op === 'setAttr') node.setAttribute(req.name, req.value);
        else if (req.op === 'removeAttr') node.removeAttribute(req.name);
        else if (req.op === 'setText') setOwnText(node, req.value);
        if (req.op === 'highlight') highlight(node);
        return detail(node, path);
    } catch (e) {
        return { missing: true };
    }
}
