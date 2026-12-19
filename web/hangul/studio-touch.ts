// Touch gestures delegate selection/hit testing to the pinned engine.
import { studioIsEditing } from './host-readonly';
import { findWordAt } from './engine/cursor';
export function installStudioTouch(getInput:()=>any,eventBus:any) {
 const layer=document.createElement('div');layer.id='studio-touch-layer';
 layer.style.cssText='position:fixed;inset:0;pointer-events:none;z-index:45';
 const handles=['start','end'].map((side)=>{
   const b=document.createElement('button');b.type='button';b.className='studio-selection-handle';b.setAttribute('aria-label',side==='start'?'선택 시작 핸들':'선택 끝 핸들');b.dataset.side=side;
   b.style.cssText='position:fixed;width:44px;height:44px;border:0;border-radius:22px;background:transparent;touch-action:none;pointer-events:auto;padding:0;display:none';
   b.innerHTML='<span style="display:block;margin:8px auto;width:18px;height:18px;border-radius:50%;background:#245ca8;border:2px solid white;box-shadow:0 1px 4px #3458"></span>';
   layer.append(b);return b;
 });
 const objectHandles=['nw','ne','sw','se'].map(side=>{
   const b=document.createElement('button');b.type='button';b.setAttribute('aria-label','개체 크기 '+side);
   b.style.cssText='position:fixed;width:44px;height:44px;border:0;border-radius:22px;background:transparent;touch-action:none;pointer-events:auto;padding:0;display:none';
   b.innerHTML='<span style="display:block;margin:auto;width:14px;height:14px;border-radius:3px;background:white;border:2px solid #245ca8"></span>';layer.append(b);return b;
 });
 const darkChrome=matchMedia('(prefers-color-scheme:dark)').matches;
 const menu=document.createElement('div');menu.id='studio-selection-menu';menu.style.cssText='position:fixed;max-width:calc(100vw - 16px);display:none;gap:2px;overflow-x:auto;padding:2px;background:'+(darkChrome?'#222a36':'#ffffff')+';border:1px solid '+(darkChrome?'#3d4a5c':'#ccd7e3')+';border-radius:12px;box-shadow:0 6px 20px rgba(15,25,40,.22);pointer-events:auto';
 for(const [label,action] of [['복사','copy'],['잘라내기','cut'],['붙여넣기','paste'],['굵게','bold'],['기울임','italic'],['밑줄','underline'],['글자색','colors'],['크기','character']]) {
   const b=document.createElement('button');b.textContent=label;b.type='button';
   b.style.cssText='min-height:44px;min-width:44px;border:0;border-radius:9px;background:transparent;color:'+(darkChrome?'#b5d1ff':'#245ca8')+';font:500 13px system-ui;white-space:nowrap;padding:6px 10px';
   b.addEventListener('pointerdown',e=>e.preventDefault());b.onclick=()=>{(window.parent as any).documentStudioHost?.mobileAction?.(action);};
   menu.append(b);
 }
 const zoomPill=document.createElement('div');zoomPill.id='studio-zoom-pill';
 zoomPill.style.cssText='position:fixed;left:50%;top:12px;transform:translateX(-50%);padding:5px 12px;border-radius:16px;background:rgba(24,32,44,.86);color:#fff;font:500 12px system-ui;letter-spacing:.02em;pointer-events:none;display:none;box-shadow:0 2px 8px rgba(0,0,0,.22)';
 layer.append(menu,zoomPill);document.body.append(layer);
 let frame=0,objectGesture:any=null,drag:any=null,press:any=null,pressTimer:any=0,suppressUntil=0,zoomPillTimer=0;
 function showZoomPill(z:number){
   zoomPill.textContent='배율 '+Math.round(z*100)+'%';
   zoomPill.style.display='block';
   clearTimeout(zoomPillTimer);
   zoomPillTimer=window.setTimeout(()=>{zoomPill.style.display='none';},850);
 }
 const input=()=>getInput();
 function point(rect:any,ih:any) {
   const sc=ih.container.querySelector('#scroll-content') as HTMLElement;if(!sc)return null;
   const box=sc.getBoundingClientRect(),zoom=ih.viewportManager.getZoom(),vs=ih.virtualScroll;
   return {x:box.left+vs.getPageLeftResolved(rect.pageIndex,sc.clientWidth)+rect.x*zoom,y:box.top+vs.getPageOffset(rect.pageIndex)+(rect.y+rect.height)*zoom};
 }
 function rectAt(pos:any,ih:any) {
   const w=ih.wasm;
   return pos.parentParaIndex===undefined?w.getCursorRect(pos.sectionIndex,pos.paragraphIndex,pos.charOffset):
     pos.cellPath?.length?w.getCursorRectByPath(pos.sectionIndex,pos.parentParaIndex,JSON.stringify(pos.cellPath),pos.charOffset):
     w.getCursorRectInCell(pos.sectionIndex,pos.parentParaIndex,pos.controlIndex,pos.cellIndex,pos.cellParaIndex,pos.charOffset);
 }
 function hide(){handles.forEach(b=>b.style.display='none');menu.style.display='none';}
 function render() {
   frame=0;const ih=input();
   objectHandles.forEach(b=>b.style.display='none');
   if(ih&&studioIsEditing()&&(navigator.maxTouchPoints>0||matchMedia('(pointer:coarse)').matches)&&ih.cursor.isInPictureObjectSelection()){
     try{
       const ref=ih.cursor.getSelectedPictureRef(),b=ih.findPictureBbox(ref),sc=ih.container.querySelector('#scroll-content'),box=sc.getBoundingClientRect(),vs=ih.virtualScroll,z=ih.viewportManager.getZoom(),clip=ih.container.getBoundingClientRect();
       if(b&&!ih.getObjectProperties(ref).sizeProtect){
         const x=box.left+vs.getPageLeftResolved(b.pageIndex,sc.clientWidth)+b.x*z,y=box.top+vs.getPageOffset(b.pageIndex)+b.y*z;
         for(const [i,[px,py]] of [[x,y],[x+b.w*z,y],[x,y+b.h*z],[x+b.w*z,y+b.h*z]].entries()){
           const handle=objectHandles[i];if(py<clip.top||py>clip.bottom)continue;
           handle.style.left=(px-22)+'px';handle.style.top=(py-22)+'px';handle.style.display='block';handle.dataset.x=String(px);handle.dataset.y=String(py);
         }
       }
     }catch{/* no handles for objects the engine cannot size */}
   }
   if(!ih||!(navigator.maxTouchPoints>0||matchMedia('(pointer:coarse)').matches)||!studioIsEditing()||ih.isComposing||ih._iosComposing||!ih.hasSelection()||ih.cursor.isInHeaderFooter()||ih.cursor.isInFootnote()||ih.cursor.isInCellSelectionMode()){hide();return;}
   try {
     const s=ih.getSelection();if(!s){hide();return;}
     const points=[point(rectAt(s.start,ih),ih),point(rectAt(s.end,ih),ih)];
     const box=ih.container.getBoundingClientRect();
     points.forEach((p,j)=>{const b=handles[j];if(!p||p.y<box.top||p.y>box.bottom){b.style.display='none';return;}
       b.style.display='block';b.style.left=(Math.min(innerWidth-22,Math.max(22,p.x))-22)+'px';b.style.top=(p.y-3)+'px';
     });
     const p0=points[0],p1=points[1]||p0;
     if(p0&&p0.y>=box.top&&p0.y<=box.bottom&&!drag){
       menu.style.display='flex';
       const menuW=menu.offsetWidth||Math.min(innerWidth-16,320);
       const centerX=((p0.x+(p1?p1.x:p0.x))/2);
       const left=Math.max(8,Math.min(innerWidth-menuW-8,centerX-menuW/2));
       const aboveY=p0.y-72;
       const belowY=Math.min(box.bottom-54,(p1?p1.y:p0.y)+24);
       const top=aboveY>=box.top+6?aboveY:Math.max(box.top+6,belowY);
       menu.style.left=Math.round(left)+'px';
       menu.style.top=Math.round(top)+'px';
     }else menu.style.display='none';
   }catch{hide();}
 }
 function refresh(){if(!frame)frame=requestAnimationFrame(render);}
 function hit(x:number,y:number,ih:any) {
   const sc=ih.container.querySelector('#scroll-content') as HTMLElement,zoom=ih.viewportManager.getZoom(),box=sc.getBoundingClientRect();
   const dx=x-box.left,dy=y-box.top,vs=ih.virtualScroll,pi=vs.getPageAtPoint(dx,dy);
   if(pi<0)return null;
   const p=ih.wasm.hitTest(pi,(dx-vs.getPageLeftResolved(pi,sc.clientWidth))/zoom,(dy-vs.getPageOffset(pi))/zoom);
   return p.paragraphIndex>=0xFFFFFF00?null:p;
 }
 function sameContainer(a:any,b:any){return a.sectionIndex===b.sectionIndex&&a.parentParaIndex===b.parentParaIndex&&a.controlIndex===b.controlIndex&&a.cellIndex===b.cellIndex&&JSON.stringify(a.cellPath?.map((p:any)=>[p.controlIndex,p.cellIndex]))===JSON.stringify(b.cellPath?.map((p:any)=>[p.controlIndex,p.cellIndex]));}
 function moveHandle(e:PointerEvent) {
   if(!drag||e.pointerId!==drag.id)return;e.preventDefault();const ih=input();if(!ih||!studioIsEditing())return;
   const box=ih.container.getBoundingClientRect();
   if(e.clientY<box.top+35)ih.container.scrollTop=Math.max(0,ih.container.scrollTop-22);
   else if(e.clientY>box.bottom-35)ih.container.scrollTop+=22;
   const p=hit(e.clientX,Math.max(box.top+2,Math.min(box.bottom-2,e.clientY-12)),ih);
   if(!p||!sameContainer(drag.anchor,p))return;
   ih.cursor.clearSelection();ih.cursor.moveTo(drag.anchor);ih.cursor.setAnchor();ih.cursor.moveToHit(p);ih.active=true;ih.updateCaret(true);refresh();
 }
 handles.forEach((b,j)=>{
   b.addEventListener('pointerdown',e=>{const ih=input(),s=ih?.getSelection();if(!s||!studioIsEditing())return;
     e.preventDefault();e.stopPropagation();drag={id:e.pointerId,anchor:{...(j===0?s.end:s.start)}};b.setPointerCapture(e.pointerId);menu.style.display='none';
   });
   b.addEventListener('pointermove',moveHandle);
   for(const name of ['pointerup','pointercancel','lostpointercapture'])b.addEventListener(name,()=>{drag=null;refresh();});
 });
 function mouse(type:string,x:number,y:number,target:EventTarget|null) {
   (target||document).dispatchEvent(new MouseEvent(type,{bubbles:true,cancelable:true,clientX:x,clientY:y,button:0,buttons:type==='mouseup'?0:1}));
 }
 objectHandles.forEach(b=>{
   let resize:any=null;
   b.addEventListener('pointerdown',e=>{
     const ih=input();if(!ih||!studioIsEditing())return;e.preventDefault();e.stopPropagation();
     resize={id:e.pointerId,x:Number(b.dataset.x),y:Number(b.dataset.y),startX:e.clientX,startY:e.clientY};b.setPointerCapture(e.pointerId);
     mouse('mousedown',resize.x,resize.y,ih.container);
   });
   b.addEventListener('pointermove',e=>{
     if(!resize||resize.id!==e.pointerId)return;e.preventDefault();const ih=input();if(!ih)return;
     mouse('mousemove',resize.x+e.clientX-resize.startX,resize.y+e.clientY-resize.startY,ih.container);
   });
   for(const event of ['pointerup','pointercancel','lostpointercapture'])b.addEventListener(event,(ev:Event)=>{
     const e=ev as PointerEvent;if(!resize)return;mouse('mouseup',resize.x+e.clientX-resize.startX,resize.y+e.clientY-resize.startY,document);resize=null;refresh();
   });
 });
 function objectTarget(x:number,y:number,ih:any) {
   if(ih.imagePlacementMode||ih.textboxPlacementMode)return true;
   if(!ih.cursor.isInPictureObjectSelection())return false;
   const sc=ih.container.querySelector('#scroll-content') as HTMLElement,cr=sc.getBoundingClientRect();
   if(ih.pictureObjectRenderer?.getHandleAtPoint(x-cr.left,y-cr.top))return true;
   const ref=ih.cursor.getSelectedPictureRef(),b=ref&&ih.findPictureBbox(ref);if(!b)return false;
   const vs=ih.virtualScroll,z=ih.viewportManager.getZoom(),left=cr.left+vs.getPageLeftResolved(b.pageIndex,sc.clientWidth)+b.x*z,top=cr.top+vs.getPageOffset(b.pageIndex)+b.y*z;
   return x>=left&&x<=left+b.w*z&&y>=top&&y<=top+b.h*z;
 }
 function cancelPress(){clearTimeout(pressTimer);pressTimer=0;press=null;}

 // Readonly input guards deliberately stop the engine's pointerdown path.
 // Own the VIEW touch stream instead of relying on compatibility pointer events
 // or Android WebView's nested native panning. Editing keeps the engine handlers.
 let readTap:{x:number;y:number;time:number}|null=null;
 let doubleTapBaseZoom:number|null=null,doubleTapTargetZoom:number|null=null,doubleTapTimer=0;
 let readPan:{id:number;x:number;y:number;top:number;left:number;time:number;moved:boolean,lastX:number,lastY:number,lastTime:number,vx:number,vy:number}|null=null;
 let panFrame=0,flingFrame=0,pendingPan:{top:number;left:number}|null=null;
 const flushPan=()=>{panFrame=0;const ih=input(),next=pendingPan;pendingPan=null;if(ih&&next&&!studioIsEditing()){ih.container.scrollTop=next.top;ih.container.scrollLeft=next.left;}};
 const stopReadingMotion=()=>{cancelAnimationFrame(panFrame);cancelAnimationFrame(flingFrame);panFrame=flingFrame=0;pendingPan=null;readPan=null;};
 (window as any).documentStudioStopReadingMotion=stopReadingMotion;
 window.addEventListener('blur',stopReadingMotion);
 document.addEventListener('visibilitychange',()=>{if(document.hidden)stopReadingMotion();});
 function fling(vx:number,vy:number){
   let previous=performance.now(),elapsed=0;
   const tick=(time:number)=>{
     flingFrame=0;const ih=input();if(!ih||studioIsEditing()||document.hidden)return;
     const dt=Math.min(32,Math.max(0,time-previous));previous=time;elapsed+=dt;
     const sc=ih.container,oldX=sc.scrollLeft,oldY=sc.scrollTop;
     sc.scrollLeft=Math.max(0,Math.min(sc.scrollWidth-sc.clientWidth,oldX+vx*dt));
     sc.scrollTop=Math.max(0,Math.min(sc.scrollHeight-sc.clientHeight,oldY+vy*dt));
     if(Math.abs(sc.scrollLeft-oldX)<.5)vx=0;if(Math.abs(sc.scrollTop-oldY)<.5)vy=0;
     const decay=Math.exp(-dt/240);vx*=decay;vy*=decay;
     if(elapsed<1300&&Math.hypot(vx,vy)>.025)flingFrame=requestAnimationFrame(tick);
   };
   if(Math.hypot(vx,vy)>.08)flingFrame=requestAnimationFrame(tick);
 }
 function clearScrollContentTransform(sc:HTMLElement|null){
   if(!sc)return;
   sc.style.transition='';sc.style.transform='';sc.style.transformOrigin='';sc.style.willChange='';
 }

 document.addEventListener('touchstart',e=>{
   stopReadingMotion();
   const ih=input(),target=e.target as Element;
   if(studioIsEditing()||!ih||e.touches.length!==1||!target.closest('#scroll-container')||
      target.closest('a,button,input,textarea,[contenteditable=true]')){readPan=null;return;}
   const t=e.touches[0];
   readPan={id:t.identifier,x:t.clientX,y:t.clientY,top:ih.container.scrollTop,left:ih.container.scrollLeft,time:e.timeStamp,moved:false,lastX:t.clientX,lastY:t.clientY,lastTime:e.timeStamp,vx:0,vy:0};
 },{passive:true,capture:true});
 document.addEventListener('touchmove',e=>{
   const p=readPan,ih=input();if(!p||!ih||studioIsEditing()||e.touches.length!==1)return;
   const t=e.touches[0];if(t.identifier!==p.id)return;
   const dx=t.clientX-p.x,dy=t.clientY-p.y;
   if(!p.moved&&Math.hypot(dx,dy)<6)return;
   p.moved=true;readTap=null;e.preventDefault();e.stopImmediatePropagation();
   // Actual engine scroll container; virtual page visibility and page counters
   // continue to follow its native scroll event, without reparsing or writing.
   const dt=e.timeStamp-p.lastTime;
   if(dt>0){const weight=dt>100?1:.45;p.vx=p.vx*(1-weight)+(p.lastX-t.clientX)/dt*weight;p.vy=p.vy*(1-weight)+(p.lastY-t.clientY)/dt*weight;}
   p.lastX=t.clientX;p.lastY=t.clientY;p.lastTime=e.timeStamp;
   pendingPan={top:p.top-dy,left:p.left-dx};if(!panFrame)panFrame=requestAnimationFrame(flushPan);
 },{passive:false,capture:true});
 document.addEventListener('touchend',e=>{
   const p=readPan;readPan=null;const ih=input();
   if(!p||!ih||studioIsEditing()||e.touches.length)return;
   if(p.moved){cancelAnimationFrame(panFrame);flushPan();if(e.timeStamp-p.lastTime<100)fling(Math.max(-3,Math.min(3,p.vx)),Math.max(-3,Math.min(3,p.vy)));return;}
   if(e.timeStamp-p.time>350||Date.now()<suppressUntil)return;
   const t=e.changedTouches[0];if(!t||Math.hypot(t.clientX-p.x,t.clientY-p.y)>10)return;
   if(readTap&&p.time-readTap.time<300&&Math.hypot(t.clientX-readTap.x,t.clientY-readTap.y)<32){
     const box=ih.container.getBoundingClientRect(),vp=ih.viewportManager,current=vp.getZoom();
     const focal={x:Math.max(0,Math.min(1,(t.clientX-box.left)/Math.max(1,box.width))),y:Math.max(0,Math.min(1,(t.clientY-box.top)/Math.max(1,box.height)))};
     let next:number;
     if(doubleTapTargetZoom!==null&&Math.abs(current-doubleTapTargetZoom)<.08&&doubleTapBaseZoom!==null){
       next=doubleTapBaseZoom;doubleTapTargetZoom=null;doubleTapBaseZoom=null;
     }else if(current>=1.6){
       next=Math.max(.5,Math.min(1,current*.5));doubleTapTargetZoom=null;doubleTapBaseZoom=null;
     }else{
       doubleTapBaseZoom=current;next=Math.min(3,Math.max(1.8,current*2));doubleTapTargetZoom=next;
     }
     readTap=null;e.preventDefault();e.stopImmediatePropagation();
     showZoomPill(next);
     const sc=ih.container.querySelector('#scroll-content') as HTMLElement|null;
     clearTimeout(doubleTapTimer);
     if(sc&&!matchMedia('(prefers-reduced-motion:reduce)').matches){
       const scBox=sc.getBoundingClientRect(),rel=next/current;
       const lx=t.clientX-scBox.left,ly=t.clientY-scBox.top;
       const tx=lx-lx*rel,ty=ly-ly*rel;
       sc.style.willChange='transform';sc.style.transformOrigin='0 0';
       sc.style.transition='transform 130ms cubic-bezier(0.2,0,0,1)';
       sc.style.transform=`translate3d(${tx.toFixed(1)}px,${ty.toFixed(1)}px,0) scale(${rel.toFixed(4)})`;
       doubleTapTimer=window.setTimeout(()=>{
         clearScrollContentTransform(sc);
         vp.setZoom(next,focal);refresh();(window.parent as any).documentStudioHost?.toolsChanged?.();
       },135);
     }else{
       vp.setZoom(next,focal);refresh();(window.parent as any).documentStudioHost?.toolsChanged?.();
     }
   }else readTap={x:t.clientX,y:t.clientY,time:e.timeStamp};
 },{passive:false,capture:true});
 document.addEventListener('touchcancel',()=>{stopReadingMotion();readTap=null;},{passive:true,capture:true});
 // Pinch the document viewport via GPU CSS preview, committing once to the engine on release.
 let pinch:{distance:number;zoom:number;targetZoom:number;startX:number;startY:number;lastX:number;lastY:number;sc:HTMLElement|null;scLeft:number;scTop:number;raf:number;committed:boolean}|null=null;
 const distance=(touches:TouchList)=>Math.hypot(touches[1].clientX-touches[0].clientX,touches[1].clientY-touches[0].clientY);
 function applyPinchPreview(){
   if(!pinch)return;
   pinch.raf=0;
   const sc=pinch.sc;if(!sc)return;
   const rel=pinch.targetZoom/pinch.zoom;
   const lx0=pinch.startX-pinch.scLeft,ly0=pinch.startY-pinch.scTop;
   const tx=(pinch.lastX-pinch.scLeft)-lx0*rel,ty=(pinch.lastY-pinch.scTop)-ly0*rel;
   sc.style.willChange='transform';sc.style.transformOrigin='0 0';sc.style.transition='';
   sc.style.transform=`translate3d(${tx.toFixed(1)}px,${ty.toFixed(1)}px,0) scale(${rel.toFixed(4)})`;
 }
 function commitPinch(ih:any){
   if(!pinch||pinch.committed)return;
   pinch.committed=true;
   if(pinch.raf){cancelAnimationFrame(pinch.raf);pinch.raf=0;}
   clearScrollContentTransform(pinch.sc);
   if(ih&&Math.abs(pinch.targetZoom-pinch.zoom)>0.0005){
     const box=ih.container.getBoundingClientRect();
     const fx=Math.max(0,Math.min(1,(pinch.lastX-box.left)/Math.max(1,box.width)));
     const fy=Math.max(0,Math.min(1,(pinch.lastY-box.top)/Math.max(1,box.height)));
     doubleTapTargetZoom=null;doubleTapBaseZoom=null;
     ih.viewportManager.setZoom(pinch.targetZoom,{x:fx,y:fy});
     const panDx=pinch.lastX-pinch.startX,panDy=pinch.lastY-pinch.startY;
     if(Math.hypot(panDx,panDy)>2){
       ih.container.scrollLeft=Math.max(0,ih.container.scrollLeft-panDx);
       ih.container.scrollTop=Math.max(0,ih.container.scrollTop-panDy);
     }
     showZoomPill(pinch.targetZoom);
     (window.parent as any).documentStudioHost?.toolsChanged?.();
   }
 }
 document.addEventListener('touchstart',e=>{
   const ih=input(),target=e.target as Element;
   if(!ih||!target.closest('#scroll-container')||target.closest('#studio-touch-layer'))return;
   if(e.touches.length===2&&!ih.isComposing&&!ih._iosComposing){
     clearTimeout(doubleTapTimer);cancelPress();stopReadingMotion();readTap=null;hide();
     if(objectGesture){mouse('mouseup',objectGesture.x,objectGesture.y,document);objectGesture=null;}
     const sc=ih.container.querySelector('#scroll-content') as HTMLElement|null;
     clearScrollContentTransform(sc);
     const scBox=sc?.getBoundingClientRect();
     const cx=(e.touches[0].clientX+e.touches[1].clientX)/2,cy=(e.touches[0].clientY+e.touches[1].clientY)/2;
     const z=ih.viewportManager.getZoom();
     pinch={distance:Math.max(1,distance(e.touches)),zoom:z,targetZoom:z,startX:cx,startY:cy,lastX:cx,lastY:cy,sc,scLeft:scBox?.left??0,scTop:scBox?.top??0,raf:0,committed:false};
     showZoomPill(z);
     suppressUntil=Date.now()+10000;e.preventDefault();e.stopImmediatePropagation();
   }else if(pinch){e.preventDefault();e.stopImmediatePropagation();}
 },{passive:false,capture:true});
 document.addEventListener('touchmove',e=>{
   if(!pinch)return;e.preventDefault();e.stopImmediatePropagation();
   const ih=input();if(!ih||e.touches.length!==2||pinch.committed)return;
   pinch.lastX=(e.touches[0].clientX+e.touches[1].clientX)/2;
   pinch.lastY=(e.touches[0].clientY+e.touches[1].clientY)/2;
   pinch.targetZoom=Math.max(.1,Math.min(5,pinch.zoom*distance(e.touches)/pinch.distance));
   showZoomPill(pinch.targetZoom);
   if(pinch.sc){
     if(!pinch.raf)pinch.raf=requestAnimationFrame(applyPinchPreview);
   }else if(!pinch.raf){
     pinch.raf=requestAnimationFrame(()=>{
       if(!pinch)return;pinch.raf=0;
       const box=ih.container.getBoundingClientRect();
       ih.viewportManager.setZoom(pinch.targetZoom,{x:(pinch.lastX-box.left)/Math.max(1,box.width),y:(pinch.lastY-box.top)/Math.max(1,box.height)});
     });
   }
 },{passive:false,capture:true});
 for(const name of ['touchend','touchcancel'])document.addEventListener(name,(event:Event)=>{
   const e=event as TouchEvent;if(!pinch)return;e.preventDefault();e.stopImmediatePropagation();
   const ih=input();
   if(e.touches.length<2||name==='touchcancel')commitPinch(ih);
   if(!e.touches.length||name==='touchcancel'){pinch=null;suppressUntil=Date.now()+700;refresh();}
 },{passive:false,capture:true});
 document.addEventListener('touchstart',e=>{
   const ih=input(),target=e.target as Element;
   if(e.touches.length!==1||!ih||!studioIsEditing()||!target.closest('#scroll-container')||target.closest('#studio-touch-layer')){cancelPress();return;}
   const t=e.touches[0];
   if(objectTarget(t.clientX,t.clientY,ih)){
     cancelPress();objectGesture={target,x:t.clientX,y:t.clientY};suppressUntil=Date.now()+10000;e.preventDefault();
     mouse('mousedown',t.clientX,t.clientY,target);return;
   }
   press={x:t.clientX,y:t.clientY,target,long:false};
   pressTimer=setTimeout(()=>{
     if(!press||!studioIsEditing())return;press.long=true;suppressUntil=Date.now()+900;
     mouse('mousedown',press.x,press.y,press.target);mouse('mouseup',press.x,press.y,document);
     if(!ih.isInPictureObjectSelection()&&!ih.isInTableObjectSelection()&&!ih.cursor.isInHeaderFooter()&&!ih.cursor.isInFootnote()&&!ih.cursor.isProtectedCellSelectionMode?.()){
       // The pinned dblclick handler edits objects only. Select the touched word through
       // the native cursor and its word boundaries, including the real table-cell axis.
       const p=ih.getCursorPosition(),w=ih.wasm;
       const text=p.parentParaIndex===undefined?w.getTextRange(p.sectionIndex,p.paragraphIndex,0,w.getParagraphLength(p.sectionIndex,p.paragraphIndex)):
         p.cellPath?.length?w.getTextInCellByPath(p.sectionIndex,p.parentParaIndex,JSON.stringify(p.cellPath),0,w.getCellParagraphLengthByPath(p.sectionIndex,p.parentParaIndex,JSON.stringify(p.cellPath))):
         w.getTextInCell(p.sectionIndex,p.parentParaIndex,p.controlIndex,p.cellIndex,p.cellParaIndex,0,w.getCellParagraphLength(p.sectionIndex,p.parentParaIndex,p.controlIndex,p.cellIndex,p.cellParaIndex));
       const range=findWordAt(text,Math.min(p.charOffset,Math.max(0,text.length-1)));
       ih.cursor.clearSelection();ih.cursor.moveTo({...p,charOffset:range.start});ih.cursor.setAnchor();ih.cursor.moveTo({...p,charOffset:range.end});ih.active=true;ih.updateCaret(true);
     }
     (window.parent as any).documentStudioHost?.selectionContext?.(ih.isInPictureObjectSelection()?'그림':ih.isInTable()?'표':'글자');
     refresh();
   },450);
 },{passive:false,capture:true});
 document.addEventListener('touchmove',e=>{
   if(objectGesture){
     e.preventDefault();const t=e.touches[0];
     if(t){objectGesture.x=t.clientX;objectGesture.y=t.clientY;mouse('mousemove',t.clientX,t.clientY,objectGesture.target);}
     return;
   }
   if(!press)return;const t=e.touches[0];
   if(e.touches.length!==1||Math.hypot(t.clientX-press.x,t.clientY-press.y)>12){if(!press.long)cancelPress();}
   if(press?.long)e.preventDefault();
 },{passive:false,capture:true});
 document.addEventListener('touchend',e=>{
   if(objectGesture){e.preventDefault();const t=e.changedTouches[0];mouse('mouseup',t?.clientX??objectGesture.x,t?.clientY??objectGesture.y,document);objectGesture=null;suppressUntil=Date.now()+700;}
   if(press?.long){e.preventDefault();suppressUntil=Date.now()+700;}cancelPress();refresh();},{passive:false,capture:true});
 document.addEventListener('touchcancel',()=>{
   if(objectGesture){mouse('mouseup',objectGesture.x,objectGesture.y,document);objectGesture=null;suppressUntil=Date.now()+700;}cancelPress();
 },{passive:true});
 document.addEventListener('mousedown',e=>{if(Date.now()<suppressUntil&&e.isTrusted){e.preventDefault();e.stopImmediatePropagation();}},true);
 document.addEventListener('contextmenu',e=>{if(press?.long){e.preventDefault();e.stopImmediatePropagation();}},true);
 for(const name of ['cursor-rect-updated','cursor-format-changed','document-changed','cell-selection-phase-changed','picture-object-selection-changed','zoom-changed'])eventBus.on(name,refresh);
 document.addEventListener('scroll',refresh,true);window.addEventListener('resize',refresh);
 return {refresh,hide};
}
