const {test}=require('node:test');
const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),{JSDOM}=require('jsdom');
function picker(){
 const d=new JSDOM('<body><section></section>',{url:'https://editor.local',runScripts:'outside-only'}),w=d.window,picked=[];
 w.eval(fs.readFileSync(path.join(__dirname,'../../shared/editor-ui/dist/studio-editor-ui.js'),'utf8'));
 const panel=w.document.querySelector('section');
 const start=()=>w.StudioEditorUI.fontPicker(panel,{fonts:['Nanum Gothic','Lato','Nanum Gothic'],current:'Lato',onPick:n=>picked.push(n),preview:()=>true,key:'test-fonts'});
 start();const button=n=>[...panel.querySelectorAll('button')].find(b=>b.getAttribute('aria-label')===n||b.textContent===n);
 return {w,d,panel,picked,button,options:()=>[...panel.querySelectorAll('[role=option]')].map(b=>b.getAttribute('aria-label'))};
}
test('font favorites and script filtering use only real engine catalog entries',()=>{
 const s=picker();try{
  assert.deepEqual(s.options(),['Nanum Gothic','Lato']);
  s.button('한국어').click();assert.deepEqual(s.options(),['Nanum Gothic']);
  s.button('Nanum Gothic 즐겨찾기').click();s.button('즐겨찾기').click();assert.deepEqual(s.options(),['Nanum Gothic']);
  assert.deepEqual(JSON.parse(s.w.localStorage.getItem('test-fonts-favorites')),['Nanum Gothic']);
  s.button('Nanum Gothic 즐겨찾기').click();assert.deepEqual(s.options(),[]);
  s.button('영문·기타').click();assert.deepEqual(s.options(),['Lato']);
 }finally{s.d.window.close();}
});
test('font pick keeps selection state and recent ordering without adding unavailable aliases',async()=>{
 const s=picker();try{s.button('Nanum Gothic').click();await Promise.resolve();await Promise.resolve();
  assert.deepEqual(s.picked,['Nanum Gothic']);
  assert.equal(s.button('Nanum Gothic').getAttribute('aria-selected'),'true');
  assert.deepEqual(JSON.parse(s.w.localStorage.getItem('test-fonts')),['Nanum Gothic']);
  const input=s.panel.querySelector('input');input.value='맑은 고딕';input.dispatchEvent(new s.w.Event('input'));assert.deepEqual(s.options(),[]);
 }finally{s.d.window.close();}
});

test('clearing numeric settings cannot apply zero or erase unrelated document formatting',()=>{
 const s=picker();try{const values=[],input=s.w.StudioEditorUI.field(s.panel,'크기(pt)',12,v=>values.push(v),{min:1,max:4096});
  input.value='';input.dispatchEvent(new s.w.Event('input'));assert.equal(input.studioCommit(),-1);assert.deepEqual(values,[]);
  input.value='18';input.dispatchEvent(new s.w.Event('input'));assert.equal(input.studioCommit(),1);assert.deepEqual(values,[18]);
 }finally{s.d.window.close();}
});

test('popup menu renders section headings and dividers without turning headings into menu items',()=>{
 const d=new JSDOM('<body><button id="menu">메뉴</button></body>',{url:'https://editor.local',runScripts:'outside-only'}),w=d.window;
 try{
  w.eval(fs.readFileSync(path.join(__dirname,'../../shared/editor-ui/dist/studio-editor-ui.js'),'utf8'));
  const trigger=w.document.getElementById('menu');
  let clicked=0;
  w.StudioEditorUI.popup(trigger,()=>[
   {heading:'보기 · 탐색'},
   {label:'첫 페이지',action:()=>{clicked++;}},
   {separator:true},
   {label:'숨김 항목',hidden:true}
  ]);
  trigger.click();
  const popup=w.document.querySelector('.studio-ui-popup');
  assert.ok(popup);
  assert.equal(popup.querySelector('.studio-ui-popup-heading')?.textContent,'보기 · 탐색');
  assert.equal(popup.querySelectorAll('[role=menuitem]').length,1);
  assert.equal(popup.querySelectorAll('hr').length,1);
  popup.querySelector('[role=menuitem]').click();
  assert.equal(clicked,1);
  assert.equal(w.document.querySelector('.studio-ui-popup'),null);
 }finally{w.close();}
});
