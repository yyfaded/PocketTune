(function () {
  if (window.PocketTuneCollectionCapture) return;
  const mainFrame = window.top === window;
  const state = { kind: 'own', active: true, user: null, responses: 0, reading: false };
  window.PocketTuneCollectionCapture = state;
  const reads = new Map();
  let readGeneration = 0;
  function send(value) {
    try { PocketTuneCollections.postMessage(JSON.stringify(value)); } catch (_) {}
  }
  function uid() {
    const names = location.hostname.endsWith('douyin.com') ? ['uid_tt', 'uid_tt_ss', 'passport_user_id'] : ['userId', 'user_id'];
    for (const name of names) {
      const match = document.cookie.split(';').map(x => x.trim()).find(x => x.startsWith(name + '='));
      if (match) return decodeURIComponent(match.slice(name.length + 1));
    }
    return state.user && state.user.id || '';
  }
  function requestInfo(input, init) {
    try {
      const url = new URL(typeof input === 'string' ? input : input.url, location.href);
      const own = location.hostname.endsWith('douyin.com') ? 'douyin.com' : 'kuaishou.com';
      if (url.protocol !== 'https:' || !(url.hostname === own || url.hostname.endsWith('.' + own))) return null;
      const douyinQr = url.hostname.endsWith('douyin.com') && /\/(get_qrcode|qrcode)\/?$/.test(url.pathname);
      const kuaishouQr = url.hostname === 'id.kuaishou.com' && url.pathname === '/rest/c/infra/ks/qr/start';
      if (douyinQr || kuaishouQr)
        return { qr: true, platform: kuaishouQr ? 'kuaishou' : 'douyin' };
      if (url.hostname === 'id.kuaishou.com' &&
          ['/rest/c/infra/ks/qr/scanResult', '/rest/c/infra/ks/qr/acceptResult', '/pass/kuaishou/login/qr/callback'].includes(url.pathname))
        return { authStage: url.pathname.split('/').pop(), platform: 'kuaishou' };
      if (url.hostname.includes('douyin.com') &&
          (url.pathname.includes('check_qrconnect') || url.pathname.includes('check_qrcode') || url.pathname.includes('check_qr')))
        return { authStage: 'check_qrconnect', platform: 'douyin' };
      if (!mainFrame) return null;
      let operation = '';
      const body = init && init.body;
      if (typeof body === 'string' && body[0] === '{') {
        const json = JSON.parse(body);
        if (/^\s*mutation\b/.test(json.query || '')) return null;
        operation = json.operationName || (json.query || '').match(/query\s+(\w+)/)?.[1]
          || (json.query || '').match(/\{\s*(\w+)/)?.[1] || '';
      }
      // Douyin aweme/favorite is LIKED works, not saved collections.
      const collection = /collect|favorite/i.test(url.pathname + ' ' + operation) &&
        !/\/aweme\/favorite\//.test(url.pathname);
      const self = /\/user\/profile\/self\//.test(url.pathname) || /^(currentUser|visionCurrentUser)$/i.test(operation);
      if ((!collection || !state.active) && !self) return null;
      if (/delete|remove|cancel|create|update|mutation/i.test(operation)) return null;
      if (/delete|remove|cancel|create|update|add|mutation/i.test(url.pathname)) return null;
      const music = /music/i.test(url.pathname + ' ' + operation);
      // A music response belongs to music even when the user has not changed the native tab.
      // Non-music responses while viewing music are ignored rather than mislabelled.
      if (!self && !music && state.kind === 'music') return null;
      return { url: url.href, operation, kind: music ? 'music' : state.kind, uid: uid(), self,
        method: (init && init.method) || (input && input.method) || (body ? 'POST' : 'GET'), body };
    } catch (_) { return null; }
  }
  function receive(info, text) {
    if (!info || typeof text !== 'string' || text.length > 3000000) return;
    try {
      const data = JSON.parse(text);
      if (info.qr) {
        if (info.platform === 'douyin') {
          const qval = data.data?.qrcode_index_url || data.data?.qrcode || data.qrcode_index_url || data.qrcode;
          if (typeof qval === 'string' && qval.length > 5)
            send({ type: 'qr', platform: 'douyin', value: qval });
        }
        if (info.platform === 'kuaishou' && data.result === 1 && typeof data.imageData === 'string')
          send({ type: 'qr', platform: 'kuaishou', value: data.imageData });
        return;
      }
      if (info.authStage) {
        if (info.platform === 'kuaishou') {
          if (data.result === 1) {
            if (info.authStage === 'scanResult') send({type:'qr_state', platform:'kuaishou', state:'scanned'});
            if (info.authStage === 'acceptResult') send({type:'qr_state', platform:'kuaishou', state:'confirmed'});
            if (info.authStage === 'callback') {
              const id = String(data.userId || '');
              if (/^[0-9]{1,32}$/.test(id)) send({type:'qr_callback', platform:'kuaishou', id});
            }
          } else {
            const message = String(data.error_msg || data.errorMessage || '');
            // Non-success scan polling also means "not scanned yet". Do not invent risk.
            if (/风险|risk|验证|captcha|限制/i.test(message))
              send({type:'qr_state', platform:'kuaishou', state:'risk', msg:message.slice(0,160)});
            else if (/过期|失效|expire/i.test(message))
              send({type:'qr_state', platform:'kuaishou', state:'expired'});
          }
        } else if (info.platform === 'douyin') {
          const status = String(data.data?.status || '');
          if (status === 'scanned' || status === '2') send({type:'qr_state', platform:'douyin', state:'scanned'});
          else if (status === 'confirmed' || status === '3') send({type:'qr_state', platform:'douyin', state:'confirmed'});
          else if (status === 'expired' || status === '5') send({type:'qr_state', platform:'douyin', state:'expired'});
        }
        return;
      }
      if (info.self) {
        const user = data.user || data.data?.currentUser || data.data?.visionCurrentUser;
        if (user && (user.uid || user.userId || user.id)) {
          state.user = { id: String(user.uid || user.userId || user.id), name: user.nickname || user.name || user.userName || '' };
          send({ type: 'profile', user: state.user });
        }
        return;
      }
      state.responses++;
      // Keep request templates inside the official page, never in the native bridge/storage.
      // Replaying only observed reads avoids guessing private endpoints for the other categories.
      reads.set(info.kind, {info, data});
      const publicUrl = new URL(info.url);
      publicUrl.search = ''; publicUrl.hash = '';
      send({ type: 'collection', url: publicUrl.href, operation: info.operation, kind: info.kind,
        uid: info.uid || uid(), body: text });
    } catch (_) {}
  }
  const originalFetch = window.fetch;
  window.fetch = function(input, init) {
    const info = typeof Request !== 'undefined' && input instanceof Request && !(init && init.body)
      ? input.clone().text().then(body => requestInfo(input, { body, method: input.method })).catch(() => null)
      : Promise.resolve(requestInfo(input, init));
    return originalFetch.apply(this, arguments).then(async response => {
      const meta = await info;
      if (meta && response.ok) response.clone().text().then(text => receive(meta, text)).catch(() => {});
      return response;
    });
  };
  const originalOpen = XMLHttpRequest.prototype.open;
  const originalSend = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.open = function(method, url) {
    this.__ptUrl = url;
    this.__ptMethod = method;
    return originalOpen.apply(this, arguments);
  };
  XMLHttpRequest.prototype.send = function(body) {
    const info = requestInfo(this.__ptUrl, { body, method: this.__ptMethod });
    this.addEventListener('loadend', () => {
      if (this.status < 200 || this.status >= 300) return;
      try { receive(info, this.responseType === 'json' ? JSON.stringify(this.response) : this.responseText); } catch (_) {}
    }, { once: true });
    return originalSend.apply(this, arguments);
  };

  // Operate the official site's own controls so its cookies/signing/pagination stay intact.
  // Exact labels only; never click save/like/follow/delete controls or guess private APIs.
  function clickLabel(labels) {
    const candidates = Array.from(document.querySelectorAll('a,button,[role="tab"],[role="button"],span'));
    for (const label of labels) {
      const node = candidates.find(el => (el.textContent || '').trim() === label &&
        el.getBoundingClientRect().width > 0 && el.getBoundingClientRect().height > 0);
      if (node) { node.click(); return true; }
    }
    return false;
  }
  state.openCategory = function(kind) {
    state.stopReading();
    state.kind = kind;
    const labels = kind === 'music' ? ['音乐收藏', '收藏音乐', '音乐'] :
      kind === 'followed' ? ['关注的收藏夹', '关注收藏夹'] : ['我的收藏夹', '收藏夹', '收藏'];
    const found = clickLabel(labels);
    send({type:'navigation', found, kind});
    return found;
  };
  state.openLogin = function(mode) {
    const labels = mode === 'phone' ? ['手机号登录', '短信登录', '验证码登录', '手机登录'] : ['扫码登录', '二维码登录'];
    const found = clickLabel(labels);
    if (!found && clickLabel(['登录'])) setTimeout(()=>clickLabel(labels),500);
    send({type:'login_navigation',mode,found});
    return found;
  };
  state.stopReading = function() {
    readGeneration++;
    state.reading = false;
    if (state.timer) clearTimeout(state.timer);
    state.timer = null;
  };
  function pageCursor(data, depth = 0) {
    if (!data || typeof data !== 'object' || depth > 5) return null;
    if ('pcursor' in data) return {key:'pcursor', value:String(data.pcursor || ''), more: !!data.pcursor && data.pcursor !== 'no_more'};
    if ('has_more' in data && ('cursor' in data || 'max_cursor' in data)) {
      const key = 'cursor' in data ? 'cursor' : 'max_cursor';
      return {key, value:String(data[key]), more:data.has_more === true || Number(data.has_more) === 1};
    }
    for (const value of Object.values(data)) {
      if (!Array.isArray(value)) { const found = pageCursor(value, depth + 1); if (found) return found; }
    }
    return null;
  }
  function nextRequest(info, cursor) {
    const url = new URL(info.url);
    // Page-generated signatures cannot be reused after changing the cursor. The current
    // website fetch wrapper gets the request so its signing layer can run again.
    ['a_bogus','X-Bogus','signature','_signature'].forEach(k => url.searchParams.delete(k));
    const init = {method:info.method, credentials:'include'};
    if (info.method.toUpperCase() === 'POST' && typeof info.body === 'string') {
      if (info.body.trim().startsWith('{')) {
        const body = JSON.parse(info.body);
        const variables = body.variables || body;
        const key = ['pcursor','cursor','max_cursor'].find(k => k in variables);
        if (!key) return null;
        variables[key] = typeof variables[key] === 'number' ? Number(cursor.value) : cursor.value;
        init.body = JSON.stringify(body); init.headers = {'Content-Type':'application/json'};
      } else {
        const body = new URLSearchParams(info.body);
        const key = ['pcursor','cursor','max_cursor'].find(k => body.has(k));
        if (!key) return null;
        body.set(key,cursor.value); init.body=body.toString();
        init.headers={'Content-Type':'application/x-www-form-urlencoded'};
      }
    } else {
      const key = ['pcursor','cursor','max_cursor'].find(k => url.searchParams.has(k)) || cursor.key;
      url.searchParams.set(key,cursor.value);
    }
    return {url:url.href,init};
  }
  async function readPages(record, generation, budget, onPage = () => {}) {
    let data = record.data;
    onPage(data);
    const seen = new Set();
    for (let page = 0; page < 60 && state.reading && generation === readGeneration; page++) {
      const cursor = pageCursor(data);
      if (!cursor || !cursor.more || seen.has(cursor.value)) return 'end';
      seen.add(cursor.value);
      const next = nextRequest(record.info, cursor);
      if (!next) return 'unsupported';
      if (budget.remaining-- <= 0) return 'limit';
      await new Promise(resolve => setTimeout(resolve,600));
      if (!state.reading || generation !== readGeneration) return 'stopped';
      const controller = new AbortController();
      const timer = setTimeout(()=>controller.abort(),12000);
      try {
        const response = await window.fetch(next.url,{...next.init,signal:controller.signal});
        if (!response.ok) return 'error';
        data = await response.json();
        if ((data.status_code !== undefined && data.status_code !== 0) ||
            (data.result !== undefined && data.result !== 1) || data.errors) return 'verification';
        onPage(data);
      } finally { clearTimeout(timer); }
    }
    return 'limit';
  }
  state.startReading = async function() {
    state.stopReading();
    state.reading = true;
    const generation = readGeneration;
    const record = reads.get(state.kind);
    // Use an account-bound response already seen in this page. New pages/accounts must
    // produce their own response; a previous user's pagination is never replayed.
    if (record && record.info.uid && record.info.uid === uid() && pageCursor(record.data)) {
      send({type:'reading',active:true});
      let reason;
      try {
        const budget = {remaining:80};
        const folders = new Set();
        const directory = new URL(record.info.url).pathname === '/aweme/v1/web/collects/list/';
        reason = await readPages(record,generation,budget,data => {
          if (directory) for (const folder of data.collects_list || []) {
            if (typeof folder.collects_id === 'string' && /^\d+$/.test(folder.collects_id)) folders.add(folder.collects_id);
          }
        });
        // The observed directory determines own/followed classification. Each folder's
        // contents use the web protocol documented in F2's Douyin models/api, not music metadata.
        if (directory && reason === 'end') for (const id of folders) {
          if (!state.reading || generation !== readGeneration || budget.remaining-- <= 0) { reason='limit'; break; }
          const url = new URL(record.info.url);
          url.pathname='/aweme/v1/web/collects/video/list/';
          url.searchParams.set('collects_id',id);
          url.searchParams.set('cursor','0'); url.searchParams.set('count','20');
          ['a_bogus','X-Bogus','signature','_signature'].forEach(k=>url.searchParams.delete(k));
          await new Promise(resolve=>setTimeout(resolve,600));
          if (!state.reading || generation !== readGeneration) break;
          const controller = new AbortController();
          const timer = setTimeout(()=>controller.abort(),12000);
          let response, data;
          try {
            response=await window.fetch(url.href,{credentials:'include',signal:controller.signal});
            data=await response.json();
          } finally { clearTimeout(timer); }
          if (!response.ok || data.status_code !== 0) { reason='verification'; break; }
          reason=await readPages({info:{...record.info,url:url.href,method:'GET',body:undefined},data},generation,budget);
          if (reason !== 'end') break;
        }
      } catch (_) { reason='error'; }
      if (generation === readGeneration) {
        state.stopReading();
        send({type:'reading',active:false,reason});
      }
      return;
    }
    let steps = 0, idle = 0, previous = state.responses;
    const step = function() {
      if (!state.reading) return;
      idle = state.responses === previous ? idle + 1 : 0;
      previous = state.responses;
      if (++steps > 80 || idle >= 10) {
        state.stopReading();
        send({type:'reading', active:false, reason: idle >= 10 ? 'idle' : 'limit'});
        return;
      }
      const nodes = [document.scrollingElement, ...document.querySelectorAll('main,section,div')].filter(Boolean);
      // Find a visible scroll container instead of assuming the document scrolls (both sites use SPAs).
      const scroller = nodes.filter(el => el.scrollHeight > el.clientHeight + 40 && el.clientHeight > 120 &&
        el.getBoundingClientRect().width > 100 &&
        (el === document.scrollingElement || /auto|scroll/.test(getComputedStyle(el).overflowY)))
        .sort((a,b) => b.clientHeight - a.clientHeight)[0];
      if (scroller) scroller.scrollTop += Math.max(160, scroller.clientHeight * 0.8);
      state.timer = setTimeout(step, 900);
    };
    send({type:'reading', active:true});
    step();
  };
})();
