// Motor JS de MeisPlayer (se ejecuta en un WebView oculto sin red propia; la red pasa por Bridge.http / OkHttp).
// 1) solve(): resuelve los desafíos "n" y "sig" del reproductor de YouTube con el solver Unlicense de yt-dlp/ejs.
// 2) mint():  genera el PO token de YouTube ejecutando BotGuard, siguiendo el protocolo público documentado en LuanRT/BgUtils.
function http(method, url, headers, body) {
  var r = JSON.parse(Bridge.http(method, url, JSON.stringify(headers || {}), body || ''));
  if (r.status >= 400) throw new Error('HTTP ' + r.status);
  return r.body;
}
function u8ToB64(u) { var s = ''; for (var i = 0; i < u.length; i++) s += String.fromCharCode(u[i]); return btoa(s); }
function b64ToU8(s) {
  var b = atob(s.replace(/-/g, '+').replace(/_/g, '/').replace(/\./g, '='));
  var u = new Uint8Array(b.length); for (var i = 0; i < b.length; i++) u[i] = b.charCodeAt(i); return u;
}

var P = null;
function player() {
  if (P) return P;
  var t = http('GET', 'https://www.youtube.com/iframe_api');
  var id = /player\\?\/([0-9a-f]{8})\\?\//.exec(t)[1];
  var js = http('GET', 'https://www.youtube.com/s/player/' + id + '/player_ias.vflset/en_US/base.js');
  var m = /signatureTimestamp:(\d+)/.exec(js) || /\bsts:(\d+)/.exec(js);
  P = { id: id, js: js, sts: m ? +m[1] : 0, pre: null };
  return P;
}
window.playerInfo = async function () { var p = player(); return { id: p.id, sts: p.sts }; };

window.solve = async function (type, challenges) {
  var p = player(), reqs = [{ type: type, challenges: challenges }];
  var out = p.pre
    ? jsc.default({ type: 'preprocessed', preprocessed_player: p.pre, requests: reqs })
    : jsc.default({ type: 'player', player: p.js, requests: reqs, output_preprocessed: true });
  if (out.preprocessed_player) p.pre = out.preprocessed_player;
  var r = out.responses[0];
  if (r.type === 'error') throw new Error(String(r.error).slice(0, 200));
  return r.data;
};

var REQ_KEY = 'O43z0dpjhgX20SCx4KAo';
var JNN = { 'content-type': 'application/json+protobuf', 'x-goog-api-key': window.WEB_KEY, 'x-user-agent': 'grpc-web-javascript/0.1' };
var M = null;

async function initMinter() {
  var raw = JSON.parse(http('POST', 'https://www.youtube.com/api/jnn/v1/Create', JNN, JSON.stringify([REQ_KEY])));
  var ch = [];
  if (raw.length > 1 && typeof raw[1] === 'string') ch = JSON.parse(new TextDecoder().decode(b64ToU8(raw[1]).map(function (b) { return b + 97; })));
  else if (raw.length && typeof raw[0] === 'object') ch = raw[0];
  var wrappedScript = ch[1], wrappedUrl = ch[2], program = ch[4], globalName = ch[5];
  var script = Array.isArray(wrappedScript) ? wrappedScript.find(function (v) { return v && typeof v === 'string'; }) : null;
  var url = Array.isArray(wrappedUrl) ? wrappedUrl.find(function (v) { return v && typeof v === 'string'; }) : null;
  var code = script || http('GET', (url.indexOf('//') === 0 ? 'https:' : '') + url);
  (0, eval)(code);
  var vm = window[globalName], snap;
  vm.a(program, function (a) { snap = a; }, true, undefined, function () {}, [[], []]);
  var out = [];
  var resp = await new Promise(function (res, rej) {
    if (!snap) return rej(new Error('BotGuard: sin función de snapshot'));
    snap(res, [undefined, undefined, out, undefined]);
  });
  var it = JSON.parse(http('POST', 'https://www.youtube.com/api/jnn/v1/GenerateIT', JNN, JSON.stringify([REQ_KEY, resp])));
  var minter = await out[0](b64ToU8(it[0]));
  M = { minter: minter, exp: Date.now() + Math.min(it[1] || 3600, 3600) * 1000 - 60000 };
}

window.mint = async function (identifier) {
  if (!M || Date.now() > M.exp) await initMinter();
  var bytes = await M.minter(new TextEncoder().encode(identifier));
  return u8ToB64(bytes).replace(/\+/g, '-').replace(/\//g, '_');
};

async function callAsync(id, name, args) {
  try { Bridge.done(id, true, JSON.stringify(await window[name].apply(null, JSON.parse(args)))); }
  catch (e) { Bridge.done(id, false, String((e && e.message) || e).slice(0, 300)); }
}
