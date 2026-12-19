(function() {
    if (window.__orbitBlobUrlKeeperInstalled) return;
    window.__orbitBlobUrlKeeperInstalled = true;
    var revoke = URL.revokeObjectURL;
    if (typeof revoke !== 'function') return;
    URL.revokeObjectURL = function(url) {
        setTimeout(function() {
            try { revoke.call(URL, url); } catch (e) {}
        }, 60000);
    };
})();
