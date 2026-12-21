(function () {
  if (window.top !== window || window.__ptLoginAutoInit) return;
  window.__ptLoginAutoInit = true;
  const state = { done: false, clicked: false, challenge: false, startTime: Date.now() };
  const send = value => { try { PocketTuneCollections.postMessage(JSON.stringify(value)); } catch (_) {} };
  let target = null, lastClick = 0;
  function visible(el) {
    if (!el || el.isConnected === false) return false;
    const style = getComputedStyle(el);
    return style.display !== 'none' && style.visibility !== 'hidden' && style.opacity !== '0';
  }
  function findChallenge() {
    const frame = Array.from(document.querySelectorAll('iframe')).find(el => {
      const src = (el.getAttribute('src') || '').toLowerCase();
      const box = el.getBoundingClientRect();
      const verificationPage = /验证码|安全验证/.test(document.title || '');
      const mayBecomeVisible = verificationPage && /verifycenter|captcha/.test(src) &&
        getComputedStyle(el).display !== 'none' && el.isConnected !== false;
      return /captcha|verifycenter|security|risk/.test(src) && (visible(el) || mayBecomeVisible) && box.width >= 100 && box.height >= 50;
    });
    if (frame) return frame;
    const candidates = Array.from(document.querySelectorAll('[id],[class]')).filter(el => {
      if (!visible(el)) return false;
      const name = String(el.id || '') + ' ' + String(el.className || '');
      if (!/captcha|verify[-_]?container|verification[-_]?container|slider[-_]?captcha/i.test(name)) return false;
      const box = el.getBoundingClientRect();
      return box.width >= 180 && box.height >= 80 && box.width <= innerWidth && box.height <= innerHeight;
    });
    return candidates.sort((a, b) => {
      const x = a.getBoundingClientRect(), y = b.getBoundingClientRect();
      return x.width * x.height - y.width * y.height;
    })[0] || null;
  }
  function tick() {
    const found = findChallenge();
    if (found && !state.challenge) {
      target = found;
      state.challenge = true;
      send({type:'verification', active:true});
      return;
    }
    if (state.challenge && (!target || !target.isConnected || !visible(target))) {
      target = null;
      state.challenge = false;
      state.clicked = false;
      send({type:'verification', active:false});
    }
    if (state.challenge || state.done) return;
    const now = Date.now();
    if (now - state.startTime < 300) return;

    // 1. Kuaishou: 居中登录卡片，隐藏装饰横幅
    if (typeof location !== 'undefined' && location.hostname.includes('kuaishou.com')) {
      const text = document.body ? (document.body.innerText || '') : '';
      if (text.includes('跳转地址不合法')) {
        // 若已完成校验并生成 Cookie，发生回调拦截时自动引导至主站
        const match = document.cookie.split(';').map(x => x.trim()).find(x => x.startsWith('userId=') || x.startsWith('user_id='));
        if (match) {
          location.href = 'https://www.kuaishou.com/';
          return;
        }
      }
      const banner = document.querySelector('.banner, .login-left-banner, [class*="left-banner"], [class*="banner-container"]');
      if (banner && banner.style.display !== 'none') banner.style.display = 'none';
      const content = document.querySelector('.login-content, .platform-login-content, .account-login, .login-box, .platform-login');
      if (content && content.style.margin !== '0px auto') {
        content.style.margin = '0 auto';
        content.scrollIntoView({ behavior: 'instant', block: 'center', inline: 'center' });
      }
    }

    // 2. Douyin: 若在首页且登录弹窗未弹出，自动点击右上角登录调出手机号登录弹窗
    if (typeof location !== 'undefined' && location.hostname.includes('douyin.com')) {
      if (state.clicked && now - lastClick < 3000) return;
      const modal = document.querySelector('[class*="login-modal"], [class*="login-container"], [data-e2e="login-modal"]');
      if (!modal) {
        const buttons = Array.from(document.querySelectorAll('button,a,[role="button"],[data-e2e],div,span'));
        for (const node of buttons.reverse()) {
          const text = (node.textContent || '').trim().replace(/\s+/g, '');
          if (!/^(登录|立即登录|登录\/注册|登录注册|注册\/登录)$/.test(text) || !visible(node) || !node.getClientRects().length) continue;
          const rect = node.getBoundingClientRect();
          if (rect.width > 240 || rect.height > 120 || rect.width < 30 || rect.height < 15) continue;
          state.clicked = true; lastClick = now;
          node.click();
          break;
        }
      }
    }
  }
  setInterval(tick, 500);
  if (document.readyState !== 'loading') tick();
  else document.addEventListener('DOMContentLoaded', tick, {once:true});
})();
