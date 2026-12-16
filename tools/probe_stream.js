(async function () {
    var H = { 'Content-Type': 'application/json' };
    function post(p, b) {
        var ctl = new AbortController();
        var t = setTimeout(function () { ctl.abort(); }, 8000);
        return fetch(p, { method: 'POST', headers: H, body: JSON.stringify(b), signal: ctl.signal })
            .then(function (r) { return r.text(); })
            .then(function (t2) { clearTimeout(t); return JSON.parse(t2); })
            .catch(function (e) { clearTimeout(t); return { __err: String(e) }; });
    }
    function unwrap(j) { return j && j.data !== undefined ? j.data : j; }

    var r1 = unwrap(await post('/v/api/v1/item/list', {
        ancestor_guid: '', tags: { type: ['Movie', 'TV', 'Directory', 'Video'] },
        exclude_grouped_video: 1, sort_column: 'create_time', sort_type: 'DESC', page_size: 60
    }));
    if (r1 && r1.__err) { return 'item/list err: ' + r1.__err; }
    var list = (r1 && (r1.list || r1.items)) || [];
    var hit = list.filter(function (x) {
        return String(x.title || x.tv_title || '').indexOf('斗破苍穹') >= 0;
    })[0];
    if (!hit) {
        return 'NOT FOUND (' + list.length + ' items): ' +
            list.slice(0, 10).map(function (x) { return x.title || x.tv_title; }).join(' | ');
    }
    var info = unwrap(await post('/v/api/v1/play/info', { item_guid: hit.guid }));
    if (!info || !info.media_guid) { return 'no media_guid: ' + JSON.stringify(info).slice(0, 300); }

    var st = unwrap(await post('/v/api/v1/stream', {
        header: { user_agent: ['trim_player'] }, level: 1,
        media_guid: info.media_guid,
        ip: '0123456789abcdef0123456789abcdef'
    }));
    if (st && st.__err) { return 'stream err: ' + st.__err; }
    if (!st) { return 'stream empty'; }

    return JSON.stringify({
        title: hit.title || hit.tv_title,
        media_guid: info.media_guid,
        cloud: st.cloud_storage_info || null,
        header: st.header || null,
        video: st.video_stream || null,
        audio: (st.audio_streams || [])[0] || null,
        qualities: (st.direct_link_qualities || []).map(function (l) {
            return { res: l.resolution || '', m3u8: !!l.is_m3u8, head: String(l.url || '').slice(0, 110) };
        })
    }, null, 1);
})()
