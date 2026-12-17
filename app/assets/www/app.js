(function () {
    'use strict';

    var app = document.getElementById('app');

    var Native = window.Native || {
        getConfig: function () { return JSON.stringify({ baseUrl: '', hasToken: false, history: [] }); },
        saveConfig: function () { },
        clearConfig: function () { },
        setLandscape: function () { },
        setKeepAwake: function () { },
        setImmersiveUi: function () { },
        startFnIdLogin: function () { alert('FN ID 登录需要 Android 客户端'); },
        toast: function (m) { console.log(m); },
        openExternal: function (u) { window.open(u, '_blank'); },
        restart: function () { location.reload(); },
        clearCache: function () { return '0'; },
        version: function () { return 'web'; }
    };

    var S = {
        cfg: { baseUrl: '', account: '', hasToken: false, mode: '', fnid: '', serverName: '', history: [] },
        stack: [{ type: 'tab', tab: 'home' }],
        home: { play: null, libs: null, sums: null, rows: {} },
        libPage: {},
        catItems: {},
        libsPending: null,
        sumsPending: null,
        detail: {},
        seasonEps: {},

        tabY: {},
        player: null,
        recTimer: null,
        searchItems: null,
        searching: false,
        lastPlay: null
    };

    var TYPES = ['Movie', 'TV', 'Directory', 'Video'];

    function esc(s) {
        if (s === null || s === undefined) { return ''; }
        return String(s)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    function toast(msg, ms) {
        var t = document.getElementById('toast');
        if (!t) { return; }
        t.textContent = msg;
        t.classList.add('show');
        clearTimeout(toast._t);
        toast._t = setTimeout(function () { t.classList.remove('show'); }, ms || 2200);
    }

    function fmtTime(sec) {
        var s = Math.max(0, Math.floor(sec || 0));
        var h = Math.floor(s / 3600);
        var m = Math.floor((s % 3600) / 60);
        var ss = s % 60;
        var pad = function (n) { return n < 10 ? '0' + n : '' + n; };
        if (h > 0) { return h + ':' + pad(m) + ':' + pad(ss); }
        return pad(m) + ':' + pad(ss);
    }

    function pct(ts, duration) {
        if (!ts || !duration || duration <= 0) { return 0; }
        return Math.min(100, Math.max(0, (ts / duration) * 100));
    }

    function yearLine(it) {
        var y = String(it.air_date || it.release_date || it.first_air_date || '').slice(0, 4);
        return /^\d{4}$/.test(y) ? '<div class="sub">' + y + '</div>' : '';
    }

    function normalizeAddr(raw) {
        var v = (raw || '').trim();
        if (!v) { return ''; }
        if (!/^https?:\/\//i.test(v)) { v = 'http://' + v; }
        return v.replace(/\/+$/, '');
    }

    function api(path, opts) {
        var o = opts || {};
        var init = { method: o.method || 'GET', headers: { 'Content-Type': 'application/json' } };
        if (o.body !== undefined) {
            init.body = (typeof o.body === 'string') ? o.body : JSON.stringify(o.body);
        }

        var ctrl = window.AbortController ? new AbortController() : null;
        if (ctrl) { init.signal = ctrl.signal; }
        var timer = setTimeout(function () {
            if (ctrl) { try { ctrl.abort(); } catch (e) { } }
        }, o.timeout || 15000);

        return fetch(path, init).catch(function (e) {
            clearTimeout(timer);
            if (e && e.name === 'AbortError') { throw new Error('连接超时'); }

            if (e && (e.name === 'TypeError' || /Failed to fetch/i.test(e.message || ''))) {
                throw new Error('无法连接到服务器');
            }
            throw e;
        }).then(function (res) {
            clearTimeout(timer);
            return res.text().then(function (text) {
                var json = null;
                try { json = text ? JSON.parse(text) : null; } catch (e) {
                    throw new Error('返回内容不是 JSON，请检查服务器地址是否正确');
                }
                if (!json) { throw new Error('服务器返回为空'); }
                if (json.code === -2) {
                    if (!o.noAuthRedirect) {
                        toast('登录已失效，请重新登录', 2600);
                        setTimeout(function () { renderSetup(); }, 700);
                    }
                    var authErr = new Error('登录已失效');
                    authErr.auth = true;
                    throw authErr;
                }
                if (json.code !== 0) {
                    var msg = json.msg || ('接口错误（code=' + json.code + '）');
                    if (/invalid sign/i.test(msg)) {
                        msg = '接口签名校验失败：' + path;
                    }
                    var err = new Error(msg);
                    err.code = json.code;
                    throw err;
                }
                return json.data;
            });
        });
    }

    function imgTag(poster, cls, w) {
        if (!poster) {
            return '<div class="' + (cls || '') + '"></div>';
        }
        var p = String(poster).replace(/^\/+/, '');
        var q = w ? ('?w=' + w) : '';
        var primary = '/v/api/v1/sys/img/92/17/' + p + q;
        var alt = '/v/api/v1/sys/img/' + p + q;
        return '<img class="' + (cls || '') + '" src="' + esc(primary) + '" data-alts="' + esc(alt) +
            '" data-step="0" loading="lazy" alt="">';
    }

    document.addEventListener('error', function (e) {
        var img = e.target;
        if (!img || img.tagName !== 'IMG') { return; }
        var alts = (img.getAttribute('data-alts') || '').split('|').filter(Boolean);
        var step = parseInt(img.getAttribute('data-step') || '0', 10);
        if (step < alts.length) {
            img.setAttribute('data-step', String(step + 1));
            img.src = alts[step];
        }
    }, true);

    document.addEventListener('load', function (e) {
        var img = e.target;
        if (img && img.tagName === 'IMG') { img.classList.add('loaded'); }
    }, true);

    function readCfg() {
        try {
            var raw = Native.getConfig();
            var cfg = JSON.parse(raw || '{}');
            cfg.history = cfg.history || [];
            return cfg;
        } catch (e) {
            return { baseUrl: '', hasToken: false, history: [] };
        }
    }

    function saveCfg(patch) {
        var cur = readCfg();
        var next = {
            baseUrl: patch.baseUrl !== undefined ? patch.baseUrl : cur.baseUrl,
            token: patch.token !== undefined ? patch.token : cur.token,
            account: patch.account !== undefined ? patch.account : cur.account,
            mode: patch.mode !== undefined ? patch.mode : cur.mode,
            fnid: patch.fnid !== undefined ? patch.fnid : cur.fnid,
            serverName: patch.serverName !== undefined ? patch.serverName : cur.serverName,
            pass: patch.pass !== undefined ? patch.pass : (cur.pass || ''),
            remember: patch.remember !== undefined ? patch.remember : (cur.remember !== false)
        };
        Native.saveConfig(JSON.stringify(next));
        S.cfg = readCfg();
    }

    function boot() {
        S.cfg = readCfg();
        if (!S.cfg.baseUrl || !S.cfg.hasToken) {
            renderSetup();
            return;
        }

        renderConnecting();
        checkSession().then(function () {
            renderShell();
        }).catch(function (err) {
            if (err && err.auth) {
                toast('登录已失效，请重新登录', 2600);
                renderSetup();
            } else {
                renderConnError(err && err.message);
            }
        });
    }

    function checkSession() {
        return api('/v/api/v1/sys/version', { timeout: 8000 }).then(function () {
            return api('/v/api/v1/user/info', { timeout: 8000, noAuthRedirect: true });
        });
    }

    function renderConnecting() {
        app.innerHTML = '<div class="conn">' +
            '<div class="conn-spin"></div>' +
            '<div class="conn-title">正在连接服务器…</div>' +
            '<div class="conn-sub">' + esc(S.cfg.baseUrl || '') + '</div>' +
            '</div>';
    }

    function renderConnError(msg) {
        app.innerHTML = '<div class="conn">' +
            ICON_OFFLINE +
            '<div class="conn-title">连不上服务器</div>' +
            '<div class="conn-sub">' + esc(msg || '请检查网络连接') +
            '<br>' + esc(S.cfg.baseUrl || '') + '</div>' +
            '<div class="conn-actions">' +
            '<button class="btn ghost" id="btnRelogin">重新登录</button>' +
            '<button class="btn" id="btnRetry">重试</button>' +
            '</div></div>';
        document.getElementById('btnRetry').addEventListener('click', function () {
            boot();
        });
        document.getElementById('btnRelogin').addEventListener('click', function () {
            renderSetup();
        });
    }

    var DEFAULT_PORTS = [':5666', '', ':8056'];

    var ICON_CLOCK = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" ' +
        'stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="8.6"/>' +
        '<path d="M12 7.6V12l3.1 1.9"/></svg>';
    var ICON_EYE = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" ' +
        'stroke-linecap="round" stroke-linejoin="round"><path d="M2.4 12S5.9 5.6 12 5.6 21.6 12 21.6 12 18.1 18.4 12 18.4 2.4 12 2.4 12z"/>' +
        '<circle cx="12" cy="12" r="3.1"/></svg>';
    var ICON_EYE_OFF = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" ' +
        'stroke-linecap="round" stroke-linejoin="round"><path d="M4 4l16 16"/>' +
        '<path d="M9.9 5.9A9.6 9.6 0 0 1 12 5.6c6.1 0 9.6 6.4 9.6 6.4a17 17 0 0 1-3.4 4.1"/>' +
        '<path d="M6.3 7.8A17 17 0 0 0 2.4 12S5.9 18.4 12 18.4c1.5 0 2.8-.4 4-1"/>' +
        '<path d="M10.2 10.3a2.6 2.6 0 0 0 3.6 3.6"/></svg>';

    var ICON_OFFLINE = '<svg class="conn-icon" viewBox="0 0 24 24" fill="none" ' +
        'stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round">' +
        '<path d="M3 4l18 18"/>' +
        '<path d="M8.5 15.3a5 5 0 0 1 7 0"/>' +
        '<path d="M5.2 12a10 10 0 0 1 3.5-2.2"/>' +
        '<path d="M15.3 9.8a10 10 0 0 1 3.5 2.2"/>' +
        '<path d="M2 8.7a15 15 0 0 1 4.7-2.8"/>' +
        '<path d="M17.3 5.9A15 15 0 0 1 22 8.7"/>' +
        '<circle cx="12" cy="19" r="1"/></svg>';

    function isFnId(v) {
        return /^[A-Za-z0-9]{6,30}$/.test(v);
    }

    function loginCandidates(raw, https) {
        var v = (raw || '').trim();
        if (!v) { return []; }
        if (isFnId(v)) {
            return [{ baseUrl: 'https://5ddd.com/' + v, mode: 'fnid', fnid: v }];
        }
        var scheme = https ? 'https' : 'http';
        var m = /^(https?):\/\//i.exec(v);
        if (m) {
            scheme = https ? 'https' : m[1].toLowerCase();
            v = v.slice(m[0].length);
        }
        v = v.replace(/\/+$/, '');
        if (!v) { return []; }
        var ports = /:\d+$/.test(v) ? [''] : DEFAULT_PORTS;
        var out = [];
        for (var i = 0; i < ports.length; i++) {
            out.push({ baseUrl: scheme + '://' + v + ports[i], mode: 'lan', fnid: '' });
        }
        return out;
    }

    function renderSetup() {
        S.cfg = readCfg();
        var remember = S.cfg.remember !== false;
        var savedPass = remember ? (S.cfg.pass || '') : '';

        var addrPrefill = S.cfg.mode === 'fnid' && S.cfg.fnid ? S.cfg.fnid : (S.cfg.baseUrl || '');

        app.innerHTML =
            '<div class="setup">' +
            '  <div class="brand">' + logoMark('fn-wordmark lg') + '</div>' +
            '  <div class="lg">' +
            '    <div class="lg-row-input">' +
            '      <input id="addr" class="lg-input" autocapitalize="off" autocorrect="off"' +
            '        spellcheck="false" placeholder="请输入 IP 地址、域名或 FN ID"' +
            '        value="' + esc(addrPrefill) + '">' +
            '      <button class="lg-icon" id="btnHist" aria-label="最近使用">' + ICON_CLOCK + '</button>' +
            '    </div>' +
            '    <input id="user" class="lg-input" autocapitalize="off" autocorrect="off"' +
            '      placeholder="账号" value="' + esc(S.cfg.account || '') + '">' +
            '    <div class="lg-row-input">' +
            '      <input id="pass" class="lg-input" type="password" placeholder="密码"' +
            '        value="' + esc(savedPass) + '">' +
            '      <button class="lg-icon" id="btnEye" aria-label="显示密码">' + ICON_EYE_OFF + '</button>' +
            '    </div>' +
            '    <div class="lg-line">' +
            '      <label class="lg-check"><input type="checkbox" id="remember"' +
            (remember ? ' checked' : '') + '><i></i><span>记住密码</span></label>' +
            '      <button class="lg-link" id="btnForgot">忘记密码?</button>' +
            '    </div>' +
            '    <div class="lg-line lg-line-switch">' +
            '      <span>HTTPS 安全访问</span>' +
            '      <label class="lg-switch"><input type="checkbox" id="https"><i></i></label>' +
            '    </div>' +
            '    <button class="btn block lg-submit" id="btnLogin" disabled>登录</button>' +
            '  </div>' +

            '  <div class="history hidden" id="histBox"></div>' +
            '</div>';

        var addrEl = document.getElementById('addr');
        var userEl = document.getElementById('user');
        var passEl = document.getElementById('pass');
        var httpsEl = document.getElementById('https');

        function syncLoginBtn() {
            var ok = addrEl.value.trim() && userEl.value.trim() && passEl.value;
            document.getElementById('btnLogin').disabled = !ok;
        }
        [addrEl, userEl, passEl].forEach(function (el) {
            el.addEventListener('input', syncLoginBtn);
            el.addEventListener('keydown', function (e) {
                if (e.key === 'Enter') { doLogin(); }
            });
        });
        syncLoginBtn();

        document.getElementById('btnLogin').addEventListener('click', doLogin);

        var shown = false;
        document.getElementById('btnEye').addEventListener('click', function () {
            shown = !shown;
            passEl.type = shown ? 'text' : 'password';
            this.innerHTML = shown ? ICON_EYE : ICON_EYE_OFF;
        });

        var histBox = document.getElementById('histBox');
        function fillHistory() {
            var list = readCfg().history || [];
            if (!list.length) {
                histBox.innerHTML = '<div class="h-title">还没有登录记录</div>';
                return;
            }
            histBox.innerHTML = '<div class="h-title">最近使用</div>' + list.map(function (it, i) {
                return '<div class="h-item" data-hist="' + i + '">' +
                    '<div class="h-main">' +
                    '<div class="h-name">' + esc(it.account || '未命名账户') + '</div>' +
                    '<div class="h-sub">' + esc(it.baseUrl || '') + '</div>' +
                    '</div>' +
                    '<div class="mi-arrow">›</div>' +
                    '</div>';
            }).join('');
        }
        document.getElementById('btnHist').addEventListener('click', function () {
            if (histBox.classList.contains('hidden')) {
                fillHistory();
                histBox.classList.remove('hidden');
            } else {
                histBox.classList.add('hidden');
            }
        });
        histBox.addEventListener('click', function (e) {
            var row = e.target.closest('[data-hist]');
            if (!row) { return; }
            var it = (readCfg().history || [])[parseInt(row.getAttribute('data-hist'), 10)];
            if (!it) { return; }
            addrEl.value = it.baseUrl || '';
            userEl.value = it.account || '';
            histBox.classList.add('hidden');
            syncLoginBtn();
        });

        document.getElementById('btnForgot').addEventListener('click', function () {
            toast('密码就是飞牛影视的账号密码，忘了请到 NAS 网页端重置', 3600);
        });

        httpsEl.addEventListener('change', function () {
            var v = addrEl.value.trim();
            if (!v || isFnId(v)) { return; }
            if (this.checked) {
                addrEl.value = v.replace(/^http:\/\//i, 'https://');
            } else {
                addrEl.value = v.replace(/^https:\/\//i, 'http://');
            }
        });
    }

    function setLoginBusy(busy, text) {
        var btn = document.getElementById('btnLogin');
        if (btn) {
            btn.disabled = busy;
            btn.textContent = busy ? (text || '连接中…') : '登录';
            if (!busy) {
                var a = document.getElementById('addr');
                var u = document.getElementById('user');
                var p = document.getElementById('pass');
                btn.disabled = !(a && u && p && a.value.trim() && u.value.trim() && p.value);
            }
        }
    }

    function loginErrText(msg, code) {
        var m = String(msg || '');
        if (/password\s*incorrect|wrong\s*password|invalid\s*password/i.test(m)) {
            return '账号或密码错误';
        }
        if (/user\s*not\s*(exist|found)|no\s*such\s*user/i.test(m)) {
            return '账号不存在';
        }
        if (/too\s*many|locked|frequen/i.test(m)) {
            return '尝试次数过多，请稍后再试';
        }
        if (/invalid\s*sign/i.test(m)) {
            return '接口签名校验失败，可能是服务端版本不匹配';
        }
        return m || ('登录失败（code=' + code + '）');
    }

    function attemptLogin(c, user, pass) {
        var ctrl = window.AbortController ? new AbortController() : null;
        var timer = setTimeout(function () {
            if (ctrl) { try { ctrl.abort(); } catch (e) { } }
        }, 6000);

        return fetch('/v/api/v1/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ app_name: 'trimemedia-web', username: user, password: pass }),
            signal: ctrl ? ctrl.signal : undefined
        }).then(function (res) {
            return res.text();
        }).then(function (text) {
            clearTimeout(timer);
            var json = null;
            try { json = text ? JSON.parse(text) : null; } catch (e) {
                throw new Error('这个地址不是飞牛影视服务');
            }
            if (!json) { throw new Error('服务器返回为空'); }
            if (typeof json.code !== 'number') {
                throw new Error('这个地址不是飞牛影视服务');
            }
            if (json.code !== 0) {
                var err = new Error(loginErrText(json.msg, json.code));

                err.fatal = true;
                throw err;
            }
            var token = json.data && json.data.token;
            if (!token) {
                var e2 = new Error('登录失败：未返回 token');
                e2.fatal = true;
                throw e2;
            }
            return token;
        }).catch(function (err) {
            clearTimeout(timer);
            if (err && err.name === 'AbortError') { throw new Error('连接超时'); }

            if (err && (err.name === 'TypeError' || /Failed to fetch/i.test(err.message || ''))) {
                throw new Error('无法连接到服务器');
            }
            throw err;
        });
    }

    function doLogin() {
        var raw = (document.getElementById('addr').value || '').trim();
        var user = (document.getElementById('user').value || '').trim();
        var pass = document.getElementById('pass').value || '';
        var https = document.getElementById('https').checked;
        var remember = document.getElementById('remember').checked;

        if (!raw) { toast('请填写 IP 地址、域名或 FN ID'); return; }
        if (!user) { toast('请填写账号'); return; }
        if (!pass) { toast('请填写密码'); return; }

        if (isFnId(raw)) {
            Native.startFnIdLogin(raw, user, pass, remember, true);
            return;
        }

        var cands = loginCandidates(raw, https);
        if (!cands.length) { toast('地址格式不对'); return; }

        var idx = 0;
        var lastErr = null;
        setLoginBusy(true, '连接中…');

        function next() {
            if (idx >= cands.length) {
                setLoginBusy(false);
                toast((lastErr && lastErr.message) || '登录失败', 4000);
                return;
            }
            var c = cands[idx++];
            if (cands.length > 1) {
                setLoginBusy(true, '连接中… ' + idx + '/' + cands.length);
            }

            saveCfg({ baseUrl: c.baseUrl, token: '', account: user, mode: c.mode, fnid: c.fnid });

            attemptLogin(c, user, pass).then(function (token) {
                saveCfg({
                    baseUrl: c.baseUrl, token: token, account: user,
                    mode: c.mode, fnid: c.fnid,
                    pass: remember ? pass : '', remember: remember
                });
                setLoginBusy(true, '读取服务器信息…');
                return api('/v/api/v1/sys/config').then(function (cfg) {
                    if (cfg && cfg.server_name) { saveCfg({ serverName: cfg.server_name }); }
                }).catch(function () { });
            }).then(function () {
                setLoginBusy(false);
                toast('登录成功');
                renderShell();
            }).catch(function (err) {
                lastErr = err;
                if (err && err.fatal) {
                    idx = cands.length;
                }
                next();
            });
        }

        next();
    }

    window.addEventListener('focus', function () {
        var cfg = readCfg();
        if (cfg.baseUrl && cfg.hasToken && !document.querySelector('.shell')) {
            boot();
        }
    });

    var LOADING_CELL = '<div class="empty" style="grid-column:1/-1">' +
        '<div class="spinner" style="margin:0 auto 14px"></div>加载中…</div>';

    var ICONS = {
        home: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" ' +
            'stroke-linecap="round" stroke-linejoin="round">' +
            '<path d="M10.85 2.35Q12 1.65 13.15 2.35L20.55 7.42Q21.45 8 21.45 9L21.45 19.8' +
            'Q21.45 22.4 18.85 22.4L5.15 22.4Q2.55 22.4 2.55 19.8L2.55 9Q2.55 8 3.45 7.42Z"/></svg>',
        lib: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"><rect x="3.4" y="3.4" width="7.4" height="7.4" rx="1.6"/><rect x="13.2" y="3.4" width="7.4" height="7.4" rx="1.6"/><rect x="3.4" y="13.2" width="7.4" height="7.4" rx="1.6"/><rect x="13.2" y="13.2" width="7.4" height="7.4" rx="1.6"/></svg>',

        libTab: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" ' +
            'stroke-linecap="round" stroke-linejoin="round">' +
            '<path d="M1.63 18.63L1.63 5.37Q1.63 3.17 3.83 3.17L8.7 3.17' +
            'Q9.6 3.17 10.2 3.84L11.4 5.17Q12 5.84 12.9 5.84L20.17 5.84' +
            'Q22.37 5.84 22.37 8.04L22.37 18.63Q22.37 20.83 20.17 20.83L3.83 20.83' +
            'Q1.63 20.83 1.63 18.63Z"/></svg>',

        search: '<svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2.25" stroke-linecap="round"><circle cx="9" cy="9" r="7.875"/><path d="m14.57 14.57 4.38 4.38"/></svg>',
        back: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M15 4.5 7.5 12 15 19.5"/></svg>',
        sort: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="M8 19.5V5"/><path d="m4.8 8.2 3.2-3.2 3.2 3.2"/><path d="M16 4.5V19"/><path d="m12.8 15.8 3.2 3.2 3.2-3.2"/></svg>',
        film: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M18 4l2 4h-3l-2-4h-2l2 4h-3l-2-4H8l2 4H7L5 4H4a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V4h-4z"/></svg>',
        tv: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M21 3H3a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h5v2h8v-2h5a2 2 0 0 0 2-2V5a2 2 0 0 0-2-2zm0 14H3V5h18v12z"/></svg>',
        me: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><circle cx="12" cy="8.2" r="3.8"/><path d="M4.8 20.2c.9-3.6 3.7-5.6 7.2-5.6s6.3 2 7.2 5.6"/></svg>',

        chev: '<svg class="head-arrow" viewBox="0 0 7 12" aria-hidden="true"><path d="M1 1l5 5-5 5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>',

        libFilm: rowSvg(

            '<circle cx="9.25" cy="9.75" r="8.375"/>' +
            '<path d="M10.6 17.75h6.775"/>' +
            '<circle cx="9.25" cy="6.5" r="1.75" fill="currentColor" stroke="none"/>' +
            '<circle cx="9.25" cy="13" r="1.75" fill="currentColor" stroke="none"/>' +
            '<circle cx="6" cy="9.75" r="1.75" fill="currentColor" stroke="none"/>' +
            '<circle cx="12.5" cy="9.75" r="1.75" fill="currentColor" stroke="none"/>'
        ),

        libTv: rowSvg(
            '<rect x="0.875" y="5.125" width="16.5" height="13" rx="2.6"/>' +
            '<path d="M5 1.375 9 5.375"/>' +
            '<path d="M13.25 1.375 9.25 5.375"/>'
        ),

        libStack: rowSvg(
            '<path d="M5.125 1.375h8"/>' +
            '<path d="M3.625 4.625h11.25"/>' +
            '<rect x="1.875" y="8.125" width="15" height="10" rx="2.2"/>'
        ),

        libGrid: rowSvg(
            '<rect x="1.875" y="2.125" width="5.875" height="5.875" rx="1.6"/>' +
            '<rect x="10.875" y="2.125" width="5.875" height="5.875" rx="1.6"/>' +
            '<rect x="1.875" y="11.375" width="5.875" height="5.875" rx="1.6"/>' +
            '<rect x="10.875" y="11.375" width="5.875" height="5.875" rx="1.6"/>'
        ),

        libMonitor: rowSvg(
            '<rect x="0.875" y="2.125" width="16.5" height="11" rx="2.6"/>' +
            '<path d="M5.125 17h8"/>'
        ),

        libFolder: rowSvg(
            '<path d="M1.9 2.6H6.2Q7.15 2.6 7.75 3.4L8.3 4.2Q8.85 4.95 9.75 4.95H16.4' +
            'Q17.4 4.95 17.4 5.95V15.9Q17.4 16.9 16.4 16.9H1.9Q0.9 16.9 0.9 15.9V3.6' +
            'Q0.9 2.6 1.9 2.6Z"/>'
        ),

        rowChev: '<svg viewBox="0 0 5 8.75" fill="none" stroke="currentColor" stroke-width="1.6"' +
            ' stroke-linecap="round" stroke-linejoin="round"><path d="M0.8 0.8 4.2 4.375 0.8 7.95"/></svg>'
    };

    function rowSvg(inner) {
        return '<svg class="row-ic" viewBox="0 0 18.5 18.5" fill="none" stroke="currentColor"' +
            ' stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round">' + inner + '</svg>';
    }

    function logoMark(cls) {
        return '<img class="' + (cls || 'fn-wordmark') + '" src="wordmark.png" alt="飞牛播放器">';
    }

    function brandLockup() {
        return '<div class="brand-lockup">' + logoMark() + '</div>';
    }

    function shellHTML() {
        return '<div class="shell">' +
            '  <div class="topbar" id="topbar"></div>' +
            '  <div class="pull-ind" id="pullInd"><div class="spinner"></div></div>' +
            '  <div id="main"></div>' +
            '</div>';
    }

    function tabbarHTML() {
        var ch = '我';
        try {
            var acc = readCfg().account || '';
            if (acc.length > 0) { ch = acc.charAt(0); }
        } catch (e) { }
        return '<div class="tabbar" id="tabbar">' +
            '  <button data-tab="home" class="on">' + ICONS.home + '首页</button>' +
            '  <button data-tab="lib">' + ICONS.libTab + '媒体库</button>' +
            '  <button data-tab="me"><span class="tab-av">' + esc(ch) + '</span>我</button>' +
            '</div>';
    }

    function renderShell() {
        S.stack = [{ type: 'tab', tab: 'home' }];

        app.innerHTML = shellHTML() + tabbarHTML();

        document.getElementById('tabbar').addEventListener('click', function (e) {
            var b = e.target.closest('button');
            if (!b) { return; }
            var tab = b.getAttribute('data-tab');
            var cur = current();

            if (cur && cur.type === 'tab') { S.tabY[cur.tab] = scrollTop(); }
            S.stack = [{ type: 'tab', tab: tab }];
            renderView();
            restoreScroll(S.tabY[tab] || 0);
        });

        initPullRefresh();

        window.addEventListener('scroll', function () {
            var bar = document.getElementById('topbar');
            if (!bar || !bar.classList.contains('lib-bar')) { return; }
            bar.classList.toggle('scrolled', scrollTop() > 0);
        }, { passive: true });

        renderView();
    }

    function searchBtn() {
        return '<div class="icon-btn search" id="btnSearch">' + ICONS.search + '</div>';
    }

    function bindSearchBtn() {
        var b = document.getElementById('btnSearch');
        if (!b) { return; }
        b.addEventListener('click', function () {
            push({ type: 'tab', tab: 'search', fromTab: 'home' });
        });
    }

    function current() {
        return S.stack[S.stack.length - 1];
    }

    function push(view) {
        var cur = current();
        if (cur) { cur.scrollY = scrollTop(); }
        S.stack.push(view);
        renderView('push');
    }

    function pop() {
        if (S.stack.length > 1) {
            S.stack.pop();
            var back = current();
            renderView('pop', back ? (back.scrollY || 0) : 0);
            return true;
        }
        return false;
    }

    function restoreScroll(y) {
        window.scrollTo(0, y || 0);
        requestAnimationFrame(function () {
            window.scrollTo(0, y || 0);
            setTimeout(function () { window.scrollTo(0, y || 0); }, 100);
        });
    }

    var PAGE_ANIM_MS = 260;

    function makePageGhost(dir) {
        var old = document.querySelector('#app > .shell');
        if (!old) { return null; }

        var st = scrollTop();

        old.classList.remove('in-right', 'in-left');

        var ghost = document.createElement('div');

        ghost.className = 'page-ghost';

        var box = document.createElement('div');
        box.className = 'page-ghost-box';
        box.appendChild(old);
        ghost.appendChild(box);
        document.body.appendChild(ghost);
        box.scrollTop = st;

        app.insertAdjacentHTML('afterbegin', shellHTML());
        return ghost;
    }

    function runPageAnim(dir, ghost) {
        var shell = document.querySelector('#app > .shell');
        var cls = dir === 'push' ? 'in-right' : 'in-left';

        if (shell) { shell.classList.add(cls); }

        if (dir === 'push') {
            app.classList.add('on-top');
        } else if (ghost) {
            ghost.classList.add('on-top');
        }

        if (ghost) { ghost.classList.add(dir === 'push' ? 'go-left' : 'go-right'); }

        setTimeout(function () {
            if (shell) { shell.classList.remove(cls); }
            app.classList.remove('on-top');
            if (ghost && ghost.parentNode) { ghost.parentNode.removeChild(ghost); }
        }, PAGE_ANIM_MS + 20);
    }

    function renderView(dir, restoreY) {
        var v = current();
        var tabs = document.querySelectorAll('#tabbar button');
        var activeTab = v.type === 'tab' ? v.tab : (v.fromTab || 'home');

        if (activeTab !== 'home' && activeTab !== 'lib' && activeTab !== 'me') {
            activeTab = 'home';
        }
        Array.prototype.forEach.call(tabs, function (b) {
            b.classList.toggle('on', b.getAttribute('data-tab') === activeTab);
        });

        var stale = document.querySelector('.page-ghost');
        if (stale && stale.parentNode) { stale.parentNode.removeChild(stale); }
        app.classList.remove('on-top');

        var ghost = dir ? makePageGhost(dir) : null;

        if (v.type === 'tab') {
            if (v.tab === 'home') { renderHome(); }
            else if (v.tab === 'lib') { renderLibraryList(); }
            else if (v.tab === 'search') { renderSearch(); }
            else { renderMe(); }
        } else if (v.type === 'lib') {
            renderLibraryGrid(v.lib);
        } else if (v.type === 'detail') {
            renderDetail(v.guid, v.title, activeTab);
        } else if (v.type === 'cat') {
            renderCategory(v.cat);
        } else if (v.type === 'log') {
            renderLog(activeTab);
        } else if (v.type === 'danmu') {
            renderDanmu(activeTab);
        } else if (v.type === 'history') {
            renderHistory();
        } else if (v.type === 'libov') {
            renderLibOverview();
        } else if (v.type === 'pref') {
            renderPref();
        } else if (v.type === 'net') {
            renderNet();
        } else if (v.type === 'cache') {
            renderCache();
        } else if (v.type === 'update') {
            renderUpdate();
        } else if (v.type === 'about') {
            renderAbout();
        }

        if (dir === 'pop') { restoreScroll(restoreY); }
        else if (dir === 'push') { window.scrollTo(0, 0); }

        if (ghost) { runPageAnim(dir, ghost); }
    }

    function setTopbar(html, extraClass) {
        var bar = document.getElementById('topbar');
        if (bar) {
            bar.innerHTML = html;

            bar.className = extraClass ? ('topbar ' + extraClass) : 'topbar';
        }
    }

    var PULL_TRIGGER = 56;   
    var PULL_MAX = 96;       
    var PULL_HOLD = 44;      

    var pullInited = false;
    var pullStartY = -1;
    var pullDist = 0;
    var pullActive = false;
    var pullDragging = false;
    var pullBusy = false;

    function initPullRefresh() {
        if (pullInited) { return; }
        pullInited = true;
        document.addEventListener('touchstart', pullStart, { passive: true });
        document.addEventListener('touchmove', pullMove, { passive: false });
        document.addEventListener('touchend', pullEnd, { passive: true });
        document.addEventListener('touchcancel', pullEnd, { passive: true });
    }

    function scrollTop() {
        var se = document.scrollingElement || document.documentElement;
        return se.scrollTop || window.pageYOffset || 0;
    }

    function placeInd() {
        var ind = document.getElementById('pullInd');
        var bar = document.getElementById('topbar');
        if (ind && bar) {
            ind.style.top = Math.round(bar.getBoundingClientRect().bottom) + 'px';
        }
    }

    function pullStart(e) {
        if (pullBusy || e.touches.length !== 1 || scrollTop() > 0) {
            pullActive = false;
            return;
        }
        pullActive = true;
        pullDragging = false;
        pullStartY = e.touches[0].clientY;
        pullDist = 0;
    }

    function pullMove(e) {
        if (!pullActive || pullBusy || e.touches.length !== 1) { return; }
        var dy = e.touches[0].clientY - pullStartY;
        if (dy <= 0) {
            if (pullDragging) { pullDragging = false; pullReset(); }
            return;
        }
        if (scrollTop() > 0) {
            pullActive = false;
            pullDragging = false;
            pullReset();
            return;
        }

        pullDist = Math.min(PULL_MAX, dy * 0.5);
        if (pullDist < 4) { return; }
        pullDragging = true;
        e.preventDefault();
        var main = document.getElementById('main');
        if (main) { main.style.transform = 'translateY(' + pullDist + 'px)'; }
        var ind = document.getElementById('pullInd');
        if (ind) {
            placeInd();
            ind.style.opacity = Math.min(1, pullDist / 42);
        }
    }

    function pullEnd() {
        if (!pullActive || pullBusy) { return; }
        pullActive = false;
        if (!pullDragging) { return; }
        pullDragging = false;
        if (pullDist >= PULL_TRIGGER && canPullRefresh()) {
            pullRefresh();
        } else {
            pullReset();
        }
    }

    function pullReset() {
        pullDist = 0;
        var main = document.getElementById('main');
        if (main) {
            main.style.transition = 'transform .2s cubic-bezier(.22,.61,.36,1)';
            main.style.transform = 'translateY(0)';
            setTimeout(function () { main.style.transition = ''; }, 220);
        }
        var ind = document.getElementById('pullInd');
        if (ind) { ind.style.opacity = 0; }
    }

    function pullRefresh() {
        pullBusy = true;
        var main = document.getElementById('main');
        if (main) {
            main.style.transition = 'transform .2s cubic-bezier(.22,.61,.36,1)';
            main.style.transform = 'translateY(' + PULL_HOLD + 'px)';
        }
        var ind = document.getElementById('pullInd');
        if (ind) { ind.style.opacity = 1; }

        setTimeout(function () {
            var job = reloadCurrent() || Promise.resolve();

            var minDelay = new Promise(function (r) { setTimeout(r, 360); });
            Promise.all([job, minDelay]).then(function () {
                placeInd();
                var m = document.getElementById('main');
                if (m) {
                    m.style.transition = 'transform .2s ease';
                    m.style.transform = 'translateY(0)';
                    setTimeout(function () { m.style.transition = ''; }, 220);
                }
                var i = document.getElementById('pullInd');
                if (i) { i.style.opacity = 0; }
                pullBusy = false;
                pullDist = 0;
            });
        }, 200);
    }

    function canPullRefresh() {
        var v = current();
        if (v.type === 'tab') {
            return v.tab === 'home' || v.tab === 'lib' || v.tab === 'me';
        }
        return v.type === 'lib' || v.type === 'detail' || v.type === 'cat';
    }

    function reloadCurrent() {
        var v = current();

        function ifStill(onDone) {
            return function () {
                if (current() === v) { onDone(); }
            };
        }

        if (v.type === 'tab' && v.tab === 'home') {
            return prefetchHome().then(ifStill(renderHome));
        }
        if (v.type === 'tab' && v.tab === 'lib') {
            S.home.libs = null;
            S.libsPending = null;
            return ensureLibs().then(ifStill(renderLibraryList));
        }
        if (v.type === 'tab' && v.tab === 'me') {
            renderMe();
            return null;
        }
        if (v.type === 'lib') {
            return prefetchLibPage(v.lib).then(ifStill(function () { renderLibraryGrid(v.lib); }));
        }
        if (v.type === 'detail') {
            renderDetail(v.guid, v.title);
            return null;
        }
        if (v.type === 'cat') {
            return prefetchCat(v.cat).then(ifStill(function () { renderCategory(v.cat); }));
        }
        return null;
    }

    function fetchPlayList() {
        return api('/v/api/v1/play/list').then(function (l) {
            S.home.play = l || [];
            return S.home.play;
        }).catch(function () {
            S.home.play = [];
            return S.home.play;
        });
    }

    function fetchRow(guid) {
        return api('/v/api/v1/item/list', {
            method: 'POST',
            body: {
                ancestor_guid: guid,
                tags: { type: TYPES },
                exclude_grouped_video: 1,
                sort_column: 'create_time',
                sort_type: 'DESC',
                page_size: 16
            }
        }).then(function (res) {
            return (res && res.list) || [];
        }).catch(function () { return []; });
    }

    function prefetchHome() {
        S.libsPending = null;
        S.sumsPending = null;
        S.home = { play: null, libs: null, sums: null, rows: {} };
        S.catItems = {};
        S.searchItems = null;   

        return Promise.all([ensureLibs(), ensureSums(), fetchPlayList()]).then(function (r) {
            var libs = r[0] || [];
            return Promise.all(libs.map(function (lib) {
                return fetchRow(lib.guid).then(function (list) {
                    S.home.rows[lib.guid] = list;
                });
            }));
        });
    }

    function fetchLibItems(guid, sort, order, size) {
        return api('/v/api/v1/item/list', {
            method: 'POST',
            body: {
                ancestor_guid: guid,
                tags: { type: TYPES },
                exclude_grouped_video: 1,
                sort_column: sort,
                sort_type: order,
                page_size: size
            }
        }).then(function (res) {
            return (res && res.list) || [];
        }).catch(function () { return []; });
    }

    function prefetchLibPage(lib) {
        var st = S.libPage[lib.guid];
        var pageSize = st ? st.pageSize : 120;
        var sort = st ? st.sort : 'create_time';
        var order = st ? st.order : 'DESC';

        delete S.libPage[lib.guid];
        return fetchLibItems(lib.guid, sort, order, pageSize).then(function (items) {
            S.libPage[lib.guid] = { pageSize: pageSize, sort: sort, order: order, items: items };
        });
    }

    function prefetchCat(cat) {
        var want = CAT_TYPES[cat] || TYPES;
        var libs = S.home.libs || [];

        return Promise.all(libs.map(function (lib) {
            return api('/v/api/v1/item/list', {
                method: 'POST',
                body: {
                    ancestor_guid: lib.guid,
                    tags: { type: want },
                    exclude_grouped_video: 1,
                    sort_column: 'create_time',
                    sort_type: 'DESC',
                    page_size: 500
                }
            }).then(function (res) {
                return (res && res.list) || [];
            }).catch(function () { return []; });
        })).then(function (groups) {
            S.catItems[cat] = mergeCatItems(cat, groups);
        });
    }

    function renderHome() {
        setTopbar(brandLockup() + searchBtn());
        bindSearchBtn();

        var main = document.getElementById('main');
        main.innerHTML =
            '<div id="homeCards"></div>' +
            '<div id="homePlay"></div>' +
            '<div id="homeStats"></div>' +
            '<div id="homeLibs"></div>';

        renderLibCards();
        renderPlayList();
        renderLibStats();
        renderLibRows();
    }

    function playSub(it) {
        var t = String((it && it.type) || '');
        if (t === 'Episode') {
            var s = parseInt(it.season_number, 10) || 0;
            var e = parseInt(it.episode_number, 10) || 0;
            var out = [];
            if (s) { out.push('第' + s + '季'); }
            if (e) { out.push('第' + e + '集'); }
            return out.join(' · ');
        }
        if (t === 'Movie') { return '电影'; }
        if (t === 'TV' || t === 'Series') { return '电视剧'; }
        if (t === 'Season') {
            var sn = parseInt(it.season_number, 10) || 0;
            return sn ? ('第' + sn + '季') : '';
        }
        if (t.indexOf('Live') === 0) { return '电视直播'; }
        return '';
    }

    function renderPlayList() {
        var box = document.getElementById('homePlay');
        if (!box) { return; }
        if (S.home.play === null) {
            box.innerHTML = '<div class="section"><div class="section-head"><h2>继续观看</h2></div>' +
                '<div class="rail">' +
                '<div class="poster-card wide"><div class="ph sk"></div><div class="sk" style="height:12px;margin-top:8px"></div><div class="sk" style="height:10px;margin-top:6px;width:64%"></div></div>' +
                '<div class="poster-card wide"><div class="ph sk"></div><div class="sk" style="height:12px;margin-top:8px"></div><div class="sk" style="height:10px;margin-top:6px;width:64%"></div></div>' +
                '</div></div>';
            api('/v/api/v1/play/list').then(function (list) {
                S.home.play = list || [];
                renderPlayList();
            }).catch(function () {
                S.home.play = [];
                renderPlayList();
            });
            return;
        }
        if (!S.home.play.length) {
            box.innerHTML = '';
            return;
        }
        box.innerHTML = '<div class="section">' +
            '<div class="section-head"><h2>继续观看</h2></div>' +
            '<div class="rail">' + S.home.play.map(function (it, i) {
                var p = pct(it.ts, it.duration);
                var sub = playSub(it);

                return '<div class="poster-card wide" data-play="' + i + '">' +
                    '<div class="ph">' + imgTag(it.poster || it.posters, '', 400) +
                    (p > 0 ? '<div class="progress-line"><i style="width:' + p.toFixed(1) + '%"></i></div>' : '') +
                    '</div>' +
                    '<div class="name">' + esc(it.tv_title || it.title || '') + '</div>' +
                    (sub ? '<div class="sub">' + esc(sub) + '</div>' : '') +
                    '</div>';
            }).join('') + '</div></div>';

        box.querySelector('.rail').addEventListener('click', function (e) {
            var card = e.target.closest('[data-play]');
            if (!card) { return; }
            var it = S.home.play[parseInt(card.getAttribute('data-play'), 10)];
            if (!it) { return; }
            playItem(it.guid, it.title || it.tv_title, it.parent_guid || it.guid);
        });
    }

    function ensureLibs() {
        if (S.home.libs) { return Promise.resolve(S.home.libs); }
        if (!S.libsPending) {
            S.libsPending = api('/v/api/v1/mediadb/list').then(function (libs) {
                S.home.libs = libs || [];
                S.libsPending = null;
                return S.home.libs;
            }).catch(function () {
                S.home.libs = [];
                S.libsPending = null;
                return S.home.libs;
            });
        }
        return S.libsPending;
    }

    function renderLibCards() {
        var box = document.getElementById('homeCards');
        if (!box) { return; }
        if (S.home.libs === null) {
            box.innerHTML = '<div class="lib-rail">' +
                '<div class="lib-card sk"></div>' +
                '<div class="lib-card sk"></div>' +
                '<div class="lib-card sk"></div>' +
                '</div>';
            ensureLibs().then(renderLibCards);
            return;
        }
        if (!S.home.libs.length) {
            box.innerHTML = '';
            return;
        }
        box.innerHTML = '<div class="lib-rail">' + S.home.libs.map(function (lib, i) {
            var shots = libShots(lib);
            return '<div class="lib-card" data-lib="' + i + '">' +
                (shots
                    ? '<div class="lib-shots">' + shots + '</div>' +
                      '<div class="lib-ghost">' + shots + '</div>'
                    : '<div class="lib-ph">' + ICONS.film + '</div>') +
                '<div class="lib-scrim"></div>' +
                libProgress(lib) +
                '<div class="lib-name">' + esc(lib.title || '媒体库') + '</div>' +
                '</div>';
        }).join('') + '</div>';

        if (box.getAttribute('data-bound') !== '1') {
            box.setAttribute('data-bound', '1');
            box.addEventListener('click', function (e) {
                var card = e.target.closest('[data-lib]');
                if (!card) { return; }
                var lib = S.home.libs[parseInt(card.getAttribute('data-lib'), 10)];
                if (lib) { push({ type: 'lib', lib: lib, fromTab: 'home' }); }
            });
        }
    }

    function ensureSums() {
        if (S.home.sums) { return Promise.resolve(S.home.sums); }
        if (!S.sumsPending) {
            S.sumsPending = api('/v/api/v1/mediadb/sum').then(function (m) {
                S.home.sums = toSumMap(m);
                S.sumsPending = null;
                return S.home.sums;
            }).catch(function () {
                S.home.sums = {};
                S.sumsPending = null;
                return S.home.sums;
            });
        }
        return S.sumsPending;
    }

    function toSumMap(m) {
        if (!m) { return {}; }
        if (Object.prototype.toString.call(m) === '[object Array]') {
            var o = {};
            m.forEach(function (x) {
                if (x && x.guid != null) {
                    o[x.guid] = x.count != null ? x.count : (x.num != null ? x.num : x.sum);
                }
            });
            return o;
        }
        return m;
    }

    function renderLibStats() {
        var box = document.getElementById('homeStats');
        if (!box) { return; }
        if (S.home.libs === null || S.home.sums === null) {
            box.innerHTML = '<div class="stat-rail">' +
                '<div class="stat-card sk"></div>' +
                '<div class="stat-card sk"></div>' +
                '<div class="stat-card sk"></div>' +
                '</div>';
            Promise.all([ensureLibs(), ensureSums()]).then(renderLibStats);
            return;
        }

        var cnt = sumCounts();
        var all = cnt.all;
        if (!all) { box.innerHTML = ''; return; }

        var cards = [
            ['all', '全部', all],
            ['movie', '电影', cnt.movie],
            ['tv', '电视节目', cnt.tv],
            ['live', '电视直播', cnt.live],
            ['other', '其他', cnt.other]
        ];

        box.innerHTML = '<div class="stat-rail">' + cards.map(function (c) {
            var icon = ICONS.film;
            if (c[0] === 'all') { icon = ICONS.lib; }
            else if (c[0] === 'tv' || c[0] === 'live') { icon = ICONS.tv; }
            return '<div class="stat-card ' + c[0] + '" data-cat="' + c[0] + '">' + icon +
                '<div class="stat-name">' + c[1] + '</div>' +
                '<div class="stat-num">' + c[2] + '</div>' +
                '</div>';
        }).join('') + '</div>';

        if (box.getAttribute('data-bound') !== '1') {
            box.setAttribute('data-bound', '1');
            box.addEventListener('click', function (e) {
                var card = e.target.closest('[data-cat]');
                if (!card) { return; }
                push({ type: 'cat', cat: card.getAttribute('data-cat'), fromTab: 'home' });
            });
        }
    }

    var CAT_TYPES = {
        movie: ['Movie'],
        tv: ['TV'],
        live: ['Live', 'LiveTV', 'LiveMedia']
    };
    var CAT_TITLES = {
        all: '全部', movie: '电影', tv: '电视节目', live: '电视直播', other: '其他'
    };

    function itemCat(it) {
        var t = String((it && it.type) || '').toLowerCase();
        if (t.indexOf('live') >= 0) { return 'live'; }
        if (t === 'movie') { return 'movie'; }
        if (t === 'tv' || t === 'series' || t === 'season') { return 'tv'; }
        return 'other';
    }

    function renderCategory(cat) {
        setTopbar(
            '<div class="icon-btn" id="btnBack">' + ICONS.back + '</div>' +
            '<div class="t-title">' + (CAT_TITLES[cat] || '全部') + '</div>'
        );
        document.getElementById('btnBack').addEventListener('click', function () { pop(); });

        var main = document.getElementById('main');

        main.innerHTML = '<div class="grid" id="catGrid">' + LOADING_CELL + '</div>';
        var grid = document.getElementById('catGrid');

        if (S.home.libs === null) {
            ensureLibs().then(function () { renderCategory(cat); });
            return;
        }
        if (!S.home.libs.length) {
            grid.innerHTML = '<div class="empty" style="grid-column:1/-1">还没有媒体库</div>';
            return;
        }

        if (S.catItems[cat]) {
            paintCatGrid(grid, S.catItems[cat]);
            return;
        }

        var want = CAT_TYPES[cat] || TYPES;

        var jobs = S.home.libs.map(function (lib) {
            return api('/v/api/v1/item/list', {
                method: 'POST',
                body: {
                    ancestor_guid: lib.guid,
                    tags: { type: want },
                    exclude_grouped_video: 1,
                    sort_column: 'create_time',
                    sort_type: 'DESC',
                    page_size: 500
                }
            }).then(function (res) {
                return (res && res.list) || [];
            }).catch(function () { return []; });
        });

        Promise.all(jobs).then(function (groups) {
            var items = mergeCatItems(cat, groups);
            S.catItems[cat] = items;
            paintCatGrid(grid, items);
        });
    }

    function mergeCatItems(cat, groups) {
        var items = [];
        var seen = {};
        groups.forEach(function (g) {
            g.forEach(function (it) {
                if (!it || !it.guid || seen[it.guid]) { return; }
                seen[it.guid] = 1;
                items.push(it);
            });
        });

        if (cat === 'other') {
            items = items.filter(function (it) { return itemCat(it) === 'other'; });
        }
        items.sort(function (a, b) {
            return (Number(b.create_time) || 0) - (Number(a.create_time) || 0);
        });
        return items;
    }

    function paintCatGrid(grid, items) {
        if (!grid) { return; }
        if (!items.length) {
            grid.innerHTML = '<div class="empty" style="grid-column:1/-1">这个分类下还没有内容</div>';
            return;
        }
        grid.innerHTML = items.map(function (it) {
            var watched = it.watched || it.is_watched;
            var p = pct(it.watched_ts || it.ts, it.duration);
            return '<div class="poster-card" data-item="' + esc(it.guid) + '" data-title="' + esc(it.title) + '">' +
                '<div class="ph">' + imgTag(it.poster || it.posters, '', 300) +
                (watched ? '<div class="badge">✓ 已看</div>' : '') +
                (p > 0 && !watched ? '<div class="progress-line"><i style="width:' + p.toFixed(1) + '%"></i></div>' : '') +
                '</div>' +
                '<div class="name">' + esc(it.title || '') + '</div>' + yearLine(it) +
                '</div>';
        }).join('');

        grid.addEventListener('click', function (e) {
            var card = e.target.closest('[data-item]');
            if (!card) { return; }
            openDetail(card.getAttribute('data-item'), card.getAttribute('data-title'));
        });
    }

    function renderLibRows() {
        var box = document.getElementById('homeLibs');
        if (!box) { return; }
        if (S.home.libs === null) {
            box.innerHTML = '<div class="section"><div class="section-head"><h2>媒体库</h2></div>' +
                '<div class="rail">' +
                '<div class="poster-card"><div class="ph sk"></div></div>' +
                '<div class="poster-card"><div class="ph sk"></div></div>' +
                '<div class="poster-card"><div class="ph sk"></div></div>' +
                '<div class="poster-card"><div class="ph sk"></div></div>' +
                '</div></div>';
            ensureLibs().then(renderLibRows);
            return;
        }
        if (!S.home.libs.length) {
            box.innerHTML = '<div class="empty">没有找到媒体库<br>请确认飞牛影视已添加媒体目录</div>';
            return;
        }

        box.innerHTML = S.home.libs.map(function (lib) {            return '<div class="section" data-lib-section="' + esc(lib.guid) + '">' +
                '<div class="section-head">' +

                '<h2 class="head-link" data-lib-open="' + esc(lib.guid) + '">' +
                esc(lib.title || '媒体库') + ICONS.chev + '</h2>' +
                '</div>' +
                '<div class="rail" id="row-' + esc(lib.guid) + '">' +
                '<div class="poster-card"><div class="ph sk"></div></div>' +
                '<div class="poster-card"><div class="ph sk"></div></div>' +
                '<div class="poster-card"><div class="ph sk"></div></div>' +
                '</div></div>';
        }).join('');

        if (box.getAttribute('data-bound') !== '1') {
            box.setAttribute('data-bound', '1');
            box.addEventListener('click', onLibBoxClick);
        }

        S.home.libs.forEach(function (lib) { loadRow(lib); });
    }

    function onLibBoxClick(e) {
        var box = document.getElementById('homeLibs');
        var openAll = e.target.closest('[data-lib-open]');
        if (openAll) {
            var g = openAll.getAttribute('data-lib-open');
            var lib = (S.home.libs || []).filter(function (l) { return l.guid === g; })[0];
            if (lib) { push({ type: 'lib', lib: lib, fromTab: 'home' }); }
            return;
        }
        var card = e.target.closest('[data-item]');
        if (card) {
            openDetail(card.getAttribute('data-item'), card.getAttribute('data-title'));
        }
    }

    function loadRow(lib) {
        var cached = S.home.rows && S.home.rows[lib.guid];
        if (cached) {
            paintRow(lib, cached);
            return;
        }
        fetchRow(lib.guid).then(function (list) {
            if (!S.home.rows) { S.home.rows = {}; }
            S.home.rows[lib.guid] = list;
            paintRow(lib, list);
        });
    }

    function paintRow(lib, list) {
        var el = document.getElementById('row-' + lib.guid);
        if (!el) { return; }
        if (!list.length) {
            el.innerHTML = '<div class="empty" style="padding:20px">这个库里还没有内容</div>';
            return;
        }
        el.innerHTML = list.map(function (it) {
            return '<div class="poster-card" data-item="' + esc(it.guid) + '" data-title="' + esc(it.title) + '">' +
                '<div class="ph">' + imgTag(it.poster || it.posters, '', 300) + '</div>' +
                '<div class="name">' + esc(it.title || '') + '</div>' + yearLine(it) +
                '</div>';
        }).join('');
    }

    function libShots(lib) {
        var list = [];
        if (lib.posters && lib.posters.length) {
            list = lib.posters.slice(0, 3);
        } else if (lib.poster) {
            list = [lib.poster];
        }
        return list.map(function (p) { return imgTag(p, '', 300); }).join('');
    }

    function libProgress(lib) {
        var p = parseFloat(lib.progress || lib.scan_progress || lib.refresh_progress || 0);
        if (!(p > 0 && p <= 100)) { return ''; }
        var r = 26;
        var c = 2 * Math.PI * r;
        var off = c * (1 - p / 100);
        return '<div class="lib-ring">' +
            '<svg viewBox="0 0 64 64">' +
            '<circle class="ring-bg" cx="32" cy="32" r="' + r + '"/>' +
            '<circle class="ring-fg" cx="32" cy="32" r="' + r + '"' +
            ' stroke-dasharray="' + c.toFixed(1) + '"' +
            ' stroke-dashoffset="' + off.toFixed(1) + '"/>' +
            '</svg>' +
            '<span>' + Math.round(p) + '%</span>' +
            '</div>';
    }

    function sumCounts() {
        var sums = S.home.sums || {};
        var all = parseInt(sums.total, 10);
        if (!(all >= 0)) {
            all = 0;
            (S.home.libs || []).forEach(function (lib) {
                all += parseInt(sums[lib.guid] || 0, 10) || 0;
            });
        }
        var movie = parseInt(sums.movie, 10) || 0;
        var tv = parseInt(sums.tv, 10) || 0;
        var live = parseInt(sums.live, 10) || 0;
        return {
            all: all,
            movie: movie,
            tv: tv,
            live: live,

            other: Math.max(0, all - movie - tv - live)
        };
    }

    function libRowIcon(lib) {
        var c = String((lib && (lib.category || lib.mdb_category)) || '').toLowerCase();
        if (c.indexOf('movie') >= 0) { return ICONS.libFilm; }
        if (c.indexOf('tv') >= 0 || c.indexOf('series') >= 0) { return ICONS.libTv; }
        if (c.indexOf('mix') >= 0 || c.indexOf('anime') >= 0 || c.indexOf('cartoon') >= 0) { return ICONS.libStack; }
        if (c.indexOf('live') >= 0) { return ICONS.libMonitor; }
        return ICONS.libFolder;
    }

    function libRow(attr, icon, name, count) {
        return '<div class="medlib-row" ' + attr + '>' +
            '<span class="medlib-row-icon">' + icon + '</span>' +
            '<span class="medlib-row-name">' + esc(name) + '</span>' +
            '<span class="medlib-row-count">' + count + '</span>' +
            '<span class="medlib-row-arrow">' + ICONS.rowChev + '</span>' +
            '</div>';
    }

    var CAT_ORDER = ['all', 'movie', 'tv', 'live', 'other'];
    var CAT_ICONS = {
        all: 'libGrid', movie: 'libFilm', tv: 'libTv', live: 'libMonitor', other: 'libFolder'
    };

    function renderLibraryList() {
        setTopbar('<div class="t-title center">媒体库</div>');

        document.getElementById('topbar').classList.add('lib-bar');

        var main = document.getElementById('main');
        main.innerHTML = '<div class="empty"><div class="spinner" style="margin:0 auto 14px"></div>加载中…</div>';

        Promise.all([ensureLibs(), ensureSums()]).then(function (r) {
            var libs = r[0] || [];
            var sums = r[1] || {};

            if (!libs.length) {
                main.innerHTML = '<div class="empty">没有找到媒体库</div>';
                return;
            }

            var html = '<div class="medlib-group">' +
                '<div class="medlib-label">媒体库</div>' +
                '<div class="medlib-card">' +
                libs.map(function (lib, i) {
                    var n = parseInt(sums[lib.guid], 10);
                    return libRow('data-lib="' + i + '"', libRowIcon(lib),
                        lib.title || '媒体库', n >= 0 ? n : '');
                }).join('') +
                '</div></div>';

            var c = sumCounts();
            html += '<div class="medlib-group">' +
                '<div class="medlib-label">分类</div>' +
                '<div class="medlib-card">' +
                CAT_ORDER.map(function (k) {
                    return libRow('data-cat="' + k + '"', ICONS[CAT_ICONS[k]], CAT_TITLES[k], c[k]);
                }).join('') +
                '</div></div>';

            main.innerHTML = '<div class="medlib-groups" id="libGroups">' + html + '</div>';

            document.getElementById('libGroups').addEventListener('click', function (e) {
                var row = e.target.closest('[data-lib],[data-cat]');
                if (!row) { return; }
                if (row.hasAttribute('data-cat')) {
                    push({ type: 'cat', cat: row.getAttribute('data-cat'), fromTab: 'lib' });
                    return;
                }
                var lib = libs[parseInt(row.getAttribute('data-lib'), 10)];
                if (lib) { push({ type: 'lib', lib: lib, fromTab: 'lib' }); }
            });
        }).catch(function (err) {
            main.innerHTML = '<div class="empty">' + esc(err.message || '加载失败') + '</div>';
        });
    }

    function renderLibraryGrid(lib) {
        var state = S.libPage[lib.guid] || { pageSize: 120, sort: 'create_time', order: 'DESC', items: null };
        S.libPage[lib.guid] = state;

        setTopbar(
            '<div class="icon-btn" id="btnBack">' + ICONS.back + '</div>' +
            '<div class="t-title">' + esc(lib.title || '媒体库') + '</div>' +
            '<div class="icon-btn" id="btnSort">' + ICONS.sort + '</div>'
        );
        document.getElementById('btnBack').addEventListener('click', function () { pop(); });
        document.getElementById('btnSort').addEventListener('click', function () {
            state.sort = state.sort === 'create_time' ? 'sort_title' : (state.sort === 'sort_title' ? 'vote_average' : 'create_time');
            state.order = state.sort === 'sort_title' ? 'ASC' : 'DESC';
            state.items = null;
            renderLibraryGrid(lib);
            toast('排序：' + (state.sort === 'sort_title' ? '标题' : (state.sort === 'vote_average' ? '评分' : '添加时间')));
        });

        var main = document.getElementById('main');
        main.innerHTML = '<div class="grid" id="libGrid"></div>' +
            '<div id="libMore" style="text-align:center;padding:0 0 28px"></div>';

        var grid = document.getElementById('libGrid');

        function draw() {
            var items = state.items || [];
            if (!items.length) {
                grid.innerHTML = '<div class="empty" style="grid-column:1/-1">这个库还没有内容</div>';
                return;
            }
            grid.innerHTML = items.map(function (it) {
                var watched = it.watched || it.is_watched;
                var p = pct(it.watched_ts || it.ts, it.duration);
                return '<div class="poster-card" data-item="' + esc(it.guid) + '" data-title="' + esc(it.title) + '">' +
                    '<div class="ph">' + imgTag(it.poster || it.posters, '', 300) +
                    (watched ? '<div class="badge">✓ 已看</div>' : '') +
                    (p > 0 && !watched ? '<div class="progress-line"><i style="width:' + p.toFixed(1) + '%"></i></div>' : '') +
                    '</div>' +
                    '<div class="name">' + esc(it.title || '') + '</div>' + yearLine(it) +
                    '</div>';
            }).join('');

            var more = document.getElementById('libMore');
            if (items.length >= state.pageSize) {
                more.innerHTML = '<button class="btn ghost" id="btnMore">加载更多</button>';
                document.getElementById('btnMore').addEventListener('click', function () {
                    state.pageSize += 120;
                    state.items = null;
                    load();
                });
            } else {
                more.innerHTML = '';
            }
        }

        function load() {
            if (state.items) { draw(); return; }
            grid.innerHTML = LOADING_CELL;
            api('/v/api/v1/item/list', {
                method: 'POST',
                body: {
                    ancestor_guid: lib.guid,
                    tags: { type: TYPES },
                    exclude_grouped_video: 1,
                    sort_column: state.sort,
                    sort_type: state.order,
                    page_size: state.pageSize
                }
            }).then(function (res) {
                state.items = (res && res.list) || [];
                draw();
            }).catch(function (err) {
                grid.innerHTML = '<div class="empty" style="grid-column:1/-1">' + esc(err.message || '加载失败') + '</div>';
            });
        }

        grid.addEventListener('click', function (e) {
            var card = e.target.closest('[data-item]');
            if (!card) { return; }
            openDetail(card.getAttribute('data-item'), card.getAttribute('data-title'));
        });

        load();
    }

    function renderSearch() {
        setTopbar(
            '<div class="icon-btn" id="btnBack">' + ICONS.back + '</div>' +
            '<div class="t-title">搜索</div>'
        );
        document.getElementById('btnBack').addEventListener('click', function () {
            if (!pop()) {
                S.stack = [{ type: 'tab', tab: 'home' }];
                renderView();
            }
        });
        var main = document.getElementById('main');
        main.innerHTML =
            '<div style="padding:8px 16px 14px">' +
            '<input id="kw" placeholder="搜索影片名称" style="width:100%;height:46px;padding:0 14px;border-radius:12px;background:#2e2e34;color:#f4f4f6;font-size:15px;border:1px solid transparent">' +
            '</div>' +
            '<div id="searchResult"></div>';

        var input = document.getElementById('kw');
        var timer = null;
        input.addEventListener('input', function () {
            clearTimeout(timer);
            var kw = input.value.trim();
            timer = setTimeout(function () { runSearch(kw); }, 320);
        });
        input.focus();
    }

    function runSearch(kw) {
        var box = document.getElementById('searchResult');
        if (!box) { return; }
        if (!kw) { box.innerHTML = ''; return; }

        if (!S.searchItems) {
            box.innerHTML = '<div class="empty"><div class="spinner" style="margin:0 auto 14px"></div>正在加载媒体库索引…</div>';
            loadSearchIndex().then(function () {
                runSearch(kw);
            }).catch(function (err) {
                box.innerHTML = '<div class="empty">' + esc(err.message || '加载失败') + '</div>';
            });
            return;
        }

        var lower = kw.toLowerCase();
        var hits = S.searchItems.filter(function (it) {
            var t = (it.title || '') + ' ' + (it.tv_title || '');
            return t.toLowerCase().indexOf(lower) >= 0;
        }).slice(0, 120);

        if (!hits.length) {
            box.innerHTML = '<div class="empty">没有找到「' + esc(kw) + '」</div>';
            return;
        }
        box.innerHTML = '<div class="grid">' + hits.map(function (it) {
            return '<div class="poster-card" data-item="' + esc(it.guid) + '" data-title="' + esc(it.title) + '">' +
                '<div class="ph">' + imgTag(it.poster || it.posters, '', 300) + '</div>' +
                '<div class="name">' + esc(it.title || '') + '</div>' + yearLine(it) +
                '</div>';
        }).join('') + '</div>';

        box.querySelector('.grid').addEventListener('click', function (e) {
            var card = e.target.closest('[data-item]');
            if (!card) { return; }
            openDetail(card.getAttribute('data-item'), card.getAttribute('data-title'));
        });
    }

    function loadSearchIndex() {
        var libs = S.home.libs || [];
        if (!libs.length) {
            return api('/v/api/v1/mediadb/list').then(function (l) {
                S.home.libs = l || [];
                return S.home.libs;
            }).then(function (list) { return list; }).then(collect);
        }
        return collect(libs);

        function collect(list) {
            var jobs = list.map(function (lib) {
                return api('/v/api/v1/item/list', {
                    method: 'POST',
                    body: {
                        ancestor_guid: lib.guid,
                        tags: { type: TYPES },
                        exclude_grouped_video: 1,
                        sort_column: 'sort_title',
                        sort_type: 'ASC',
                        page_size: 400
                    }
                }).then(function (res) {
                    return (res && res.list) || [];
                }).catch(function () { return []; });
            });
            return Promise.all(jobs).then(function (groups) {
                var out = [];
                groups.forEach(function (g) { out = out.concat(g); });
                S.searchItems = out;
            });
        }
    }

    function openDetail(guid, title) {
        push({ type: 'detail', guid: guid, title: title || '', fromTab: current().tab || 'home' });
    }

    function renderDetail(guid, title) {
        setTopbar(
            '<div class="icon-btn" id="btnBack">' + ICONS.back + '</div>' +
            '<div class="t-title">' + esc(title || '详情') + '</div>',

            'over'
        );
        document.getElementById('btnBack').addEventListener('click', function () { pop(); });

        var main = document.getElementById('main');
        main.innerHTML = '<div class="empty"><div class="spinner" style="margin:0 auto 14px"></div>加载中…</div>';

        var cached = S.detail[guid];
        if (cached) { paintDetail(cached); return; }

        loadDetail(guid).then(function (data) {
            S.detail[guid] = data;
            paintDetail(data);
        }).catch(function (err) {
            main.innerHTML = '<div class="empty">' + esc(err.message || '加载失败') + '</div>';
        });
    }

    function fetchSeasonEps(seasonGuid) {
        if (S.seasonEps[seasonGuid]) { return Promise.resolve(S.seasonEps[seasonGuid]); }
        return api('/v/api/v1/episode/list/' + seasonGuid).then(function (list) {
            S.seasonEps[seasonGuid] = list || [];
            return S.seasonEps[seasonGuid];
        }).catch(function () {
            S.seasonEps[seasonGuid] = [];
            return [];
        });
    }

    function seasonEpCount(s) {
        return parseInt(s.local_number_of_episodes || s.episode_number || 0, 10) || 0;
    }

    function seasonName(s) {
        var t = String(s.title || '');
        if (/^第\s*\d+\s*季$/.test(t)) { return t.replace(/\s+/g, ''); }
        return t || ('第 ' + (s.season_number || 0) + ' 季');
    }

    function pickSeason(seasons) {
        var best = 0;
        for (var i = 0; i < seasons.length; i++) {
            if (Number(seasons[i].season_number) === 1) { return i; }
        }
        for (var j = 1; j < seasons.length; j++) {
            if (seasonEpCount(seasons[j]) > seasonEpCount(seasons[best])) { best = j; }
        }
        return best;
    }

    function loadDetail(guid) {
        return api('/v/api/v1/item/' + guid).then(function (item) {
            item = item || {};
            var data = { item: item, seasons: [], seasonIdx: 0, episodes: [] };

            if (item.type !== 'TV' && item.type !== 'Series') {
                var single = item.type === 'Season' || item.type === 'Directory' ||
                    (parseInt(item.number_of_episodes, 10) || 0) > 1;
                if (!single) {
                    data.episodes = [{
                        guid: guid,
                        title: item.title || '',
                        episode_number: 0,
                        duration: item.duration || 0
                    }];
                    return data;
                }
                return fetchSeasonEps(guid).then(function (eps) {
                    data.episodes = eps;
                    return data;
                });
            }

            return api('/v/api/v1/season/list/' + guid).then(function (ss) {
                data.seasons = ss || [];
                if (!data.seasons.length) {
                    return fetchSeasonEps(guid).then(function (eps) {
                        data.episodes = eps;
                        return data;
                    });
                }
                data.seasonIdx = pickSeason(data.seasons);
                return fetchSeasonEps(data.seasons[data.seasonIdx].guid).then(function (eps) {
                    data.episodes = eps;
                    return data;
                });
            });
        });
    }

    function epCells(eps) {
        return eps.map(function (e, i) {
            var num = e.episode_number || (i + 1);
            var w = pct(e.watched_ts || e.ts, e.duration);
            return '<div class="ep" data-ep="' + i + '">' + esc(num) +
                (w > 0 ? '<div class="w" style="width:' + w.toFixed(0) + '%"></div>' : '') +
                '</div>';
        }).join('');
    }

    function seasonCard(s, i, on) {
        var n = seasonEpCount(s);
        var year = String(s.air_date || s.release_date || '').slice(0, 4);
        var meta = [];
        if (n) { meta.push('共' + n + '集'); }
        if (year) { meta.push(year); }
        return '<div class="poster-card season-card' + (on ? ' on' : '') + '" data-season="' + i + '">' +
            '<div class="ph">' + imgTag(s.posters || s.poster, '', 300) + '</div>' +
            '<div class="name">' + esc(seasonName(s)) + '</div>' +
            (meta.length ? '<div class="sub">' + esc(meta.join(' · ')) + '</div>' : '') +
            '</div>';
    }

    function switchSeason(data, idx) {
        var s = data.seasons[idx];
        if (!s) { return; }
        data.seasonIdx = idx;

        var grid = document.getElementById('epList');
        if (grid) { grid.innerHTML = '<div class="ep-loading">加载中…</div>'; }

        fetchSeasonEps(s.guid).then(function (eps) {
            if (data.seasonIdx !== idx) { return; }   
            data.episodes = eps;

            var g = document.getElementById('epList');
            if (g) { g.innerHTML = epCells(eps); }

            var t = document.getElementById('epTitle');
            if (t && data.seasons.length > 1) { t.textContent = '选集 · ' + seasonName(s); }

            var sub = document.getElementById('metaSub');
            if (sub) { sub.innerHTML = subLine(data); }

            var rail = document.getElementById('seasonRail');
            if (rail) {
                Array.prototype.forEach.call(rail.children, function (c, i) {
                    if (i === idx) { c.classList.add('on'); } else { c.classList.remove('on'); }
                });
            }
        });
    }

    function subLine(data) {
        var item = data.item || {};
        var eps = data.episodes || [];
        var out = [];
        if (item.vote_average && parseFloat(item.vote_average) > 0) {
            out.push('<span class="score">★ ' + parseFloat(item.vote_average).toFixed(1) + '</span>');
        }
        var year = String(item.air_date || item.release_date || item.first_air_date || '').slice(0, 4);
        if (year) { out.push(esc(year)); }
        if (item.runtime) { out.push(esc(item.runtime) + ' 分钟'); }

        var nSeason = parseInt(item.local_number_of_seasons || item.number_of_seasons || 0, 10) || 0;
        if (data.seasons.length > 1) { nSeason = data.seasons.length; }
        if (nSeason >= 1) { out.push(nSeason + ' 季'); }
        if (eps.length > 1) { out.push(eps.length + ' 集'); }
        if (item.type) { out.push(esc(item.type)); }
        return out.join(' · ');
    }

    function paintDetail(data) {
        var item = data.item || {};
        var eps = data.episodes || [];
        var main = document.getElementById('main');
        var title = item.title || item.tv_title || '';
        setTopbar(
            '<div class="icon-btn" id="btnBack">' + ICONS.back + '</div>' +
            '<div class="t-title">' + esc(title || '详情') + '</div>',
            'over'
        );
        document.getElementById('btnBack').addEventListener('click', function () { pop(); });

        var backdrop = item.backdrops || item.still_path || item.posters || item.poster;
        var poster = item.posters || item.poster;

        var seasonHtml = '';
        if (data.seasons.length > 1) {
            seasonHtml = '<div class="section"><div class="section-head"><h2>共' +
                data.seasons.length + '季</h2></div>' +
                '<div class="rail" id="seasonRail">' + data.seasons.map(function (s, i) {
                    return seasonCard(s, i, i === data.seasonIdx);
                }).join('') + '</div></div>';
        }

        var epHtml = '';
        if (eps.length > 1 || data.seasons.length > 1) {
            var epTitle = '选集';
            if (data.seasons.length > 1) {
                epTitle += ' · ' + seasonName(data.seasons[data.seasonIdx] || {});
            }
            epHtml = '<div class="section"><div class="section-head"><h2 id="epTitle">' +
                esc(epTitle) + '</h2></div>' +
                '<div class="ep-list" id="epList">' + epCells(eps) + '</div></div>';
        }

        main.innerHTML =
            '<div class="detail-backdrop">' + imgTag(backdrop, '', 900) + '</div>' +
            '<div class="detail-head">' +
            '  <div class="cover">' + imgTag(poster, '', 300) + '</div>' +
            '  <div class="meta">' +
            '    <h1>' + esc(title) + '</h1>' +
            '    <div class="sub" id="metaSub">' + subLine(data) + '</div>' +
            '  </div>' +
            '</div>' +
            '<div class="detail-actions">' +
            '  <button class="btn" id="btnPlay" style="flex:1">▶ 立即播放</button>' +
            '</div>' +
            (item.overview ? '<div class="overview clamp" id="ov">' + esc(item.overview) + '</div>' +
                '<div class="overview-more" id="ovMore">展开简介</div>' : '') +
            seasonHtml +
            epHtml;

        var play = document.getElementById('btnPlay');
        play.addEventListener('click', function () {
            var cur = data.episodes || [];
            if (!cur.length) {
                playItem(item.guid, title, item.guid);
                return;
            }

            var idx = 0;
            for (var i = 0; i < cur.length; i++) {
                if (cur[i].watched_ts > 5) { idx = i; break; }
            }
            playEpisode(data, idx);
        });

        var seasonRail = document.getElementById('seasonRail');
        if (seasonRail) {
            seasonRail.addEventListener('click', function (e) {
                var card = e.target.closest('[data-season]');
                if (!card) { return; }
                var idx = parseInt(card.getAttribute('data-season'), 10);
                if (idx === data.seasonIdx) { return; }
                switchSeason(data, idx);
            });
        }

        var ov = document.getElementById('ov');
        var ovMore = document.getElementById('ovMore');
        if (ov && ovMore) {
            if (ov.scrollHeight <= ov.clientHeight + 4) {
                ovMore.classList.add('hidden');
            }
            ovMore.addEventListener('click', function () {
                var clamped = ov.classList.toggle('clamp');
                ovMore.textContent = clamped ? '展开简介' : '收起';
            });
        }

        var epList = document.getElementById('epList');
        if (epList) {
            epList.addEventListener('click', function (e) {
                var cell = e.target.closest('[data-ep]');
                if (!cell) { return; }
                playEpisode(data, parseInt(cell.getAttribute('data-ep'), 10));
            });
        }
    }

    function playEpisode(data, index) {
        var eps = data.episodes || [];
        var ep = eps[index];
        if (!ep) { return; }
        var seriesTitle = (data.item && (data.item.title || data.item.tv_title)) || '';
        var season = data.seasons && data.seasons[data.seasonIdx];
        var itemGuid = (data.item && data.item.guid) || ep.guid;
        playItem(ep.guid, seriesTitle, itemGuid, {
            episodes: eps,
            index: index,
            epTitle: ep.title,
            seasonGuid: (season && season.guid) || itemGuid
        });
    }

    function playItem(itemGuid, title, seriesGuid, ctx) {
        S.lastPlay = { itemGuid: itemGuid, title: title, seriesGuid: seriesGuid, ctx: ctx };
        if (!(window.Native && window.Native.playNative)) {
            return playWithWeb(itemGuid, title, seriesGuid, ctx);
        }

        fetchCloudStream(itemGuid).then(function (r) {
            if (!r) {
                return playNativeOrWeb(itemGuid, title, seriesGuid, ctx);
            }
            return playCloudDirect(itemGuid, title, seriesGuid, ctx, r);
        }).catch(function () {
            playNativeOrWeb(itemGuid, title, seriesGuid, ctx);
        });
    }

    function playNativeOrWeb(itemGuid, title, seriesGuid, ctx, cloud) {
        if (!preferTranscode()) {
            return playWithNative(itemGuid, title, seriesGuid, ctx, cloud);
        }
        return playWithWeb(itemGuid, title, seriesGuid, ctx);
    }

    function preferTranscode() {
        try {
            return localStorage.getItem('preferTranscode') === '1';
        } catch (e) {
            return false;
        }
    }

    var CLOUD_NAMES = { 1: '阿里云盘', 2: '百度网盘', 3: '115', 4: '夸克', 5: '天翼云盘' };

    function cloudInfo(stream) {
        var c = stream && stream.cloud_storage_info;
        var links = (stream && stream.direct_link_qualities) || [];
        if (!c || !links.length) { return null; }
        return {
            type: c.cloud_storage_type,
            name: CLOUD_NAMES[c.cloud_storage_type] || '网盘',
            nick: c.cloud_nick_name || '',
            vip: !!c.is_vip,

            hdr: (stream.header && typeof stream.header === 'object') ? stream.header : {},

            ua: ((stream.header && stream.header['User-Agent']) || [])[0] || '',
            links: links,
            video: stream.video_stream || {},
            audio: (stream.audio_streams || [])[0] || {}
        };
    }

    function pseudoIp(seed) {
        var s = String(seed || 'fntv');
        var h1 = 0x811c9dc5, h2 = 0x01000193;
        for (var i = 0; i < s.length; i++) {
            var c = s.charCodeAt(i);
            h1 = Math.imul(h1 ^ c, 16777619) >>> 0;
            h2 = Math.imul(h2 + c * (i + 7), 2654435761) >>> 0;
        }
        function hex8(n) { return ('00000000' + n.toString(16)).slice(-8); }

        var h3 = Math.imul(h1 ^ h2, 2246822519) >>> 0;
        var h4 = Math.imul(h2 ^ (h1 >>> 13), 3266489917) >>> 0;
        return hex8(h1) + hex8(h2) + hex8(h3) + hex8(h4);
    }

    function fetchCloudStream(itemGuid) {
        return api('/v/api/v1/play/info', { method: 'POST', body: { item_guid: itemGuid } })
            .then(function (info) {
                if (!info || !info.media_guid) { return null; }
                return api('/v/api/v1/stream', {
                    method: 'POST',
                    body: {
                        header: { user_agent: ['trim_player'] },
                        level: 1,
                        media_guid: info.media_guid,

                        ip: pseudoIp((S.cfg && S.cfg.account) || '')
                    }
                }).then(function (st) {
                    var cloud = cloudInfo(st);
                    return cloud ? { info: info, stream: st, cloud: cloud } : null;
                });
            })
            .catch(function () { return null; });
    }

    function playCloudDirect(itemGuid, title, seriesGuid, ctx, r) {
        var info = r.info;
        var cloud = r.cloud;
        var it = info.item || {};
        var pc = info.play_config || {};
        var pick = pickCloudLink(cloud);
        var name = title || it.title || it.tv_title || '';
        if (!pick) {
            toast('网盘直连没有可用地址，改用 NAS 代理播放', 2400);
            return playNativeOrWeb(itemGuid, name, seriesGuid, ctx);
        }
        toast('网盘直连 · ' + pick.label, 1600);
        Native.playNative(JSON.stringify({
            url: proxyUrl(pick.url, cloud.hdr, pick.m3u8),
            title: name,
            position: Math.floor(info.ts || 0),
            item_guid: info.guid || itemGuid,
            media_guid: info.media_guid,
            duration: Math.floor(it.duration || 0),
            skip_opening: Math.floor(pc.skip_opening || 0),
            series: it.tv_title || '',
            episode: Math.floor(it.episode_number || 0),
            series_guid: seriesGuid || it.parent_guid || '',
            season_guid: (ctx && ctx.seasonGuid) || '',

            season: Math.floor(it.season_number || 0),

            hw_decode: !!pick.hw,

            cloud_nick: cloud.nick || '',
            cloud_name: cloud.name || '',
            cloud_vip: !!cloud.vip,
            play_mode: 'direct',
            alt_url: '/v/api/v1/media/range/' + info.media_guid,

            cloud_links: JSON.stringify((cloud.links || []).map(function (l) {
                return {
                    name: l.is_m3u8 ? (l.resolution || '网盘转码') : '原画',
                    url: proxyUrl(l.url, cloud.hdr, l.is_m3u8)
                };
            })),

            cloud_quality: pick.m3u8
                ? (String(pick.label || '').replace('网盘转码 ', '') || '网盘转码')
                : '原画'
        }));
    }

    function proxyUrl(u, hdr, hls) {
        var s = (hls ? '/__proxy/hls.m3u8?u=' : '/__proxy?u=') + encodeURIComponent(u);

        if (hdr && Object.keys(hdr).length) {
            s += '&h=' + encodeURIComponent(JSON.stringify(hdr));
        }
        return s;
    }

    function pickCloudLink(cloud) {
        var links = cloud.links || [];
        var raw = null;
        var m3u8 = [];
        links.forEach(function (l) {
            if (l.is_m3u8) { m3u8.push(l); } else if (!raw) { raw = l; }
        });
        var sup = probeCodec(cloud.video, cloud.audio);
        if (raw) {
            return { url: raw.url, label: '原画', hw: sup.ok, m3u8: false };
        }

        m3u8.sort(function (a, b) {
            var ha = parseInt(String(a.resolution || '').replace(/[^0-9]/g, ''), 10) || 0;
            var hb = parseInt(String(b.resolution || '').replace(/[^0-9]/g, ''), 10) || 0;
            return hb - ha;
        });
        var cap = m3u8.filter(function (l) {
            var h = parseInt(String(l.resolution || '').replace(/[^0-9]/g, ''), 10) || 0;
            return !h || h <= 1080;
        });
        var best = cap.length ? cap[0] : m3u8[0];
        if (best) {
            return {
                url: best.url,
                label: '网盘转码 ' + (best.resolution || ''),
                hw: false,
                m3u8: true
            };
        }
        return null;
    }

    var V_MIME = {
        h264: 'video/avc', avc: 'video/avc', hevc: 'video/hevc', h265: 'video/hevc',
        av1: 'video/av01', vp9: 'video/x-vnd.on2.vp9', mpeg4: 'video/mp4v-es'
    };
    var A_MIME = {
        aac: 'audio/mp4a-latm', ac3: 'audio/ac3', eac3: 'audio/eac3',
        truehd: 'audio/truehd', dts: 'audio/vnd.dts', flac: 'audio/flac',
        opus: 'audio/opus', mp3: 'audio/mpeg', vorbis: 'audio/vorbis'
    };

    var RES_SIZE = {
        '4k': [3840, 2160], '2160': [3840, 2160], '2160p': [3840, 2160],
        '1080': [1920, 1080], '1080p': [1920, 1080],
        '720': [1280, 720], '720p': [1280, 720],
        '480': [854, 480], '480p': [854, 480]
    };

    var probeCache = {};

    function probeCodec(v, a, forceDv) {
        if (!window.Native || !window.Native.canDecode) { return { ok: true, why: '' }; }
        if (!v) { return { ok: true, why: '' }; }
        var mime = V_MIME[String(v.codec_name || '').toLowerCase()];
        if (!mime) { return { ok: true, why: '' }; }
        var depth = parseInt(v.bit_depth, 10) || 8;

        if (forceDv || parseInt(v.dv_profile, 10) > 0) {
            mime = 'video/dolby-vision';
        }
        var size = (parseInt(v.width, 10) > 0)
            ? [parseInt(v.width, 10), parseInt(v.height, 10) || 1080]
            : (RES_SIZE[String(v.resolution_type || '').toLowerCase()] || [1920, 1080]);
        var aMime = a ? (A_MIME[String(a.codec_name || '').toLowerCase()] || '') : '';
        var channels = a ? (parseInt(a.channels, 10) || 2) : 0;
        var sig = [mime, depth, size[0], size[1], aMime, channels].join('|');
        if (probeCache[sig]) { return probeCache[sig]; }
        var out;
        try {
            var req = {
                video: mime,

                profile: mime === 'video/hevc' ? (depth >= 10 ? 2 : 1) : 0,
                bitdepth: depth,
                width: size[0],
                height: size[1],
                audio: aMime,
                channels: channels
            };
            var res = JSON.parse(window.Native.canDecode(JSON.stringify(req))) || {};
            out = { ok: res.ok !== false, why: res.why || '' };
        } catch (e) {
            out = { ok: true, why: '' };
        }
        probeCache[sig] = out;
        return out;
    }

    function nativeSupport(streams, info) {
        var v = ((streams && streams.video_streams) || [])[0];
        var a = ((streams && streams.audio_streams) || [])[0];
        var ms = (info && info.item && info.item.media_stream) || {};
        var dv = (ms.color_range_type || []).indexOf('DolbyVision') >= 0;
        return probeCodec(v, a, dv);
    }

    function playWithNative(itemGuid, title, seriesGuid, ctx, cloudCtx) {
        S.lastPlay = { itemGuid: itemGuid, title: title, seriesGuid: seriesGuid, ctx: ctx };
        toast('正在准备播放…', 1200);
        Promise.all([
            api('/v/api/v1/play/info', { method: 'POST', body: { item_guid: itemGuid } }),

            api('/v/api/v1/stream/list/' + itemGuid + '?before_play=1').catch(function () {
                return api('/v/api/v1/stream/list/' + itemGuid);
            }).catch(function () { return null; })
        ]).then(function (r) {
            var info = r[0] || {};
            var streams = r[1];
            if (!info.media_guid) {
                throw new Error('没有可播放的媒体文件');
            }
            var it = info.item || {};
            var pc = info.play_config || {};
            S.lastPlay.title = title || it.title || it.tv_title || '';
            S.lastPlay.mediaGuid = info.media_guid;
            S.lastPlay.duration = Math.floor(it.duration || 0);

            var sup = nativeSupport(streams, info);
            if (!sup.ok) {
                toast('原画走软解播放（' + (sup.why || '设备没有对应硬解') + '），4K 可能略吃 CPU', 2600);
            }

            Native.playNative(JSON.stringify((function () {
                var body = {
                    url: '/v/api/v1/media/range/' + info.media_guid,
                    title: S.lastPlay.title,
                    position: Math.floor(info.ts || 0),
                    item_guid: info.guid || itemGuid,
                    media_guid: info.media_guid,
                    duration: S.lastPlay.duration,
                    skip_opening: Math.floor(pc.skip_opening || 0),

                    hw_decode: !!sup.ok,

                    series: it.tv_title || '',
                    episode: Math.floor(it.episode_number || 0),
                    season: Math.floor(it.season_number || 0),

                    series_guid: seriesGuid || it.parent_guid || '',
                    season_guid: (ctx && ctx.seasonGuid) || ''
                };

                if (cloudCtx && cloudCtx.cloud) {
                    var alt = pickCloudLink(cloudCtx.cloud);
                    body.cloud_nick = cloudCtx.cloud.nick || '';
                    body.cloud_name = cloudCtx.cloud.name || '';
                    body.cloud_vip = !!cloudCtx.cloud.vip;
                    body.play_mode = 'nas';
                    body.alt_url = alt ? proxyUrl(alt.url, cloudCtx.cloud.hdr, alt.m3u8) : '';

                    body.cloud_links = JSON.stringify((cloudCtx.cloud.links || []).map(function (l) {
                        return {
                            name: l.is_m3u8 ? (l.resolution || '网盘转码') : '原画',
                            url: proxyUrl(l.url, cloudCtx.cloud.hdr, l.is_m3u8)
                        };
                    }));

                    body.cloud_quality = '原画';
                }
                return body;
            })()));
        })
            .catch(function (err) {
                toast(err.message || '获取播放信息失败', 3200);
            });
    }

    function playWithWeb(itemGuid, title, seriesGuid, ctx, startPos) {
        openPlayerShell(title || '');
        var info = null;
        var streams = null;
        var quality = null;
        var file = null;

        api('/v/api/v1/play/info', { method: 'POST', body: { item_guid: itemGuid } })
            .then(function (res) {
                info = res || {};

                return api('/v/api/v1/stream/list/' + itemGuid + '?before_play=1').catch(function () {
                    return api('/v/api/v1/stream/list/' + itemGuid);
                });
            })
            .then(function (res) {
                streams = res || {};
                var files = streams.files || [];
                if (!files.length) { throw new Error('没有可播放的媒体文件'); }

                var local = files.filter(function (f) { return !/^\d+-\d+-/.test(f.path || ''); });
                file = local.length ? local[0] : files[0];
                return api('/v/api/v1/play/quality', { method: 'POST', body: { media_guid: file.guid } });
            })
            .then(function (res) {
                quality = pickQuality(res);
                var vstream = (streams.video_streams || [])[0] || {};
                var astream = (streams.audio_streams || [])[0] || {};
                var body = {
                    media_guid: (info && info.media_guid) || file.guid,
                    video_guid: vstream.guid || '',

                    video_encoder: 'h264',
                    audio_encoder: 'aac',
                    resolution: quality ? quality.resolution : (vstream.resolution_type || '1080p'),

                    bitrate: (quality && quality.bitrate) || vstream.bps || 0,
                    startTimestamp: Math.floor(startPos || (info && info.ts) || 0),
                    audio_guid: astream.guid || '',
                    subtitle_guid: '',
                    channels: (astream.channels && astream.channels >= 6) ? 6 : 2
                };
                return api('/v/api/v1/play/play', { method: 'POST', body: body }).then(function (r) {
                    return { play: r, vstream: vstream, astream: astream };
                });
            })
            .then(function (r) {
                var link = r.play && r.play.play_link;
                if (!link) { throw new Error('获取播放地址失败'); }
                S.player = {
                    itemGuid: itemGuid,
                    seriesGuid: seriesGuid,
                    title: title || (info && info.item && info.item.title) || '',
                    mediaGuid: file.guid,
                    videoGuid: r.vstream.guid,
                    audioGuid: r.astream.guid,
                    resolution: quality ? quality.resolution : '',
                    bitrate: quality ? quality.bitrate : 0,
                    duration: (info && info.item && info.item.duration) || 0,
                    playConfig: (info && info.play_config) || {},
                    playLink: link,
                    episodes: (ctx && ctx.episodes) || null,
                    index: (ctx && ctx.index) || 0,
                    epTitle: (ctx && ctx.epTitle) || ''
                };
                attachSource(link);
            })
            .catch(function (err) {
                playerError(err.message || '播放失败');
            });
    }

    function pickQuality(list) {
        if (!list || !list.length) { return null; }
        var sorted = list.slice().sort(function (a, b) { return (a.bitrate || 0) - (b.bitrate || 0); });

        var capped = sorted.filter(function (q) {
            var h = parseInt(String(q.resolution || '').replace(/[^0-9]/g, ''), 10);
            return !h || h <= 1080;
        });
        var pick = capped.length ? capped[capped.length - 1] : sorted[sorted.length - 1];
        return pick;
    }

    function openPlayerShell(title) {
        var html =
            '<div class="player" id="player">' +
            '  <video id="video" playsinline webkit-playsinline preload="auto"></video>' +
            '  <div class="p-layer" id="pLayer">' +
            '    <div class="p-top">' +
            '      <div class="icon-btn" id="pClose" style="background:rgba(0,0,0,.45);border-radius:50%">' + ICONS.back + '</div>' +
            '      <div class="p-title" id="pTitle">' + esc(title) + '</div>' +
            '    </div>' +
            '    <div class="p-bottom">' +
            '      <div class="p-time"><span id="pCur">00:00</span><span id="pDur">00:00</span></div>' +
            '      <div class="p-seek" id="pSeek">' +
            '        <div class="track"><div class="buf" id="pBuf"></div><div class="fill" id="pFill"></div>' +
            '        <div class="knob" id="pKnob"></div></div>' +
            '      </div>' +
            '      <div class="p-row">' +
            '        <button class="p-btn" id="pBack10">«10s</button>' +
            '        <button class="p-btn accent" id="pToggle">暂停</button>' +
            '        <button class="p-btn" id="pFwd10">10s»</button>' +
            '        <div class="sp"></div>' +
            '        <button class="p-btn" id="pNext">下一集</button>' +
            '        <button class="p-btn" id="pSpeed">1.0x</button>' +
            '      </div>' +
            '    </div>' +
            '  </div>' +
            '  <div class="p-center"><div class="p-big" id="pBig">▶</div></div>' +
            '  <div class="p-toast" id="pToast"></div>' +
            '  <div class="p-loading" id="pLoading"><div class="spinner"></div><div>正在准备播放…</div></div>' +
            '</div>';
        document.body.insertAdjacentHTML('beforeend', html);

        if (prefOn('playLandscape', true)) { Native.setLandscape(true); }
        Native.setImmersiveUi(true);
        if (prefOn('playKeepAwake', true)) { Native.setKeepAwake(true); }

        bindPlayer();
    }

    function pv() {
        return document.getElementById('video');
    }

    function bindPlayer() {
        var v = pv();
        var layer = document.getElementById('pLayer');

        document.getElementById('pClose').addEventListener('click', closePlayer);
        document.getElementById('pToggle').addEventListener('click', togglePlay);
        document.getElementById('pBack10').addEventListener('click', function () { seekBy(-10); });
        document.getElementById('pFwd10').addEventListener('click', function () { seekBy(10); });
        document.getElementById('pNext').addEventListener('click', playNext);
        document.getElementById('pSpeed').addEventListener('click', cycleSpeed);

        var root = document.getElementById('player');
        var lastTap = 0;
        var tapTimer = null;
        root.addEventListener('click', function (e) {
            if (e.target.closest('button') || e.target.closest('#pSeek')) {
                return;
            }
            var now = Date.now();
            var rect = root.getBoundingClientRect();
            var x = e.clientX - rect.left;
            if (now - lastTap < 300) {
                clearTimeout(tapTimer);
                lastTap = 0;
                if (x < rect.width * 0.35) { seekBy(-10); }
                else if (x > rect.width * 0.65) { seekBy(10); }
                else { togglePlay(); }
                return;
            }
            lastTap = now;
            tapTimer = setTimeout(function () {
                layer.classList.toggle('hide');
                flashBig();
            }, 260);
        });

        bindSeek();

        v.addEventListener('timeupdate', onTimeUpdate);
        v.addEventListener('progress', onTimeUpdate);
        v.addEventListener('waiting', function () { showLoading(true, '缓冲中…'); });
        v.addEventListener('playing', function () { showLoading(false); });
        v.addEventListener('canplay', function () { showLoading(false); });
        v.addEventListener('error', function () {
            showLoading(false);
            playerError('视频解码失败，可尝试切换清晰度或换个视频源');
        });
        v.addEventListener('ended', function () {
            sendRecord();
            playNext(true);
        });
        v.addEventListener('play', function () {
            document.getElementById('pToggle').textContent = '暂停';
        });
        v.addEventListener('pause', function () {
            document.getElementById('pToggle').textContent = '播放';
        });
    }

    function bindSeek() {
        var seek = document.getElementById('pSeek');
        var fill = document.getElementById('pFill');
        var knob = document.getElementById('pKnob');
        var dragging = false;

        function ratioOf(e) {
            var rect = seek.getBoundingClientRect();
            var x = (e.touches ? e.touches[0].clientX : e.clientX) - rect.left;
            return Math.min(1, Math.max(0, x / rect.width));
        }

        function preview(r) {
            fill.style.width = (r * 100) + '%';
            knob.style.left = (r * 100) + '%';
            var v = pv();
            if (v && v.duration) {
                document.getElementById('pCur').textContent = fmtTime(r * v.duration);
            }
        }

        seek.addEventListener('pointerdown', function (e) {
            dragging = true;
            seek.setPointerCapture(e.pointerId);
            preview(ratioOf(e));
        });
        seek.addEventListener('pointermove', function (e) {
            if (!dragging) { return; }
            preview(ratioOf(e));
        });
        seek.addEventListener('pointerup', function (e) {
            if (!dragging) { return; }
            dragging = false;
            var v = pv();
            if (v && v.duration) {
                v.currentTime = ratioOf(e) * v.duration;
            }
            onTimeUpdate();
        });
        seek.addEventListener('pointercancel', function () { dragging = false; });
    }

    function attachSource(link) {
        var v = pv();
        if (!v) { return; }
        var url = link;

        if (/^https?:\/\//i.test(url)) {
            var base = (S.cfg && S.cfg.baseUrl) || '';
            if (base && url.indexOf(base) === 0) {
                url = url.slice(base.length) || '/';
            }
        }

        showLoading(true, '正在准备播放…');

        var isHls = /\.m3u8(\?|$)/i.test(url);
        if (isHls && window.Hls && window.Hls.isSupported()) {
            var hls = new window.Hls({
                maxBufferLength: 24,
                maxMaxBufferLength: 48,
                enableWorker: true
            });
            hls.loadSource(url);
            hls.attachMedia(v);
            hls.on(window.Hls.Events.ERROR, function (evt, data) {
                if (data && data.fatal) {
                    if (data.type === 'networkError') {
                        hls.startLoad();
                    } else {
                        playerError('播放流中断');
                    }
                }
            });
            S.player.hls = hls;
        } else {
            v.src = url;
        }
        v.play().catch(function () { });
        startRecorder();
        updateNextButton();
    }

    function togglePlay() {
        var v = pv();
        if (!v) { return; }
        if (v.paused) { v.play().catch(function () { }); }
        else { v.pause(); sendRecord(); }
    }

    function seekBy(delta) {
        var v = pv();
        if (!v) { return; }
        v.currentTime = Math.max(0, Math.min((v.duration || 0) - 1, v.currentTime + delta));
        showPToast(delta > 0 ? ('快进 ' + delta + ' 秒') : ('后退 ' + (-delta) + ' 秒'));
        onTimeUpdate();
    }

    function cycleSpeed() {
        var v = pv();
        if (!v) { return; }
        var steps = [1, 1.25, 1.5, 2, 0.75];
        var cur = v.playbackRate || 1;
        var i = steps.indexOf(cur);
        var next = steps[(i + 1) % steps.length];
        v.playbackRate = next;
        document.getElementById('pSpeed').textContent = next.toFixed(2).replace(/0$/, '') + 'x';
        showPToast('倍速 ' + next + 'x');
    }

    function flashBig() {
        var big = document.getElementById('pBig');
        if (!big) { return; }
        var v = pv();
        big.textContent = (v && !v.paused) ? '▶' : '❚❚';
        big.classList.add('show');
        setTimeout(function () { big.classList.remove('show'); }, 420);
    }

    function showPToast(msg) {
        var t = document.getElementById('pToast');
        if (!t) { return; }
        t.textContent = msg;
        t.classList.add('show');
        clearTimeout(showPToast._t);
        showPToast._t = setTimeout(function () { t.classList.remove('show'); }, 900);
    }

    function showLoading(on, text) {
        var l = document.getElementById('pLoading');
        if (!l) { return; }
        if (on) {
            l.classList.remove('hidden');
            var d = l.querySelector('div:last-child');
            if (d && text) { d.textContent = text; }
        } else {
            l.classList.add('hidden');
        }
    }

    function playerError(msg) {
        showLoading(true, msg + '（点击返回）');
        var l = document.getElementById('pLoading');
        if (l) {
            l.onclick = closePlayer;
        }
    }

    function onTimeUpdate() {
        var v = pv();
        if (!v) { return; }
        var d = v.duration || 0;
        var r = d > 0 ? (v.currentTime / d) : 0;
        var fill = document.getElementById('pFill');
        var knob = document.getElementById('pKnob');
        if (fill) { fill.style.width = (r * 100) + '%'; }
        if (knob) { knob.style.left = (r * 100) + '%'; }
        var cur = document.getElementById('pCur');
        if (cur) { cur.textContent = fmtTime(v.currentTime); }
        var dur = document.getElementById('pDur');
        if (dur) { dur.textContent = fmtTime(d); }
        try {
            var b = v.buffered;
            if (b && b.length && d > 0) {
                var buf = document.getElementById('pBuf');
                if (buf) { buf.style.width = Math.min(100, (b.end(b.length - 1) / d) * 100) + '%'; }
            }
        } catch (e) { }
        updateSkipButtons(v, d);
    }

    function updateSkipButtons(v, d) {
        var cfg = (S.player && S.player.playConfig) || {};
        var open = cfg.skip_opening;
        var end = cfg.skip_ending;
        var btn = document.getElementById('pSkip');
        var show = false;
        var label = '';
        var action = null;

        if (open && open > 5 && v.currentTime < open - 2 && v.currentTime > 1) {
            show = true;
            label = '跳过片头';
            action = function () { v.currentTime = open; };
        } else if (end && end > 0 && v.currentTime > end - 3 && v.currentTime < (d || Infinity) - 3) {
            show = true;
            label = '跳过片尾';
            action = function () { playNext(true); };
        }

        if (show) {
            if (!btn) {
                var b = document.createElement('button');
                b.className = 'skip-btn';
                b.id = 'pSkip';
                document.getElementById('player').appendChild(b);
                btn = b;
            }
            btn.textContent = label;
            btn.onclick = action;
            btn.classList.remove('hidden');
        } else if (btn) {
            btn.classList.add('hidden');
        }
    }

    function updateNextButton() {
        var btn = document.getElementById('pNext');
        if (!btn) { return; }
        var p = S.player;
        var has = p && p.episodes && p.episodes.length > 1 && p.index < p.episodes.length - 1;
        btn.classList.toggle('hidden', !has);
    }

    function playNext(auto) {
        var p = S.player;
        if (!p || !p.episodes || p.index >= p.episodes.length - 1) {
            if (auto) { closePlayer(); }
            return;
        }
        var next = p.index + 1;
        var ep = p.episodes[next];
        var seriesTitle = p.title;
        var seriesGuid = p.seriesGuid;
        closePlayer();
        setTimeout(function () {
            playItem(ep.guid, seriesTitle, seriesGuid, {
                episodes: p.episodes,
                index: next,
                epTitle: ep.title
            });
        }, 120);
    }

    function startRecorder() {
        stopRecorder();
        S.recTimer = setInterval(sendRecord, 10000);
    }

    function stopRecorder() {
        if (S.recTimer) {
            clearInterval(S.recTimer);
            S.recTimer = null;
        }
    }

    function sendRecord() {
        var v = pv();
        var p = S.player;
        if (!v || !p || !p.itemGuid) { return; }
        if (!v.currentTime || v.currentTime < 5) { return; }
        api('/v/api/v1/play/record', {
            method: 'POST',
            body: {
                item_guid: p.itemGuid,
                media_guid: p.mediaGuid,
                video_guid: p.videoGuid,
                audio_guid: p.audioGuid,
                subtitle_guid: '',
                resolution: p.resolution,
                bitrate: p.bitrate,
                ts: Math.floor(v.currentTime),
                duration: Math.floor(v.duration || p.duration || 0),
                play_link: p.playLink,
                create_time: Math.floor(Date.now() / 1000),
                playback_speed: v.playbackRate || 1,
                guid: p.seriesGuid || p.itemGuid
            }
        }).catch(function () { });
    }

    function closePlayer() {
        var el = document.getElementById('player');
        if (!el) { return; }
        sendRecord();
        stopRecorder();
        var v = pv();
        if (v) {
            try { v.pause(); } catch (e) { }
            v.removeAttribute('src');
            try { v.load(); } catch (e) { }
        }
        if (S.player && S.player.hls) {
            try { S.player.hls.destroy(); } catch (e) { }
        }
        S.player = null;
        el.parentNode.removeChild(el);

        Native.setLandscape(false);
        Native.setImmersiveUi(false);
        Native.setKeepAwake(false);

        var v2 = current();
        if (v2.type === 'detail') { S.detail = {}; S.seasonEps = {}; renderView(); }
        else if (v2.type === 'tab' && v2.tab === 'home') { S.home.play = null; renderView(); }
    }

    function mico(d) {
        return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" ' +
            'stroke-linecap="round" stroke-linejoin="round">' + d + '</svg>';
    }

    var ME_ICONS = {
        'switch': mico('<circle cx="9" cy="7.6" r="3.2"/>' +
            '<path d="M3.6 19.4c0-3 2.4-5.2 5.4-5.2 1.3 0 2.5.4 3.4 1.1"/>' +
            '<path d="M14.4 10.4h6.2l-2-2"/><path d="M20.6 14h-6.2l2 2"/>'),
        pref: mico('<circle cx="12" cy="12" r="8.5"/>' +
            '<path d="M10.3 8.6l5.4 3.4-5.4 3.4z"/>'),
        net: mico('<path d="M3.8 9.4a12 12 0 0 1 16.4 0"/>' +
            '<path d="M7.2 12.9a7.2 7.2 0 0 1 9.6 0"/>' +
            '<path d="M10.4 16.2a3.1 3.1 0 0 1 3.2 0"/>' +
            '<circle cx="12" cy="19" r="1.1" fill="currentColor" stroke="none"/>'),
        danmu: mico('<path d="M4.4 7.2a2.4 2.4 0 0 1 2.4-2.4h10.4a2.4 2.4 0 0 1 2.4 2.4v6.2a2.4 2.4 0 0 1-2.4 2.4H10l-4.2 3.2v-3.2H6.8a2.4 2.4 0 0 1-2.4-2.4z"/>' +
            '<path d="M8.4 9.6h7.2"/><path d="M8.4 12.4h4.4"/>'),
        history: mico('<circle cx="12" cy="12" r="8.4"/><path d="M12 7.3V12l3.4 2"/>'),
        libov: mico('<path d="M3.6 8.1L12 3.7l8.4 4.4L12 12.5z"/>' +
            '<path d="M3.6 12.6L12 17l8.4-4.4"/><path d="M3.6 16.7L12 21.1l8.4-4.4"/>'),
        cache: mico('<path d="M12 3.6v9.3"/><path d="M8.2 9.7l3.8 3.8 3.8-3.8"/>' +
            '<path d="M4.4 15.9v2.7a1.8 1.8 0 0 0 1.8 1.8h11.6a1.8 1.8 0 0 0 1.8-1.8v-2.7"/>'),
        update: mico('<path d="M19.6 12a7.6 7.6 0 1 1-2.3-5.4"/><path d="M19.6 4.3v4.6h-4.6"/>'),
        about: mico('<circle cx="12" cy="12" r="8.4"/><path d="M12 10.7v5.5"/>' +
            '<circle cx="12" cy="7.9" r="1.1" fill="currentColor" stroke="none"/>'),
        logout: mico('<path d="M14.8 5.4h3.4a1.8 1.8 0 0 1 1.8 1.8v9.6a1.8 1.8 0 0 1-1.8 1.8h-3.4"/>' +
            '<path d="M10.6 12H4"/><path d="M7.2 8.6L3.8 12l3.4 3.4"/>')
    };

    function meRow(id, title, cls) {
        return '<div class="me-row' + (cls ? ' ' + cls : '') + '" data-me="' + id + '">' +
            '<span class="mr-ico">' + (ME_ICONS[id] || '') + '</span>' +
            '<div class="mr-title">' + title + '</div>' +
            '<span class="mr-arrow">' + mico('<path d="M9.6 5.8L15.8 12l-6.2 6.2"/>') + '</span>' +
            '</div>';
    }

    function appConfirm(opts, onOk) {
        var o = opts || {};
        var danger = !!o.danger;
        var mask = document.createElement('div');
        mask.className = 'ac-mask';
        mask.innerHTML =
            '<div class="ac-box" role="dialog" aria-modal="true">' +
            '  <div class="ac-title">' + esc(o.title || '提示') + '</div>' +
            (o.desc ? '  <div class="ac-desc">' + esc(o.desc) + '</div>' : '') +
            '  <div class="ac-actions">' +
            '    <button class="ac-btn ac-cancel" type="button">' + esc(o.cancelText || '取消') + '</button>' +
            '    <button class="ac-btn ac-ok' + (danger ? ' danger' : '') + '" type="button">' + esc(o.okText || '确定') + '</button>' +
            '  </div>' +
            '</div>';
        document.body.appendChild(mask);

        var closed = false;
        function close(ok) {
            if (closed) { return; }
            closed = true;
            mask.classList.remove('show');
            setTimeout(function () {
                if (mask.parentNode) { mask.parentNode.removeChild(mask); }
            }, 190);
            if (ok && onOk) { onOk(); }
        }

        mask.querySelector('.ac-cancel').addEventListener('click', function () { close(false); });
        mask.querySelector('.ac-ok').addEventListener('click', function () { close(true); });
        mask.addEventListener('click', function (e) {
            if (e.target === mask) { close(false); }
        });

        requestAnimationFrame(function () {
            requestAnimationFrame(function () { mask.classList.add('show'); });
        });
    }

    function subPageTop(title) {
        setTopbar(
            '<div class="icon-btn" id="btnBack">' + ICONS.back + '</div>' +
            '<div class="t-title">' + title + '</div>'
        );
        document.getElementById('btnBack').addEventListener('click', function () { pop(); });
    }

    function connMode(cfg) {
        var u = String((cfg && cfg.baseUrl) || '');

        if (/5ddd\.com|\.fnos\.net/i.test(u)) { return 'FN Connect 中转'; }
        if (!u) { return '未连接'; }
        return '局域网直连';
    }

    function renderMe() {
        setTopbar('', 'plain');
        var main = document.getElementById('main');
        var cfg = readCfg();
        var modeText = connMode(cfg);
        var name = cfg.account || '未登录';

        var host = String(cfg.baseUrl || '').replace(/^https?:\/\//i, '').replace(/\/+$/, '');

        main.innerHTML = '<div class="me-list">' +
            '<div class="me-head">' +
            '  <div class="me-avatar">' + esc(name.charAt(0) || '?') + '</div>' +
            '  <div class="mh-main">' +
            '    <div class="mh-name">' + esc(name) + '</div>' +
            '    <div class="mh-srv">' + esc(cfg.serverName || '飞牛影视') + '</div>' +
            '    <div class="mh-mode">' + esc(modeText) + (host ? ' · ' + esc(host) : '') + '</div>' +
            '  </div>' +
            '</div>' +
            '<div class="me-group">' + meRow('switch', '切换账号') + '</div>' +
            '<div class="me-group">' +
            meRow('pref', '播放偏好') + meRow('net', '网络诊断') +
            '</div>' +
            '<div class="me-group">' +
            meRow('danmu', '弹幕设置') + meRow('history', '观看记录') + meRow('libov', '媒体库概览') +
            '</div>' +
            '<div class="me-group">' +
            meRow('cache', '缓存清理') + meRow('update', '检查更新') + meRow('about', '关于飞牛影视') +
            '</div>' +
            '<div class="me-group">' + meRow('logout', '退出登录', 'danger') + '</div>' +
            '</div>';

        main.querySelector('.me-list').addEventListener('click', function (e) {
            var row = e.target.closest('[data-me]');
            if (!row) { return; }
            var k = row.getAttribute('data-me');
            if (k === 'switch') {
                appConfirm({
                    title: '切换账号',
                    desc: '将返回登录页，重新填写服务器与账号信息。',
                    okText: '继续切换'
                }, function () { renderSetup(); });
                return;
            }
            if (k === 'logout') { doLogout(); return; }
            push({ type: k, fromTab: 'me' });
        });

        if (!cfg.serverName) {
            api('/v/api/v1/sys/config', { timeout: 6000, noAuthRedirect: true }).then(function (c) {
                var sn = (c && c.server_name) || '';
                if (!sn) { return; }
                saveCfg({ serverName: sn });
                var el = document.querySelector('.mh-srv');
                if (el) { el.textContent = sn; }
            }).catch(function () { });
        }
    }

    function doLogout() {
        appConfirm({
            title: '退出登录',
            desc: '将清除本机保存的账号与登录凭据，下次打开需要重新登录。',
            okText: '退出登录',
            danger: true
        }, function () {
            Native.clearConfig();
            S.cfg = readCfg();
            S.home = { play: null, libs: null, sums: null, rows: {} };
            S.catItems = {};
            S.libPage = {};
            S.libsPending = null;
            S.sumsPending = null;
            S.detail = {};
            S.seasonEps = {};
            S.searchItems = null;
            renderSetup();
        });
    }

    function renderHistory() {
        subPageTop('观看记录');
        var main = document.getElementById('main');
        main.innerHTML = '<div class="me-list"><div id="histBody">' +
            '<div class="hist-row"><div class="hist-thumb sk"></div><div class="hist-main">' +
            '<div class="sk" style="height:13px;width:70%"></div>' +
            '<div class="sk" style="height:10px;width:45%;margin-top:9px"></div></div></div>' +
            '<div class="hist-row"><div class="hist-thumb sk"></div><div class="hist-main">' +
            '<div class="sk" style="height:13px;width:58%"></div>' +
            '<div class="sk" style="height:10px;width:38%;margin-top:9px"></div></div></div>' +
            '</div></div>';

        function load() {
            api('/v/api/v1/play/list').then(function (list) {
                var body = document.getElementById('histBody');
                if (!body) { return; }
                list = list || [];
                if (!list.length) {
                    body.innerHTML = '<div class="empty">还没有播放记录</div>';
                    return;
                }
                var mid = 0;
                var done = 0;
                list.forEach(function (it) {
                    if (it.watched) { done++; }
                    else if (pct(it.ts, it.duration) >= 3) { mid++; }
                });
                body.innerHTML =
                    '<div class="hist-stats">' +
                    '<div class="hist-stat"><b>' + list.length + '</b><span>条记录</span></div>' +
                    '<div class="hist-stat"><b>' + mid + '</b><span>看到一半</span></div>' +
                    '<div class="hist-stat"><b>' + done + '</b><span>已看完</span></div>' +
                    '</div>' +
                    '<div class="me-group" style="padding:4px 16px">' +
                    list.map(function (it, i) {
                        var p = pct(it.ts, it.duration);
                        var sub = playSub(it);
                        var tail = '';
                        if (it.watched) {
                            tail = ' · 已看完';
                        } else if (it.ts > 0 && it.duration > it.ts) {
                            tail = ' · 剩 ' + Math.max(1, Math.round((it.duration - it.ts) / 60)) + ' 分钟';
                        }
                        return '<div class="hist-row" data-play="' + i + '">' +
                            '<div class="hist-thumb">' + imgTag(it.poster, '', 320) + '</div>' +
                            '<div class="hist-main">' +
                            '<div class="hist-title">' + esc(it.tv_title || it.title || '') + '</div>' +
                            '<div class="hist-sub">' + esc(sub) + tail + '</div>' +
                            '<div class="hist-bar"><i style="width:' + p.toFixed(1) + '%"></i></div>' +
                            '</div>' +
                            '<div class="hist-more" data-more="' + i + '">⋯</div>' +
                            '</div>';
                    }).join('') + '</div>';

                body.querySelector('.me-group').addEventListener('click', function (e) {
                    var more = e.target.closest('[data-more]');
                    if (more) {
                        var one = list[parseInt(more.getAttribute('data-more'), 10)];
                        if (!one) { return; }
                        if (!confirm('把「' + (one.tv_title || one.title) + '」标记为已看完？')) { return; }
                        api('/v/api/v1/item/watched', {
                            method: 'POST',
                            body: { item_guid: one.guid }
                        }).then(function () {
                            S.home.play = null;
                            toast('已标记为看完');
                            load();
                        }).catch(function () { toast('标记失败'); });
                        return;
                    }
                    var row = e.target.closest('[data-play]');
                    if (!row) { return; }
                    var it = list[parseInt(row.getAttribute('data-play'), 10)];
                    if (!it) { return; }
                    playItem(it.guid, it.title || it.tv_title, it.parent_guid || it.guid);
                });
            }).catch(function (err) {
                var body = document.getElementById('histBody');
                if (body) {
                    body.innerHTML = '<div class="empty">读取失败：' +
                        esc((err && err.message) || '未知错误') + '</div>';
                }
            });
        }

        load();
    }

    function renderLibOverview() {
        subPageTop('媒体库概览');
        var main = document.getElementById('main');
        main.innerHTML = '<div class="me-list"><div id="ovBody">' +
            '<div style="height:64px"></div></div></div>';
        var body = document.getElementById('ovBody');
        var T = ['Movie', 'TV', 'Directory', 'Video'];

        api('/v/api/v1/mediadb/list').then(function (libs) {
            libs = libs || [];
            if (!libs.length) {
                body.innerHTML = '<div class="empty">这台 NAS 上还没有媒体库</div>';
                return null;
            }
            return Promise.all(libs.map(function (lb) {
                return api('/v/api/v1/item/list', {
                    method: 'POST',
                    body: {
                        ancestor_guid: lb.guid,
                        tags: { type: T },
                        exclude_grouped_video: 1,
                        sort_column: 'create_time',
                        sort_type: 'DESC',
                        page_size: 500
                    }
                }).then(function (d) {
                    var list = (d && d.list) || [];
                    var uhd = 0;
                    var hd = 0;
                    list.forEach(function (it) {
                        var rs = (it.media_stream && it.media_stream.resolutions) || [];
                        if (rs.indexOf('4k') >= 0) { uhd++; }
                        else if (rs.indexOf('1080p') >= 0) { hd++; }
                    });
                    return { n: list.length, uhd: uhd, hd: hd };
                }).catch(function () { return { n: 0, uhd: 0, hd: 0 }; });
            })).then(function (stats) {
                if (!document.getElementById('ovBody')) { return; }
                var all = 0;
                var uhd = 0;
                var hd = 0;
                stats.forEach(function (s) { all += s.n; uhd += s.uhd; hd += s.hd; });

                body.innerHTML =
                    '<div class="hist-stats">' +
                    '<div class="hist-stat"><b>' + all + '</b><span>总条目</span></div>' +
                    '<div class="hist-stat"><b>' + uhd + '</b><span>4K</span></div>' +
                    '<div class="hist-stat"><b>' + hd + '</b><span>1080p</span></div>' +
                    '</div>' +
                    '<div class="me-group" style="padding:4px 16px">' +
                    libs.map(function (lb, i) {
                        var ps = lb.posters || (lb.poster ? [lb.poster] : []);
                        var imgs = ps.slice(0, 3).map(function (p) {
                            return imgTag(p, '', 200);
                        }).join('');
                        var s = stats[i] || { n: 0, uhd: 0, hd: 0 };
                        var bits = [s.n + ' 部'];
                        if (s.uhd) { bits.push('4K ' + s.uhd); }
                        if (s.hd) { bits.push('1080p ' + s.hd); }
                        return '<div class="ov-card" data-lib="' + i + '">' +
                            '<div class="ov-collage">' + imgs + '</div>' +
                            '<div class="ov-main">' +
                            '<div class="ov-name">' + esc(lb.title || '') + '</div>' +
                            '<div class="ov-sub">' + esc(bits.join(' · ')) + '</div>' +
                            '</div>' +
                            '<div class="hist-more">›</div>' +
                            '</div>';
                    }).join('') + '</div>';

                body.querySelector('.me-group').addEventListener('click', function (e) {
                    var c = e.target.closest('[data-lib]');
                    if (!c) { return; }
                    var lb = libs[parseInt(c.getAttribute('data-lib'), 10)];
                    if (lb) { push({ type: 'lib', lib: lb }); }
                });
            });
        }).catch(function () {
            body.innerHTML = '<div class="empty">读取失败，请检查网络</div>';
        });
    }

    function prefOn(key, dflt) {
        try {
            var v = localStorage.getItem(key);
            return v === null ? dflt : v === '1';
        } catch (e) {
            return dflt;
        }
    }

    function renderPref() {
        subPageTop('播放偏好');
        var main = document.getElementById('main');
        var rows = [
            ['tc', '优先转码播放', '遇到黑屏 / 有声音没画面时打开', preferTranscode()],
            ['land', '播放时自动横屏', '关掉后竖着拿手机也是横屏画面', prefOn('playLandscape', true)],
            ['awake', '播放时屏幕常亮', '关掉后按系统息屏时间走', prefOn('playKeepAwake', true)]
        ];

        main.innerHTML = '<div class="me-list"><div class="me-group">' +
            rows.map(function (r) {
                return '<div class="set-row" data-k="' + r[0] + '">' +
                    '<div class="set-main">' +
                    '<div class="set-title">' + r[1] + '</div>' +
                    '<div class="set-sub">' + r[2] + '</div>' +
                    '</div>' +
                    '<div class="sw' + (r[3] ? ' on' : '') + '"></div>' +
                    '</div>';
            }).join('') + '</div>' +
            '</div>';

        main.querySelector('.me-group').addEventListener('click', function (e) {
            var row = e.target.closest('[data-k]');
            if (!row) { return; }
            var k = row.getAttribute('data-k');
            var sw = row.querySelector('.sw');
            var on = !sw.classList.contains('on');
            if (k === 'tc') {
                try { localStorage.setItem('preferTranscode', on ? '1' : '0'); } catch (err) { }
                toast(on ? '已开启：视频统一走服务端转码' : '已关闭：优先原画直连');
            } else if (k === 'land') {
                try { localStorage.setItem('playLandscape', on ? '1' : '0'); } catch (err) { }
            } else {
                try { localStorage.setItem('playKeepAwake', on ? '1' : '0'); } catch (err) { }
            }
            sw.classList.toggle('on', on);
        });
    }

    function renderNet() {
        subPageTop('网络诊断');
        var cfg = readCfg();
        var main = document.getElementById('main');

        function line(title, value, id) {
            return '<div class="set-row">' +
                '<div class="set-main"><div class="set-title">' + title + '</div>' +
                (id ? '<div class="set-sub" id="' + id + '"></div>' : '') +
                '</div>' +
                '<div class="mr-value" style="max-width:56%;overflow:hidden;text-overflow:ellipsis;white-space:nowrap"' +
                (id ? ' id="' + id + 'Val"' : '') + '>' + esc(value) + '</div>' +
                '</div>';
        }

        main.innerHTML = '<div class="me-list"><div class="me-group" style="padding:2px 16px">' +
            line('连接方式', connMode(cfg)) +
            line('服务器地址', cfg.baseUrl || '-') +
            line('服务器', cfg.serverName || '飞牛影视') +
            line('网络延迟', '—', 'netPing') +
            '</div>' +
            '<button class="btn block" id="netAgain" style="margin-top:4px">重新检测</button>' +
            '</div>';

        var val = document.getElementById('netPingVal');
        var hint = document.getElementById('netPing');

        function ping() {
            val.textContent = '—';
            hint.textContent = '正在检测…';
            var took = [];
            var chain = Promise.resolve();
            for (var i = 0; i < 3; i++) {
                chain = chain.then(function () {
                    var t0 = Date.now();
                    return api('/v/api/v1/sys/version', { timeout: 8000, noAuthRedirect: true })
                        .then(function () { took.push(Date.now() - t0); })
                        .catch(function () { took.push(-1); });
                });
            }
            chain.then(function () {
                if (!document.getElementById('netPingVal')) { return; }
                var ok = took.filter(function (x) { return x >= 0; });
                if (!ok.length) {
                    val.textContent = '失败';
                    hint.textContent = '连不上服务器，检查网络或地址';
                    return;
                }
                var sum = ok.reduce(function (a, b) { return a + b; }, 0);
                var avg = Math.round(sum / ok.length);
                val.textContent = avg + ' ms';
                hint.textContent = avg < 80 ? '很快' : (avg < 200 ? '正常' : '偏慢');
            });
        }

        document.getElementById('netAgain').addEventListener('click', ping);
        ping();
    }

    function renderCache() {
        subPageTop('缓存清理');
        var main = document.getElementById('main');
        main.innerHTML = '<div class="me-list">' +
            '<div class="me-group"><div class="set-row">' +
            '<div class="set-main"><div class="set-title">图片与网页缓存</div>' +
            '<div class="set-sub">海报、剧照和页面资源。清掉之后第一次打开会稍慢，不影响登录和播放记录。</div>' +
            '</div></div></div>' +
            '<button class="btn block" id="cacheGo">立即清理</button>' +
            '</div>';

        document.getElementById('cacheGo').addEventListener('click', function () {
            var btn = this;
            btn.disabled = true;
            btn.textContent = '清理中…';
            setTimeout(function () {
                var size = '';
                try { size = Native.clearCache() || ''; } catch (e) { size = ''; }
                btn.disabled = false;
                btn.textContent = '立即清理';
                toast(size ? ('已清理 ' + size) : '已清理');
            }, 60);
        });
    }

    var UPDATE_REPO = 'MOXI006/fntv-mobile';
    var UPDATE_API = 'https://api.github.com/repos/' + UPDATE_REPO + '/releases/latest';

    var UPDATE_VER = 'https://raw.githubusercontent.com/' + UPDATE_REPO
        + '/main/app/src/com/fntv/mobile/MainActivity.java';

    function verCmp(a, b) {
        var x = String(a || '').replace(/^v/i, '').split('.');
        var y = String(b || '').replace(/^v/i, '').split('.');
        var n = Math.max(x.length, y.length);
        for (var i = 0; i < n; i++) {
            var p = parseInt(x[i], 10) || 0;
            var q = parseInt(y[i], 10) || 0;
            if (p !== q) { return p > q ? 1 : -1; }
        }
        return 0;
    }

    function plainNotes(md) {
        return String(md || '')
            .replace(/^#+\s*/gm, '')
            .replace(/\*\*/g, '')
            .replace(/`/g, '')
            .replace(/^\s*[-*]\s+/gm, '· ')
            .replace(/\r/g, '')
            .replace(/\n{3,}/g, '\n\n')
            .trim();
    }

    function httpText(url, asJson) {
        return new Promise(function (resolve, reject) {
            var done = false;
            var timer = setTimeout(function () {
                if (!done) { done = true; reject(new Error('请求超时')); }
            }, 12000);
            function finish(fn, arg) {
                if (done) { return; }
                done = true;
                clearTimeout(timer);
                fn(arg);
            }
            fetch(url, { cache: 'no-store', headers: { 'Accept': 'application/vnd.github+json' } })
                .then(function (r) {
                    if (r.status === 403) { throw new Error('接口限流，稍后再试'); }
                    if (!r.ok) { throw new Error('HTTP ' + r.status); }
                    return asJson ? r.json() : r.text();
                })
                .then(function (v) { finish(resolve, v); })
                .catch(function (e) { finish(reject, e); });
        });
    }

    function fetchLatestRelease() {
        return httpText(UPDATE_API, true);
    }

    function fetchRawRelease() {
        return httpText(UPDATE_VER, false).then(function (src) {
            var m = /VERSION\s*=\s*"([0-9][0-9.]*)"/.exec(String(src || ''));
            var v = m ? m[1] : '';
            if (!/^[0-9][0-9.]*$/.test(v)) { throw new Error('读不到版本号'); }
            var tag = 'v' + v;
            return {
                tag_name: tag,
                body: '',
                html_url: 'https://github.com/' + UPDATE_REPO + '/releases/tag/' + tag,
                assets: [{
                    name: 'FnTvMobile_' + v + '.apk',
                    browser_download_url: 'https://github.com/' + UPDATE_REPO
                        + '/releases/download/' + tag + '/FnTvMobile_' + v + '.apk'
                }]
            };
        });
    }

    function renderUpdate() {
        subPageTop('检查更新');
        var main = document.getElementById('main');
        main.innerHTML = '<div class="me-list">' +
            '<div class="me-group" style="padding:2px 16px">' +
            '<div class="set-row"><div class="set-main"><div class="set-title">当前版本</div></div>' +
            '<div class="mr-value">v' + esc(Native.version()) + '</div></div>' +
            '</div>' +
            '<button class="btn block" id="upGo">检查更新</button>' +
            '<div id="upBox"></div>' +
            '</div>';

        var btn = document.getElementById('upGo');
        btn.addEventListener('click', function () {
            btn.disabled = true;
            btn.textContent = '检查中…';
            var box0 = document.getElementById('upBox');
            if (box0) { box0.innerHTML = ''; }

            fetchLatestRelease().catch(fetchRawRelease).then(function (rel) {
                btn.disabled = false;
                btn.textContent = '重新检查';
                var tag = String((rel && rel.tag_name) || '');
                var cur = Native.version();
                if (!tag) { throw new Error('返回内容不完整'); }
                if (verCmp(tag, cur) <= 0) {
                    toast('已是最新版本 v' + cur);
                    return;
                }

                var apk = '';
                var list = (rel && rel.assets) || [];
                for (var i = 0; i < list.length; i++) {
                    if (/\.apk$/i.test(String(list[i].name || ''))) {
                        apk = list[i].browser_download_url;
                        break;
                    }
                }
                var url = apk || rel.html_url || ('https://github.com/' + UPDATE_REPO + '/releases');
                var notes = plainNotes(rel.body);
                if (notes.length > 600) { notes = notes.slice(0, 600) + '…'; }

                var box = document.getElementById('upBox');
                if (!box) { return; }
                box.innerHTML = '<div class="me-group" style="padding:14px 16px">' +
                    '<div class="set-title">发现新版本 ' + esc(tag) + '</div>' +
                    (notes ? '<div class="set-sub" style="white-space:pre-wrap;line-height:1.7;' +
                        'max-height:190px;overflow:auto;margin-top:8px">' + esc(notes) + '</div>' : '') +
                    '<button class="btn block" id="upDl" style="margin-top:12px">' +
                    (apk ? '下载更新' : '前往下载页') + '</button>' +
                    '</div>';
                var dl = box.querySelector('#upDl');
                if (dl) {
                    dl.addEventListener('click', function () { Native.openExternal(url); });
                }
            }).catch(function (e) {
                btn.disabled = false;
                btn.textContent = '检查更新';
                var msg = (e && e.message) || '网络不可达';

                if (/Failed to fetch/i.test(msg)) { msg = '连不上 GitHub，可能需要网络代理'; }
                toast('检查失败：' + msg);
            });
        });
    }

    function renderAbout() {
        subPageTop('关于飞牛影视');
        var main = document.getElementById('main');
        main.innerHTML = '<div class="me-list">' +
            '<div class="me-head" style="padding-bottom:14px">' +
            '  <img class="me-avatar" src="appicon.png" alt="" style="border-radius:14px;object-fit:cover">' +
            '  <div class="mh-main">' +
            '    <div class="mh-name">飞牛影视</div>' +
            '    <div class="mh-srv">手机版 v' + esc(Native.version()) + '</div>' +
            '  </div>' +
            '</div>' +
            '<div class="me-group" style="padding:2px 16px">' +
            '  <div class="set-row"><div class="set-main"><div class="set-title">运行方式</div>' +
            '  <div class="set-sub">原生外壳 + 自绘界面，视频交给系统解码器，不经过任何第三方服务器</div></div></div>' +
            '  <div class="set-row"><div class="set-main"><div class="set-title">数据来源</div>' +
            '  <div class="set-sub">所有片单、海报、进度都直接读你自己 NAS 上的飞牛影视接口</div></div></div>' +
            '</div>' +
            '<div class="me-group" style="padding:2px 16px">' +
            '  <div class="set-row" id="abLog"><div class="set-main"><div class="set-title">接口日志</div>' +
            '  <div class="set-sub">播放失败时看这里，能定位到是哪个接口出的错</div></div>' +
            '  <div class="mr-arrow">›</div></div>' +
            '</div>' +
            '<div style="color:var(--dim-2);font-size:11.5px;line-height:1.9;padding:8px 4px 0">' +
            '第三方客户端，与飞牛官方无关。<br>' +
            '仅供个人在自己的 NAS 上使用。</div>' +
            '</div>';

        document.getElementById('abLog').addEventListener('click', function () {
            push({ type: 'log', fromTab: 'me' });
        });
    }

    function renderDanmu() {
        setTopbar(
            '<div class="icon-btn" id="btnBack">' + ICONS.back + '</div>' +
            '<div class="t-title">弹幕</div>'
        );
        document.getElementById('btnBack').addEventListener('click', function () { pop(); });

        var cfg = {};
        try {
            cfg = JSON.parse(Native.danmuConfig() || '{}');
        } catch (e) { cfg = {}; }

        var main = document.getElementById('main');
        main.innerHTML =
            '<div class="me-list">' +
            '<div class="card">' +
            '  <div id="dmToggle" style="display:flex;align-items:center;gap:12px">' +
            '    <div style="flex:1;min-width:0">' +
            '      <div style="font-size:14px;color:#e8ecf2">启用弹幕</div>' +
            '      <div style="font-size:11.5px;color:#8b95a5;margin-top:4px">播放时自动匹配番剧并加载弹幕</div>' +
            '    </div>' +
            '    <div id="dmToggleState" style="font-size:13px"></div>' +
            '  </div>' +
            '  <div class="field" style="margin-top:16px"><label>弹幕服务器地址</label>' +
            '    <input id="dmUrl" inputmode="url" autocapitalize="off" autocorrect="off" ' +
            '      placeholder="http://192.168.1.10:9321"></div>' +
            '  <button class="btn block" id="dmSave">保存</button>' +
            '  <p class="hint" id="dmHint"></p>' +
            '</div>';

        var input = document.getElementById('dmUrl');
        var hint = document.getElementById('dmHint');
        var auto = cfg.url || '';
        var saved = cfg.saved || '';
        input.value = saved || auto;
        input.placeholder = auto || 'http://192.168.1.10:9321';

        function paintHint() {
            var tip = '需先在 NAS 上运行弹幕服务（dandanplay 兼容 API v2）。';
            if (saved) {
                hint.textContent = '已手动指定地址，留空保存可恢复自动使用 NAS 的 IP（9321 端口）。' + tip;
            } else if (auto) {
                hint.textContent = '当前自动使用 NAS 的 IP：' + auto + '。' + tip;
            } else {
                hint.textContent = '留空则自动使用 NAS 的 IP（9321 端口）。' + tip;
            }
        }
        paintHint();

        function paint() {
            var el = document.getElementById('dmToggleState');
            el.textContent = cfg.on ? '开' : '关';
            el.style.color = cfg.on ? '#7ee0a8' : '#6e6e77';
        }
        paint();

        document.getElementById('dmToggle').addEventListener('click', function () {
            cfg.on = !cfg.on;
            Native.setDanmuConfig(JSON.stringify({ on: cfg.on }));
            paint();
            toast(cfg.on ? '弹幕已开启' : '弹幕已关闭');
        });

        document.getElementById('dmSave').addEventListener('click', function () {
            var v = input.value.trim();
            if (v === auto) {
                v = '';
            }
            Native.setDanmuConfig(JSON.stringify({ url: v }));
            saved = v;
            cfg.saved = v;
            input.value = saved || auto;
            paintHint();
            toast('已保存');
        });
    }

    function renderLog() {
        setTopbar(
            '<div class="icon-btn" id="btnBack">' + ICONS.back + '</div>' +
            '<div class="t-title">接口日志</div>'
        );
        document.getElementById('btnBack').addEventListener('click', function () { pop(); });

        var main = document.getElementById('main');
        main.innerHTML =
            '<div class="logwrap">' +
            '  <pre class="logbox" id="logBox">加载中…</pre>' +
            '  <div class="logbar">' +
            '    <button id="logRefresh">刷新</button>' +
            '    <button id="logCopy">复制全部</button>' +
            '  </div>' +
            '</div>';

        var box = document.getElementById('logBox');

        function load() {
            fetch('/__log', { cache: 'no-store' }).then(function (r) {
                return r.json();
            }).then(function (j) {
                var lines = (j && j.lines) || [];
                box.textContent = lines.length
                    ? lines.join('\n')
                    : '还没有记录。播放一次失败后再回来看。';
                box.scrollTop = box.scrollHeight;
            }).catch(function (e) {
                box.textContent = '读取失败：' + (e.message || e);
            });
        }

        document.getElementById('logRefresh').addEventListener('click', load);
        document.getElementById('logCopy').addEventListener('click', function () {
            var ta = document.createElement('textarea');
            ta.value = box.textContent || '';
            ta.style.position = 'fixed';
            ta.style.top = '-1000px';
            document.body.appendChild(ta);
            ta.select();
            var ok = false;
            try { ok = document.execCommand('copy'); } catch (e) { }
            document.body.removeChild(ta);
            toast(ok ? '已复制，可直接粘贴反馈' : '复制失败，请长按文字选择');
        });

        load();
    }

    window.__afterPlay = function () {
        try {
            if (!document.querySelector('.shell')) { return; }
            S.home.play = null;
            var v = current();
            if (v && v.type === 'tab' && v.tab === 'home') {
                renderHome();
            }
        } catch (e) { }
    };

    window.__openLog = function () {
        try {
            if (!document.querySelector('.shell')) { return; }
            var v = current();
            if (v && v.type === 'log') { renderLog(); return; }
            push({ type: 'log', fromTab: 'me' });
        } catch (e) { }
    };

    window.__transcode = function (pos) {
        try {
            var last = S.lastPlay;
            if (!last || !last.itemGuid) {
                toast('请重新选择要播放的视频');
                return;
            }
            toast('正在切换转码播放…', 1500);
            playWithWeb(last.itemGuid, last.title, last.seriesGuid, last.ctx, pos || 0);
        } catch (e) {
            toast('转码播放启动失败');
        }
    };

    window.__onBack = function () {
        if (document.getElementById('player')) {
            closePlayer();
            return true;
        }
        if (document.querySelector('.setup')) {
            return false;
        }
        return pop();
    };

    boot();
})();
