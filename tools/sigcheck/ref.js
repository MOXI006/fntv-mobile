const crypto = require('crypto');
const fs = require('fs');

const API_KEY = 'NDzZTVxnRKP8Z0jXg1VAMonaG8akvh';
const API_SECRET = '16CCEB3D-AB42-077D-36A1-F355324E4237';
const NONCE = '123456';
const TS = 1700000000000;

const md5 = (s) => crypto.createHash('md5').update(s, 'utf8').digest('hex');

function parseUrl(o) {
    const [s, a] = o.split('?');
    const c = a
        ? a.split('&').reduce((et, tt) => {
              const [rt, st] = tt.split('=');
              return st !== 'undefined' && st !== 'null' && (et[rt] = st), et;
          }, {})
        : {};
    return [s, c];
}

function hashSignatureData(o = '') {
    try {
        const s = o.replace(/%(?![0-9A-Fa-f]{2})/g, '%25');
        const a = decodeURIComponent(s);
        return md5(a);
    } catch (s) {
        return md5(o);
    }
}

function stringifyParams(o = {}) {
    const s = new URLSearchParams();
    for (const a of Object.keys(o).sort())
        o[a] !== undefined && o[a] !== null && s.append(a, o[a]);
    return s.toString().replace(/\+/g, '%20');
}

function generateSignature({ method, url, data, params }) {
    const isGet = (method || '').toUpperCase() === 'GET';
    const [path, queryFromUrl] = parseUrl(url || '');
    const raw = isGet
        ? stringifyParams({ ...(params || {}), ...queryFromUrl })
        : data
          ? JSON.stringify(data)
          : '';
    const st = hashSignatureData(raw);
    const lt = [API_KEY, path, NONCE, String(TS), st, API_SECRET].join('_');
    return { path, raw, sign: md5(lt) };
}

const CASES = [
    ['GET', '/v/api/v1/sys/config', '', ''],
    ['GET', '/v/api/v1/play/list', '', ''],
    ['GET', '/v/api/v1/stream/list/abc-123', 'before_play=1', ''],
    ['GET', '/v/api/v1/stream/list/abc-123', '', ''],
    ['GET', '/v/api/v1/item/xyz-guid', '', ''],
    ['POST', '/v/api/v1/login', '', '{"app_name":"trimemedia-web","username":"admin","password":"p@ss%word&x=1"}'],
    ['POST', '/v/api/v1/item/list', '', '{"ancestor_guid":"lib-1","page":1,"page_size":30}'],
    ['POST', '/v/api/v1/play/play', '', '{"media_guid":"m1","play_type":0}'],
    ['GET', '/v/api/v1/sys/img/92/17/poster.jpg', 'w=200', ''],
    ['GET', '/v/api/v1/item/list', 'page=2&page_size=30&ancestor_guid=x', ''],
    ['POST', '/v/api/v1/play/record', '', '{"media_guid":"m1","position":120,"duration":1440,"state":1}'],
    ['GET', '/v/api/v1/episode/list/guid-1', 'season_guid=undefined&page=1', ''],
];

const URI_CASES = [
    'before_play=1',
    'w=200',
    'a%20b',
    'a+b',
    '100%25',
    'stray%zz',
    '%E5%8D%83%E4%B8%8E%E5%8D%83%E5%AF%BB',
    '%E4%B8%AD%E6%96%87%20mix+plus',
    '',
    'plain',
];

const lines = [];
for (let i = 0; i < CASES.length; i++) {
    const [method, path, query, body] = CASES[i];
    const url = query ? `${path}?${query}` : path;

    const r = generateSignature({
        method,
        url,
        data: method === 'GET' ? undefined : JSON.parse(body),
    });
    lines.push(`CASE ${i} ${method} ${r.path} data=[${r.raw}] sign=${r.sign}`);
}
for (let i = 0; i < URI_CASES.length; i++) {
    let v;
    try {
        v = decodeURIComponent(URI_CASES[i].replace(/%(?![0-9A-Fa-f]{2})/g, '%25'));
    } catch (e) {
        v = URI_CASES[i];
    }
    lines.push(`UDEC ${i} [${v}]`);
}

fs.writeFileSync(process.argv[2] || 'js_out.txt', lines.join('\n') + '\n', 'utf8');
console.log('written js_out.txt');
