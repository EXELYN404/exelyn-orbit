(function() {
    var CONTENT = 'width=device-width, initial-scale=1';

    function apply() {
        var root = document.documentElement;
        if (!root) return;
        var meta = document.querySelector('meta[name="viewport"]');
        if (!meta) {
            var head = document.head;
            if (!head) return;
            meta = document.createElement('meta');
            meta.name = 'viewport';
            head.insertBefore(meta, head.firstChild);
        }
        if (meta.getAttribute('content') !== CONTENT) {
            meta.setAttribute('content', CONTENT);
        }
    }

    // Catch the page's own viewport meta as soon as the parser inserts it, before layout.
    if (document.documentElement) {
        new MutationObserver(apply).observe(document.documentElement, {
            childList: true,
            subtree: true
        });
    }
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', apply, { once: true });
    } else {
        apply();
    }
    window.addEventListener('load', apply, { once: true });
})();
