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

    function apply() {
        if (document.getElementById(id)) return;
        var body = document.body;
        var root = document.documentElement;
        if (!root) return;

        try {
            root.style.colorScheme = 'dark';
        } catch (e) {}

        var background = body ? getComputedStyle(body).backgroundColor : '';
        if (isTransparent(background)) {
            background = getComputedStyle(root).backgroundColor;
        }
        if (!isTransparent(background) && isDark(background)) return;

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
