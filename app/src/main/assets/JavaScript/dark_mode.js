(function() {
    var id = '__orbit_dark_mode';

    function parseRgb(value) {
        var match = (value || '').match(/rgba?\(\s*(\d+)[,\s]+(\d+)[,\s]+(\d+)/i);
        if (!match) return null;
        return [parseInt(match[1], 10), parseInt(match[2], 10), parseInt(match[3], 10)];
    }

    function isTransparent(value) {
        return !parseRgb(value) || /rgba?\(\s*0\s*,\s*0\s*,\s*0\s*,\s*0\s*\)/i.test(value);
    }

    function isDark(value) {
        var rgb = parseRgb(value);
        if (!rgb) return false;
        var luminance = (0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2]) / 255;
        return luminance < 0.5;
    }

    function declaredScheme(root) {
        var scheme = '';
        try {
            scheme = String(getComputedStyle(root).colorScheme || '').toLowerCase();
        } catch (e) {}
        var meta = document.querySelector('meta[name="color-scheme"]');
        if (meta) scheme += ' ' + String(meta.getAttribute('content') || '').toLowerCase();
        return scheme;
    }

    function pageIsDark(root) {
        var body = document.body;
        var background = body ? getComputedStyle(body).backgroundColor : '';
        if (isTransparent(background)) {
            background = getComputedStyle(root).backgroundColor;
        }
        return !isTransparent(background) && isDark(background);
    }

    function nativeHandlesPage(root) {
        if (window.__orbitNativeDarkening !== true) return false;
        var prefersDark = false;
        try {
            prefersDark = !!(window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches);
        } catch (e) {}
        if (!prefersDark) return false;
        // `color-scheme: only light` explicitly opts a page out of native auto-darkening.
        return declaredScheme(root).indexOf('only light') === -1;
    }

    function apply() {
        if (document.getElementById(id)) return;
        var root = document.documentElement;
        if (!root) return;

        // Native darkening already repaints normal pages; only invert pages it leaves light
        // (for example pages that explicitly declare a light-only color scheme).
        if (nativeHandlesPage(root)) return;
        if (pageIsDark(root)) return;

        try {
            root.style.colorScheme = 'dark';
        } catch (e) {}

        var style = document.createElement('style');
        style.id = id;
        style.textContent = 'html { color-scheme: dark !important; filter: invert(100%) hue-rotate(180deg) !important; background: #fff !important; } img, video, canvas, picture, svg, iframe { filter: invert(100%) hue-rotate(180deg) !important; }';
        (document.head || root).appendChild(style);
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', apply, { once: true });
        window.addEventListener('load', apply, { once: true });
    } else {
        apply();
    }
})();
