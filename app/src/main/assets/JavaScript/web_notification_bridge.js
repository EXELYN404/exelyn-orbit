(function() {
    if (window.__orbitNotifInstalled) return;
    window.__orbitNotifInstalled = true;
    var _seq = 0;
    var _pending = {};
    function OrbitNotification(title, options) {
        if (!(this instanceof OrbitNotification)) return;
        options = options || {};
        OrbitNotificationBridge.postNotification(
            String(title || ''),
            String(options.body || ''),
            String(options.tag || '')
        );
    }
    OrbitNotification.prototype.close = function() {};
    Object.defineProperty(OrbitNotification, 'permission', {
        get: function() {
            return OrbitNotificationBridge.getPermissionState(String(window.location.hostname || ''));
        },
        configurable: true
    });
    OrbitNotification.requestPermission = function(callback) {
        var id = String(++_seq);
        return new Promise(function(resolve) {
            _pending[id] = function(result) {
                delete _pending[id];
                if (typeof callback === 'function') callback(result);
                resolve(result);
            };
            OrbitNotificationBridge.requestPermission(id);
        });
    };
    window._OrbitResolvePermission = function(id, result) {
        var cb = _pending[String(id)];
        if (cb) cb(result);
    };
    window.Notification = OrbitNotification;
})();
