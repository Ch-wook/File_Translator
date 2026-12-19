const {chromium}=require('playwright');
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict'),crypto=require('node:crypto');
const root=path.resolve(__dirname,'../..'),runtime=path.join(root,'.engine-cache/hangul/runtime/hangul');
const assets=path.join(root,'artifacts/open-fixtures/android-assets'),out=path.join(root,'artifacts/viewer');
fs.mkdirSync(out,{recursive:true});
const digest=b=>crypto.createHash('sha256').update(b).digest('hex');
(async()=>{
 const browser=await chromium.launch({headless:true,args:['--no-sandbox']});
 const context=await browser.newContext({viewport:{width:412,height:915},isMobile:true,hasTouch:true});
 const page=await context.newPage(),errors=[],external=[];
 page.on('pageerror',e=>errors.push(e.message));
 await context.addInitScript(()=>{
  window.__writes=0;
  window.DocumentStudio={describe:()=>JSON.stringify({name:'viewer-flow.hwpx',format:'hwpx',openIntent:'VIEW',viewState:JSON.parse(localStorage.getItem('viewer-state')||'null')}),
   loaded:()=>window.__ready=true,loadFailed:e=>window.__failure=e,setEditing:()=>true,
   saveViewState:v=>{window.__view=JSON.parse(v);localStorage.setItem('viewer-state',v);},beginWrite:()=>{window.__writes++;return false;},
   closeEditor:()=>{window.__closed=true},requestDiscard:()=>{}};
 });
 await context.route('**/*',route=>{
  const u=new URL(route.request().url());if(u.hostname!=='hangul.documentstudio.local'){external.push(u.href);return route.fulfill({status:403,body:'blocked'});}
  const f=u.pathname==='/document'?path.join(assets,'viewer-flow.hwpx'):path.join(runtime,u.pathname==='/'?'index.html':decodeURIComponent(u.pathname).slice(1));
  if(!f.startsWith(runtime+path.sep)&&!f.startsWith(assets+path.sep))return route.fulfill({status:403,body:'blocked'});
  if(!fs.existsSync(f))return route.fulfill({status:404,body:'missing'});
  const type={'.html':'text/html','.js':'text/javascript','.css':'text/css','.wasm':'application/wasm','.woff2':'font/woff2','.woff':'font/woff','.ttf':'font/ttf','.json':'application/json'}[path.extname(f)]||'application/octet-stream';
  return route.fulfill({body:fs.readFileSync(f),contentType:type});
 });
 try {
  await page.goto('https://hangul.documentstudio.local/');
  await page.waitForFunction(()=>window.__ready||window.__failure,null,{timeout:90000});
  assert.equal(await page.evaluate(()=>window.__failure),undefined);
  const frame=page.frames().find(f=>f.url().includes('/engine/index.html'));
  const call=(method,...args)=>frame.evaluate(({method,args})=>window.rhwpStudio.documentStudio[method](...args),{method,args});
  const info=await call('info');assert.ok(info.pages>5,JSON.stringify(info));
  await call('goToPage',info.pages-1);
  await frame.waitForFunction(count=>window.rhwpStudio.documentStudio.pageState().page===count-1,info.pages);
  const first=await call('pdfPage',0),last=await call('pdfPage',info.pages-1);
  assert.notEqual(digest(Buffer.from(first.png,'base64')),digest(Buffer.from(last.png,'base64')));
  const result={pages:info.pages,lastPageReached:true,distinctFirstLast:true,documentWrites:await page.evaluate(()=>window.__writes),errors,external};
  assert.deepEqual(errors,[]);assert.deepEqual(external,[]);assert.equal(result.documentWrites,0);
  fs.writeFileSync(path.join(out,'hwpx-flow-results.json'),JSON.stringify(result,null,2));
  await page.screenshot({path:path.join(out,'hwpx-flow-last.png')});console.log('NATURAL_FLOW_VIEWER',JSON.stringify(result));
 } finally {await context.close();await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
