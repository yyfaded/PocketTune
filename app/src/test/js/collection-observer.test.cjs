const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const source = fs.readFileSync(path.join(__dirname, '../../main/assets/collection-observer.js'), 'utf8');
const tick = () => new Promise(resolve => setTimeout(resolve, 10));

function page(hostname = 'www.douyin.com', body = '{"aweme_list":[]}') {
  const messages = [];
  const requests = [];
  class XHR {
    open(method, url) { this.url = url; }
    addEventListener(event, callback) { this.callback = callback; }
    send(requestBody) { this.status = 200; this.responseText = body; this.callback(); }
  }
  const sandbox = {
    location: { hostname, href: 'https://' + hostname + '/' },
    document: { cookie: 'uid_tt=owner; userId=owner; sessionid=secret' },
    PocketTuneCollections: { postMessage: value => messages.push(JSON.parse(value)) },
    XMLHttpRequest: XHR, URL, URLSearchParams, Request, AbortController,
    setTimeout: (fn,ms)=>setTimeout(fn,ms===600 ? 0 : ms), clearTimeout,
    fetch: async (...args) => { requests.push(args); return new Response(typeof body === 'function' ? body(...args) : body, { status: 200 }); }
  };
  sandbox.window = sandbox;
  sandbox.top = sandbox;
  vm.runInNewContext(source, sandbox);
  return { sandbox, messages, requests };
}

test('fetch keeps the original response and reports only collection data', async () => {
  const { sandbox, messages } = page();
  const response = await sandbox.fetch('/aweme/v1/web/aweme/listcollection/');
  assert.equal(await response.text(), '{"aweme_list":[]}');
  await tick();
  assert.equal(messages.length, 1);
  assert.equal(messages[0].uid, 'owner');
  assert.ok(!JSON.stringify(messages).includes('secret'));
});

test('recommendations and third party responses are not sent', async () => {
  const { sandbox, messages } = page();
  await sandbox.fetch('/aweme/v1/web/aweme/feed/');
  await sandbox.fetch('https://evil.test/collect/list');
  await tick();
  assert.equal(messages.length, 0);
});

test('GraphQL Request objects and named read operations are observed', async () => {
  const { sandbox, messages } = page('www.kuaishou.com');
  const request = new Request('https://www.kuaishou.com/graphql', {
    method: 'POST', body: JSON.stringify({ operationName: 'visionProfileCollectPhotoList', query: 'query visionProfileCollectPhotoList { collection { id } }' })
  });
  await sandbox.fetch(request);
  await tick();
  assert.equal(messages[0].operation, 'visionProfileCollectPhotoList');
});

test('mutations never become collection reads', async () => {
  const { sandbox, messages } = page('www.kuaishou.com');
  await sandbox.fetch('/graphql', { method: 'POST', body: JSON.stringify({ operationName: 'CollectPhoto', query: 'mutation CollectPhoto { collect { id } }' }) });
  await tick();
  assert.equal(messages.length, 0);
});

test('XHR uses the category at request time', () => {
  const { sandbox, messages } = page();
  sandbox.PocketTuneCollectionCapture.kind = 'followed';
  const request = new sandbox.XMLHttpRequest();
  request.open('GET', '/aweme/v1/web/collects/video/list/');
  request.send();
  assert.equal(messages[0].kind, 'followed');
});

test('duplicate injection does not duplicate network capture', async () => {
  const { sandbox, messages } = page();
  vm.runInNewContext(source, sandbox);
  await sandbox.fetch('/aweme/v1/web/collects/video/list/');
  await tick();
  assert.equal(messages.length, 1);
});

test('captures official QR without exposing token while leaving response intact', async () => {
  const body = JSON.stringify({message: 'success', data: {qrcode_index_url: 'https://www.douyin.com/scan/test', token: 'private-token'}});
  const {sandbox, messages} = page('www.douyin.com', body);
  const response = await sandbox.fetch('https://login.douyin.com/passport/web/get_qrcode/');
  assert.equal(await response.text(), body);
  await tick();
  assert.equal(messages[0].value, 'https://www.douyin.com/scan/test');
  assert.ok(!JSON.stringify(messages).includes('private-token'));
});

test('captures fast QR image only from exact official endpoint', async () => {
  const body = JSON.stringify({result: 1, imageData: 'aGVsbG8=', qrLoginToken: 'private-token'});
  const {sandbox, messages} = page('www.kuaishou.com', body);
  await sandbox.fetch('https://id.kuaishou.com/rest/c/infra/ks/qr/start');
  await sandbox.fetch('https://evil.test/rest/c/infra/ks/qr/start');
  await tick();
  assert.equal(messages.length, 1);
  assert.equal(messages[0].type, 'qr');
  assert.ok(!JSON.stringify(messages).includes('private-token'));
});
test('observes scan and confirmation without forwarding QR credentials', async () => {
  const body = JSON.stringify({result:1, qrToken:'secret-qr-token'});
  const {sandbox,messages} = page('passport.kuaishou.com', body);
  await sandbox.fetch('https://id.kuaishou.com/rest/c/infra/ks/qr/scanResult');
  await sandbox.fetch('https://id.kuaishou.com/rest/c/infra/ks/qr/acceptResult');
  await tick();
  assert.deepEqual(messages.map(x=>x.state), ['scanned','confirmed']);
  assert.ok(!JSON.stringify(messages).includes('secret-qr-token'));
});

test('callback requires official host and a valid account id', async () => {
  const body = JSON.stringify({result:1,userId:12345,'kuaishou.server.webday7_st':'session-value',passToken:'secret-pass'});
  const {sandbox,messages} = page('passport.kuaishou.com',body);
  await sandbox.fetch('https://id.kuaishou.com/pass/kuaishou/login/qr/callback');
  await sandbox.fetch('https://evil.test/pass/kuaishou/login/qr/callback');
  await tick();
  assert.equal(messages.length,1); assert.equal(messages[0].id,'12345');
  assert.equal(messages[0].session,undefined);
  assert.ok(!JSON.stringify(messages).includes('session-value'));
  assert.ok(!JSON.stringify(messages).includes('secret-pass'));
});

test('accepts the official Douyin SSO QR endpoint', async () => {
  const body = JSON.stringify({message:'success',data:{qrcode_index_url:'https://www.douyin.com/scan/test'}});
  const {sandbox,messages} = page('www.douyin.com',body);
  await sandbox.fetch('https://sso.douyin.com/get_qrcode/'); await tick();
  assert.equal(messages.length,1); assert.equal(messages[0].platform,'douyin');
});

test('QR polling is a state update, not another QR image', async () => {
  const {sandbox,messages} = page('www.douyin.com', JSON.stringify({data:{status:'3'}}));
  await sandbox.fetch('https://sso.douyin.com/check_qrcode/'); await tick();
  assert.equal(messages[0].type,'qr_state');
  assert.equal(messages[0].state,'confirmed');
});

test('music responses are assigned by endpoint even if the native tab is own', async () => {
  const {sandbox,messages} = page();
  await sandbox.fetch('/aweme/v1/web/music/listcollection/'); await tick();
  assert.equal(messages[0].kind,'music');
});

test('likes and collection writes cannot be imported as saved works', async () => {
  const {sandbox,messages} = page();
  await sandbox.fetch('/aweme/v1/web/aweme/favorite/');
  await sandbox.fetch('/aweme/v1/web/collects/delete/');
  await tick(); assert.equal(messages.length,0);
});

test('video responses do not contaminate music even on a late request', async () => {
  const {sandbox,messages} = page();
  sandbox.PocketTuneCollectionCapture.kind='music';
  await sandbox.fetch('/aweme/v1/web/collects/video/list/');
  await tick(); assert.equal(messages.length,0);
});

test('continuous reading scrolls the page and stops on unchanged responses', () => {
  const {sandbox,messages} = page();
  const scroller = {scrollHeight:4000,clientHeight:700,scrollTop:0,getBoundingClientRect:()=>({width:600,height:700})};
  sandbox.document.scrollingElement=scroller;
  sandbox.document.querySelectorAll=()=>[];
  const callbacks=[];
  sandbox.setTimeout=cb=>{callbacks.push(cb); return callbacks.length;};
  sandbox.clearTimeout=()=>{};
  sandbox.getComputedStyle=()=>({overflowY:'auto'});
  sandbox.PocketTuneCollectionCapture.startReading();
  while(callbacks.length) callbacks.shift()();
  assert.ok(scroller.scrollTop>0);
  assert.equal(sandbox.PocketTuneCollectionCapture.reading,false);
  assert.equal(messages.at(-1).reason,'idle');
});

test('observed music reads paginate with original method and terminate at the last page', async () => {
  const {sandbox,messages,requests}=page('www.douyin.com', url => JSON.stringify({status_code:0,
    cursor:String(url).includes('cursor=1') ? 2 : 1, has_more:String(url).includes('cursor=1') ? 0 : 1,mc_list:[]}));
  await sandbox.fetch('/aweme/v1/web/music/listcollection/?cursor=0&count=20&a_bogus=old'); await tick();
  sandbox.PocketTuneCollectionCapture.kind='music';
  await sandbox.PocketTuneCollectionCapture.startReading(); await tick();
  assert.equal(requests.length,2);
  assert.ok(requests[1][0].includes('cursor=1'));
  assert.ok(!requests[1][0].includes('a_bogus'));
  assert.equal(requests[1][1].credentials,'include');
  assert.equal(messages.at(-1).reason,'end');
  assert.ok(messages.filter(m=>m.type==='collection').every(m=>!m.url.includes('?')));
});

test('an account change prevents replay of the previous account request', async () => {
  const {sandbox,requests}=page('www.douyin.com','{"cursor":1,"has_more":1,"mc_list":[]}');
  await sandbox.fetch('/aweme/v1/web/music/listcollection/?cursor=0'); await tick();
  sandbox.document.cookie='uid_tt=new-user';
  sandbox.document.querySelectorAll=()=>[];
  sandbox.PocketTuneCollectionCapture.kind='music';
  await sandbox.PocketTuneCollectionCapture.startReading();
  sandbox.PocketTuneCollectionCapture.stopReading();
  assert.equal(requests.length,1);
});

test('ordinary pending QR polling is not reported as a risk block', async () => {
  const {sandbox,messages}=page('www.kuaishou.com','{"result":2,"error_msg":"等待扫码"}');
  await sandbox.fetch('https://id.kuaishou.com/rest/c/infra/ks/qr/scanResult'); await tick();
  assert.equal(messages.length,0);
});

test('official risk message is preserved without credentials', async () => {
  const {sandbox,messages}=page('www.kuaishou.com','{"result":109,"error_msg":"存在风险，请使用手机号登录","token":"private"}');
  await sandbox.fetch('https://id.kuaishou.com/rest/c/infra/ks/qr/acceptResult'); await tick();
  assert.equal(messages[0].state,'risk');
  assert.equal(messages[0].msg,'存在风险，请使用手机号登录');
  assert.ok(!JSON.stringify(messages).includes('private'));
});

test('directory traversal reads actual folders and keeps their category', async () => {
  const {sandbox,messages,requests}=page('www.douyin.com',url=>String(url).includes('/collects/video/list/') ?
    '{"status_code":0,"cursor":0,"has_more":0,"aweme_list":[]}' :
    '{"status_code":0,"cursor":0,"has_more":0,"collects_list":[{"collects_id":"1234567890123456789"}]}');
  sandbox.PocketTuneCollectionCapture.kind='followed';
  await sandbox.fetch('/aweme/v1/web/collects/list/?cursor=0'); await tick();
  await sandbox.PocketTuneCollectionCapture.startReading(); await tick();
  assert.equal(requests.length,2);
  assert.ok(requests[1][0].includes('collects_id=1234567890123456789'));
  assert.equal(messages.filter(m=>m.type==='collection').at(-1).kind,'followed');
});
