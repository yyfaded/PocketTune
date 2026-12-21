const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const source = fs.readFileSync(path.join(__dirname, '../../main/assets/short-video-login.js'), 'utf8');

function setup({challenge=false, unsafe=false, inline=false, hiddenFrame=false} = {}) {
  const messages = []; let tick; let clicks = 0; let isolated = false; let connected = true;
  const button = {textContent:'登录', getClientRects:()=>[{}], getBoundingClientRect:()=>({width:60,height:40}), click:()=>clicks++, contains:()=>false};
  const frame = {isConnected:true, getBoundingClientRect:()=>({width:320,height:200}), getAttribute:()=> 'https://rmc.bytedance.com/verifycenter/captcha/v2', setAttribute:()=>{}, removeAttribute:()=>{}, contains:()=>false};
  const other = {contains:()=>false};
  const inlineWidget = {id:'captcha-container',className:'',isConnected:true,getBoundingClientRect:()=>({width:320,height:180}),setAttribute:()=>{},removeAttribute:()=>{},contains:()=>false};
  const root = {contains:x=>x===frame || x===inlineWidget};
  let naturallyHidden = hiddenFrame;
  const doc = {title: hiddenFrame ? '验证码中间页' : '', readyState:'complete', documentElement:{}, head:{appendChild:()=>{isolated=true;}},
    createElement:()=>({remove:()=>{isolated=false;}}), addEventListener:()=>{},
    querySelectorAll(selector) { if (selector==='iframe') return challenge && connected && !inline ? [frame] : [];
      if (selector==='[id],[class]') return challenge && connected && inline ? [inlineWidget] : [];
      if (selector==='body *') return challenge ? [root,inline ? inlineWidget : frame,other] : [button];
      return [button]; }};
  const sandbox = {document:doc, PocketTuneCollections:{postMessage:s=>messages.push(JSON.parse(s))},
    getComputedStyle:el=>({display:'block',visibility: (isolated && el===other && !unsafe) || (!isolated && el===frame && naturallyHidden) ? 'hidden':'visible'}),
    innerWidth:800,innerHeight:600,setInterval:fn=>{tick=fn}};
  sandbox.window=sandbox; sandbox.top=sandbox;
  vm.runInNewContext(source,sandbox);
  return {messages,sandbox,setHidden:value=>{naturallyHidden=value},show:()=>{challenge=true},get clicks(){return clicks}, tick:()=>tick(), disconnect:()=>{connected=false; frame.isConnected=false; inlineWidget.isConnected=false}};
}

test('opens the official login button once',()=>{const p=setup();p.tick();assert.equal(p.clicks,1)});
test('isolates the verification iframe and resumes login after it closes',()=>{
  const p=setup({challenge:true});assert.equal(p.messages[0].active,true);assert.equal(p.clicks,0);
  p.disconnect();p.tick();assert.equal(p.messages[1].active,false);assert.equal(p.clicks,1);
});
test('does not expose the page if verification isolation fails',()=>{
  const p=setup({challenge:true,unsafe:true});assert.equal(p.messages.length,0);assert.equal(p.clicks,0);
});

test('keeps detecting challenges after QR and handles inline verification',()=>{
  const q=setup({inline:true});q.sandbox.PocketTuneLoginAutomation.done=true;q.show();q.tick();assert.equal(q.messages[0].active,true);
});

test('clicks the official Kuaishou QR switch once', () => {
  let clicks=0, tick; const qr={isConnected:true,getClientRects:()=>[{}],click:()=>clicks++};
  const document={readyState:'complete',querySelector:s=>s==='.platform-switch-pc'?qr:null,querySelectorAll:()=>[],addEventListener:()=>{}};
  const sandbox={document,location:{hostname:'passport.kuaishou.com'},getComputedStyle:()=>({display:'block',visibility:'visible'}),setInterval:f=>tick=f};
  sandbox.window=sandbox;sandbox.top=sandbox;vm.runInNewContext(source,sandbox);
  sandbox.PocketTuneLoginAutomation.clicked=false;tick();assert.equal(clicks,1);
});


test('surfaces a real initially hidden verification iframe and detects when it closes',()=>{
  const p=setup({challenge:true,hiddenFrame:true});assert.equal(p.messages[0].active,true);
  p.setHidden(false);p.tick();assert.equal(p.messages.length,1);
  p.setHidden(true);p.tick();assert.equal(p.messages[1].active,false);
});
