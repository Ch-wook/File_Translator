/* Document Studio: offline native Office workspace, pinned to the bundled engine. */
(() => {
  if (window.studioOffice) return;
  const policy = window.studioOffice = { ready: false, authorized: false, wasAuthorized: false, modeSupported: false, changed: false, initialIntentHandled: false };
  const bridge = () => window.COOLMessageHandler;
  let lastUiTextFocus=false;
  const reportUiTextFocus=()=>{
    const target=document.activeElement;
    const allowed=Boolean(target?.matches?.('input:not([disabled]):not([readonly]),textarea:not([disabled]):not([readonly])')
      && target.getClientRects().length && target.closest('#toolbar-search,#studio-office-tools,#studio-office-bottom,[role="dialog"]'));
    try {
      const native=bridge();
      if(typeof native?.studioSetUiTextFocus==='function' && allowed!==lastUiTextFocus) {
        native.studioSetUiTextFocus(allowed);lastUiTextFocus=allowed;
      }
    } catch(ignore) {}
  };
  document.addEventListener('focusin',reportUiTextFocus,true);
  document.addEventListener('focusout',()=>queueMicrotask(reportUiTextFocus),true);
  for(const event of ['pointerup','keyup'])document.addEventListener(event,()=>queueMicrotask(reportUiTextFocus),{passive:true});
  window.addEventListener('pagehide',()=>{try {bridge()?.studioSetUiTextFocus?.(false);lastUiTextFocus=false;}catch(ignore){}});
  let conversionComposing=false;
  document.addEventListener('compositionstart',()=>conversionComposing=true,true);
  document.addEventListener('compositionend',()=>conversionComposing=false,true);
  window.enableMacrosExecution = false;
  const style = document.createElement('style');
  style.textContent = `
    #AIAssistant-tab-label,#AIAssistant-tab,[id*="aiassistant"],[id*="ai-assistant"]{display:none!important}
    html[data-studio-office-host] #toolbar-wrapper{display:flex!important;flex-direction:column;position:relative;z-index:30!important;flex:none;min-height:48px}
    html[data-studio-office-host] #toolbar-row,html[data-studio-office-host] #document-titlebar,html[data-studio-office-host] #main-menu,html[data-studio-office-host] #toolbar-down,html[data-studio-office-host] #mobile-edit-button{display:none!important}
    html[data-studio-office-host] #document-container.readonly.mobile{position:relative!important;top:auto!important;min-height:0}
    #studio-office-tools{display:contents;--studio-accent:#007aff;--studio-line:#d8d8de;--studio-ink:#1c1c1e;--studio-muted:#6c6c70;--studio-paper:#fff;--studio-sheet-bg:#f2f2f7;--studio-track:#e5e5ea;--studio-pill:#fff}
    #studio-office-header{width:100%;color:var(--studio-ink,#1c1c1e);background:rgba(255,255,255,.95)}
    #studio-office-header > button:not([hidden]){min-width:48px;min-height:48px;align-self:stretch;flex-shrink:0}
    #studio-office-header > .studio-office-action{border:0;background:transparent;color:inherit;font:inherit;padding:0 10px;border-radius:10px}
    #studio-office-edit{font-size:13px!important;font-weight:600!important;color:var(--studio-accent,#007aff)!important;padding:0 12px!important}
    #studio-office-bottom{display:flex;flex-direction:column;flex:none;z-index:30;min-height:0;background:transparent;padding-bottom:env(safe-area-inset-bottom)}
    #studio-office-actions{padding:2px 0 8px}
    #studio-office-actions .studio-ui-fields{padding:2px 0}
    #studio-office-actions .studio-office-find-row{display:flex;align-items:center;gap:6px;flex-wrap:nowrap;width:100%}
    #studio-office-actions .studio-office-find-row input{flex:1;min-width:110px}
    #studio-office-actions .studio-office-find-row button{flex:none;white-space:nowrap}
    #studio-office-actions .studio-office-action{min-height:40px;min-width:44px;padding:6px 10px;margin:0;border:0;border-radius:10px;background:var(--studio-sheet-bg,#f2f2f7);color:var(--studio-ink,#1c1c1e);font:500 13px -apple-system,BlinkMacSystemFont,system-ui,sans-serif;touch-action:manipulation}
    #studio-office-actions .studio-office-action:disabled{opacity:.35}
    #studio-office-actions .studio-office-action[aria-pressed=true]{background:rgba(0,122,255,.15);color:var(--studio-accent,#007aff);font-weight:600}
    #studio-office-actions .studio-ios-note{margin:2px 4px;font:12px -apple-system,BlinkMacSystemFont,system-ui,sans-serif;color:var(--studio-muted,#6c6c70);line-height:1.4}
    #studio-office-pages{display:flex;flex:none;align-items:center;justify-content:center;gap:4px;min-height:44px;background:rgba(249,249,251,.96);backdrop-filter:blur(16px);border-top:1px solid var(--studio-line,#d8d8de);padding:0 8px env(safe-area-inset-bottom);z-index:30;color:var(--studio-ink,#1c1c1e)}
    #studio-office-pages[hidden],html[data-studio-fullscreen=true] #studio-office-pages{display:none!important}
    #studio-office-pages button{min-width:44px;min-height:44px;border:0;border-radius:10px;background:transparent;color:inherit;font:13px -apple-system,BlinkMacSystemFont,system-ui,sans-serif;padding:4px 10px;white-space:nowrap}
    #studio-office-pages button:nth-child(2){overflow:hidden;text-overflow:ellipsis;max-width:65vw;font-variant-numeric:tabular-nums;font-weight:600}
    #studio-office-pages button:nth-child(3){border-radius:16px;background:rgba(0,122,255,.12);color:var(--studio-accent,#007aff);font-weight:600;min-height:32px;padding:4px 10px;font-variant-numeric:tabular-nums}
    #studio-office-zoom-pill{position:fixed;left:50%;top:58px;transform:translateX(-50%);z-index:12000;padding:6px 14px;border-radius:20px;background:rgba(28,28,30,.88);backdrop-filter:blur(14px);color:#fff;font:600 12px -apple-system,BlinkMacSystemFont,system-ui,sans-serif;font-variant-numeric:tabular-nums;pointer-events:none;opacity:0;transition:opacity 140ms ease;display:none;box-shadow:0 4px 14px rgba(0,0,0,.24)}
    #studio-office-mode-label,#studio-office-hint{display:none!important}
    #studio-office-sheet{max-height:min(38dvh,300px)}
    html[data-studio-office-host] #toolbar-search{z-index:40}
    @media(max-height:520px){#studio-office-sheet{max-height:min(32dvh,180px)}}
    @media(prefers-color-scheme:dark){
      #studio-office-tools{--studio-accent:#0a84ff;--studio-line:#38383a;--studio-ink:#f2f2f7;--studio-muted:#98989d;--studio-paper:#2c2c2e;--studio-sheet-bg:#1c1c1e;--studio-track:#3a3a3c;--studio-pill:#5a5a5e}
      #studio-office-header,#studio-office-pages{background:rgba(28,28,30,.95);color:#f2f2f7}
      #studio-office-pages button:nth-child(3){background:rgba(10,132,255,.22);color:#64b5ff}
      #studio-office-edit{color:#64b5ff!important}
      #studio-office-actions .studio-office-action{background:#1c1c1e;color:#f2f2f7}
      #studio-office-actions .studio-office-action[aria-pressed=true]{background:rgba(10,132,255,.24);color:#64b5ff}
    }
  `;
  document.head.appendChild(style);
  let attempts = 0;
  const UI=window.StudioEditorUI;
  let bar,actions,hint,tabs,modeButton,modeLabel,saveButton,header,bottom,sheet,undoButton,redoButton,cellActions,picker,groupOpen=false,fontList=false,contextName='',previousContext='',partsSignature='';
  let navigationBar,navigationLabel,navigationPrevious,navigationNext,navigationZoom,slideFitZoom=null;
  let stableReadViewport=null,stableReadWidth=0,rotationGeneration=0;
  let transitionViewport, persistTimer, lastViewport='',reader,updateFrame=0,viewSampler;
  let activeTab = '글자';
  let modeTransition=false, transitionGeneration=0, ownedNativeRestore=null;
  const restoreTrace=[];
  let heldViewport=null, initialViewportRestored=false;
  const pinnedLayouts=new WeakSet();
  const controls = [];
  const map = () => window.app && app.map;
  let explicitEditRequest=false;
  function requestEditing(){
    explicitEditRequest=true;
    try{return map()._switchToEditMode();}
    finally{explicitEditRequest=false;}
  }
  const objectSelected = () => typeof GraphicSelection !== 'undefined' && GraphicSelection.hasActiveSelection();
  const editable = () => Boolean(policy.authorized && map() && map().isEditMode());
  const searchService=()=>typeof window.app?.searchService?.search==='function'?app.searchService:typeof map()?.search==='function'?map():null;
  function refreshLayout() {
    // The pinned Writer/Impress map no longer exposes Leaflet invalidateSize.
    const layout=window.app?.activeDocument?.activeLayout;
    if(typeof layout?.onResize==='function') layout.onResize();
    else window.dispatchEvent(new Event('resize'));
  }
  function snapshot() {
    const layout=window.app?.activeDocument?.activeLayout,rect=layout?.viewedRectangle,frame=layout?.frameSize;
    if(!rect||!map()?.getZoom)return null;
    const ratio=app.twipsToPixels,fileBased=layout.type==='ViewLayoutFileBased'&&Number.isFinite(ratio)&&ratio>0;
    const part=map().getDocType()==='text'?0:(fileBased?visiblePresentationIndex():null)??Number(map().getCurrentPartNumber?.()||0);
    return {x:Number(fileBased?layout.scrollProperties.viewX/ratio:rect.x1),
      y:Number(fileBased?layout.scrollProperties.viewY/ratio:rect.y1),zoom:Number(map().getZoom()),part,
      frameWidth:Number(frame?.x),frameHeight:Number(frame?.y),layoutType:layout.type};
  }
  function visiblePresentationIndex(){
    const layout=app.activeDocument?.activeLayout,parts=layout?.viewRectangles,frame=layout?.frameSize,scroll=layout?.scrollProperties;
    if(layout?.type!=='ViewLayoutFileBased'||!parts?.length||!frame||!scroll)return null;
    const preferred=Number(map().getCurrentPartNumber?.()||0);
    let index=null,best=0;
    for(let i=0;i<parts.length;i++){
      const rect=parts[i],w=Math.max(0,Math.min(rect.pX2,scroll.viewX+frame.pX)-Math.max(rect.pX1,scroll.viewX)),
        h=Math.max(0,Math.min(rect.pY2,scroll.viewY+frame.pY)-Math.max(rect.pY1,scroll.viewY)),area=w*h;
      if(area>best+1||(area>0&&Math.abs(area-best)<=1&&i===preferred)){best=area;index=i;}
    }
    return index;
  }
  function navigationState() {
    const m=map(),layer=m?._docLayer,family=m?.getDocType?.(),rectangles=app.file?.writer?.pageRectangleList||[];
    let count=family==='text'?Number(layer?._pages||rectangles.length):Number(m?.getNumberOfParts?.()||0);
    if(!Number.isInteger(count)||count<1)return null;
    let index=family==='text'?Number(layer?._currentPage||0):Number(m?.getCurrentPartNumber?.()||0);
    const liveSlide=family==='presentation'?visiblePresentationIndex():null;
    if(liveSlide!==null)index=liveSlide;
    if(family==='text'){
      const rect=app.activeDocument?.activeLayout?.viewedRectangle;
      const y=rect?rect.y1+rect.height/2:undefined;
      if(Number.isFinite(y)){
        const found=rectangles.findIndex(r=>Number(r[1])+Number(r[3])>y+40);
        if(found>=0)index=found;
      }
    }
    return {family,index:Math.max(0,Math.min(count-1,index)),count,viewportMeasured:family!=='presentation'||liveSlide!==null,
      zoomPercent:typeof app.activeDocument?.getZoomScale==='function'?Math.round(app.activeDocument.getZoomScale(m.getZoom(),10)*100):null};
  }
  function updateNavigation(){
    if(!navigationBar)return;
    const s=navigationState();
    sync(navigationBar,'hidden',!s||editable());
    if(!s)return;
    const name=s.family==='spreadsheet'?(map()._docLayer?._partNames?.[s.index]||'시트 '+(s.index+1)):'';
    sync(navigationLabel,'textContent',name?name+' · '+(s.index+1)+' / '+s.count:(s.index+1)+' / '+s.count+(s.family==='presentation'?' 슬라이드':'쪽'));
    attribute(navigationLabel,'aria-label',s.family==='spreadsheet'?'시트 목록':'페이지 이동');
    sync(navigationPrevious,'disabled',modeTransition||s.index===0);
    sync(navigationNext,'disabled',modeTransition||s.index===s.count-1);
    sync(navigationZoom,'textContent',s.zoomPercent===null?'맞춤':s.zoomPercent+'%');
    sync(navigationZoom,'hidden',s.family==='spreadsheet'||typeof map()._docLayer?._fitWidthZoom!=='function');
  }
  function navigateTo(index){
    const s=navigationState();
    if(!s||modeTransition||!Number.isInteger(index)||index<0||index>=s.count)return false;
    releaseViewportPin();
    if(s.family==='text')map().goToPage(index);
    else {
      map().setPart(index);
      // Native selection can be stale after a layout change. Scroll the actual
      // file-based viewport even when setPart sees the same selected part.
      if(s.family==='presentation'&&app.activeDocument?.activeLayout?.type==='ViewLayoutFileBased')
        map()._docLayer?._preview?._scrollViewToPartPosition?.(index);
    }
    rememberViewport();updateNavigation();return true;
  }
  function choosePage(){
    const s=navigationState();if(!s)return;
    if(s.family==='spreadsheet'){openSheet('시트 목록');return;}
    const value=prompt('이동할 '+(s.family==='presentation'?'슬라이드':'페이지')+' (1–'+s.count+')',String(s.index+1));
    if(value===null)return;const index=Number(value)-1;
    if(!navigateTo(index))UI.toast('1부터 '+s.count+' 사이의 번호를 입력하세요.',true);
  }
  function presentationFitTarget(){
    const doc=app.activeDocument,layout=doc?.activeLayout,layer=map()?._docLayer,index=map()?.getCurrentPartNumber?.()||0;
    if(!doc||!layout||typeof doc.getScaleZoom!=='function')return null;
    const size=typeof layout.getPartSizeTwips==='function'?layout.getPartSizeTwips(index):
      {w:layer?.getPartWidth?.(index)||layer?._partWidthTwips,h:layer?.getPartHeight?.(index)||layer?._partHeightTwips};
    const frame=layout.frameSize,ratio=app.twipsToPixels,gap=24*(app.dpiScale||1);
    if(!frame||![size.w,size.h,ratio,frame.pX,frame.pY].every(n=>Number.isFinite(n)&&n>0))return null;
    const factor=Math.min((frame.pX-gap)/(size.w*ratio),(frame.pY-gap)/(size.h*ratio));
    return factor>0?Math.max(0,Math.min(30,doc.getScaleZoom(factor,map().getZoom()))):null;
  }
  function fitPresentation(){
    const target=presentationFitTarget();if(target===null)return;
    const index=map().getCurrentPartNumber?.()||0;
    slideFitZoom=target;releaseViewportPin();
    if(Math.abs(map().getZoom()-target)>.001)app.activeDocument.activeLayout.applyZoom(target);
    const finish=()=>{map()._docLayer?._preview?._scrollViewToPartPosition?.(index);rememberViewport();updateNavigation();};
    if(app.layoutingService?.onDrain)app.layoutingService.onDrain(finish);else requestAnimationFrame(finish);
  }
  function installReaderDoubleTap(){
    let down=null,lastTap=null,baseZoom=null,appliedZoom=null;
    const allowed=target=>target?.closest?.('#document-container')&&!target.closest('#studio-office-header,#studio-office-bottom,#studio-office-pages,a,input,button,[role=dialog]');
    document.addEventListener('touchstart',event=>{
      if(event.touches.length!==1||editable()||modeTransition||!initialViewportRestored||!allowed(event.target)){down=null;lastTap=null;return;}
      const touch=event.touches[0];down={x:touch.clientX,y:touch.clientY,time:event.timeStamp};
    },{passive:true,capture:true});
    document.addEventListener('touchend',event=>{
      const start=down;down=null;
      if(!start||event.touches.length||!event.changedTouches.length||editable()||modeTransition)return;
      const touch=event.changedTouches[0];
      if(event.timeStamp-start.time>350||Math.hypot(touch.clientX-start.x,touch.clientY-start.y)>10){lastTap=null;return;}
      const previous=lastTap;lastTap={x:touch.clientX,y:touch.clientY,time:event.timeStamp};
      if(!previous||start.time-previous.time>320||Math.hypot(touch.clientX-previous.x,touch.clientY-previous.y)>28)return;
      lastTap=null;
      const before=map().getZoom();
      requestAnimationFrame(()=>{
        if(editable()||modeTransition||Math.abs(map().getZoom()-before)>.01)return;
        const doc=app.activeDocument,layout=doc?.activeLayout,canvas=document.getElementById('document-canvas');
        if(!canvas||typeof doc?.getScaleZoom!=='function'||typeof layout?.canvasToDocumentPoint!=='function'
            ||typeof layout?.documentToViewX!=='function'||typeof layout?.documentToViewY!=='function'||!layout.frameSize?.clone)return;
        const rect=canvas.getBoundingClientRect(),dpi=app.dpiScale||1,point=layout.frameSize.clone();
        const x=Math.max(0,Math.min(rect.width,touch.clientX-rect.left))*dpi,y=Math.max(0,Math.min(rect.height,touch.clientY-rect.top))*dpi;
        point.pX=x;point.pY=y;
        const anchor=layout.canvasToDocumentPoint(point.clone());
        let target;
        if(appliedZoom!==null&&Math.abs(before-appliedZoom)<.02){target=baseZoom;appliedZoom=null;}
        else{baseZoom=before;target=Math.max(0,Math.min(18,map().getMaxZoom?.()??18,doc.getScaleZoom(2,before)));appliedZoom=target;}
        releaseViewportPin();
        // Supply the native document and frame anchors before changing scale.
        // File-based slide layouts otherwise rebuild from old physical offsets.
        layout.applyZoom(target,anchor,point);
        const finish=()=>{
          const next=app.activeDocument?.activeLayout;if(!next)return;
          // Use the engine's own page/cell coordinate transforms for the focal
          // anchor; this also works with the stacked native slide layout.
          const dx=next.documentToViewX(anchor)-x,dy=next.documentToViewY(anchor)-y;
          if(Number.isFinite(dx)&&Number.isFinite(dy)){
            if(next.type==='ViewLayoutFileBased'){
              next.scrollTo(next.scrollProperties.viewX+dx,next.scrollProperties.viewY+dy);
              map()._docLayer?._checkSelectedPart?.();
            }else next.scroll(dx,dy);
          }
          rememberViewport();updateNavigation();
        };
        if(app.layoutingService?.onDrain)app.layoutingService.onDrain(finish);else requestAnimationFrame(finish);
      });
    },{passive:true,capture:true});
    document.addEventListener('touchcancel',()=>{down=null;lastTap=null;},{passive:true});
  }
  function installPresentationPinchAnchor(){
    if(map().getDocType()!=='presentation')return;
    const wrapped=new WeakSet();
    let pinch=null,generation=0;
    const allowed=target=>target?.closest?.('#document-container')&&!target.closest('a,input,button,[role=dialog]');
    const focal=touches=>{
      const rect=document.getElementById('document-canvas')?.getBoundingClientRect();
      if(!rect)return null;
      const dpi=app.dpiScale||1;
      return {x:((touches[0].clientX+touches[1].clientX)/2-rect.left)*dpi,
        y:((touches[0].clientY+touches[1].clientY)/2-rect.top)*dpi};
    };
    function wrap(layout){
      if(layout?.type!=='ViewLayoutFileBased'||typeof layout.applyZoom!=='function'||wrapped.has(layout))return;
      wrapped.add(layout);const apply=layout.applyZoom;
      layout.applyZoom=function(value,...args){
        const anchor=pinch;
        if(!anchor||anchor.layout!==this||Date.now()>anchor.until||editable()||modeTransition
            ||app.activeDocument?.activeLayout!==this||Math.abs(value-map().getZoom())<.001)return apply.call(this,value,...args);
        const ticket=++generation;
        // Native file-based zoom otherwise retains physical scroll pixels.
        // Give it the actual document anchor before rebuilding its view.
        const result=apply.call(this,value,anchor.point.clone(),...args.slice(1));
        const finish=()=>{
          if(ticket!==generation||editable()||app.activeDocument?.activeLayout!==this)return;
          const dx=this.documentToViewX(anchor.point)-anchor.x,dy=this.documentToViewY(anchor.point)-anchor.y;
          if(Number.isFinite(dx)&&Number.isFinite(dy))this.scrollTo(this.scrollProperties.viewX+dx,this.scrollProperties.viewY+dy);
          map()._docLayer?._checkSelectedPart?.();
          rememberViewport();updateNavigation();
        };
        if(app.layoutingService?.onDrain)app.layoutingService.onDrain(finish);else requestAnimationFrame(finish);
        return result;
      };
    }
    wrap(app.activeDocument?.activeLayout);
    document.addEventListener('touchstart',event=>{
      if(event.touches.length!==2||editable()||modeTransition||!initialViewportRestored||!allowed(event.target)){
        if(event.touches.length===1){pinch=null;++generation;}return;
      }
      const layout=app.activeDocument?.activeLayout,at=focal(event.touches);
      if(layout?.type!=='ViewLayoutFileBased'||!at)return;
      // Permission changes can replace the native layout, while the document and
      // these listeners stay alive. Wrap each real layout once, without retaining it.
      wrap(layout);
      const point=layout.frameSize.clone();point.pX=at.x;point.pY=at.y;
      pinch={layout,point:layout.canvasToDocumentPoint(point),x:at.x,y:at.y,until:Date.now()+1500};++generation;
    },{capture:true,passive:true});
    document.addEventListener('touchmove',event=>{
      if(!pinch||event.touches.length!==2)return;
      const at=focal(event.touches);if(at){pinch.x=at.x;pinch.y=at.y;pinch.until=Date.now()+1500;}
    },{capture:true,passive:true});
    document.addEventListener('touchcancel',()=>{pinch=null;++generation;},{capture:true,passive:true});
  }
  function installPresentationFit(){
    if(map().getDocType()!=='presentation')return;
    const layer=map()._docLayer,original=layer._fitWidthZoom;
    if(typeof original==='function')layer._fitWidthZoom=function(...args){
      if(app.file?.fileBasedView&&!editable()){
        // The native helper fits the height of the entire stacked file. Use
        // actual per-slide geometry, and retain a user's manual reading zoom.
        if(slideFitZoom===null||Math.abs(map().getZoom()-slideFitZoom)<.02)fitPresentation();
        return;
      }
      return original.apply(this,args);
    };
    let gesture=null;
    document.addEventListener('touchstart',event=>{
      const target=event.target;
      if(!target?.closest?.('#document-container')||event.touches.length!==1||editable()||modeTransition||!initialViewportRestored
          ||slideFitZoom===null||map().getZoom()>slideFitZoom+.05
          ||target?.closest?.('#studio-office-header,#studio-office-bottom,#studio-office-pages,.studio-ui-popup,a,input,button,[role=dialog]')){
        gesture=null;return;
      }
      const touch=event.touches[0];gesture={x:touch.clientX,y:touch.clientY,time:event.timeStamp,index:navigationState()?.index};
    },{passive:true,capture:true});
    document.addEventListener('touchend',event=>{
      const start=gesture;gesture=null;if(!start||event.touches.length||!event.changedTouches.length)return;
      const touch=event.changedTouches[0],dx=touch.clientX-start.x,dy=touch.clientY-start.y;
      if(Math.abs(dx)<70||Math.abs(dx)<Math.abs(dy)*1.8||objectSelected()||app.activeDocument?.activeView?.hasTextSelection)return;
      requestAnimationFrame(()=>{
        if(!editable()&&!modeTransition&&navigationState()?.index===start.index)navigateTo(start.index+(dx<0?1:-1));
      });
    },{passive:true,capture:true});
    document.addEventListener('touchcancel',()=>gesture=null,{passive:true});
  }
  function rememberRotationView(){
    const width=document.getElementById('document-container')?.clientWidth||innerWidth;
    if(!stableReadWidth)stableReadWidth=width;
    if(width===stableReadWidth&&!modeTransition){const value=snapshot();if(validViewport(value))stableReadViewport=value;}
  }
  window.addEventListener('resize',()=>{
    if(!policy.ready||!initialViewportRestored||modeTransition||!stableReadViewport)return;
    const width=document.getElementById('document-container')?.clientWidth||innerWidth;
    if(Math.abs(width-stableReadWidth)<1)return;
    const value=stableReadViewport,generation=++rotationGeneration;stableReadWidth=width;
    requestAnimationFrame(()=>requestAnimationFrame(()=>{
      if(generation!==rotationGeneration)return;
      restore(value,()=>{
        if(generation!==rotationGeneration)return;
        holdViewport(snapshot());stableReadViewport=snapshot();update();persistViewport();
      });
    }));
  });
  function fitWidth(){
    if(map()?.getDocType()==='presentation'){fitPresentation();return;}
    if(typeof map()?._docLayer?._fitWidthZoom!=='function')return;
    releaseViewportPin();map()._docLayer._fitWidthZoom(null,null,true);rememberViewport();updateNavigation();
  }
  policy.viewerState=navigationState;
  policy.navigate=navigateTo;
  function traceRestore(stage, desired, error) {
    try {
      const layout=window.app?.activeDocument?.activeLayout, layer=map()?._docLayer;
      const actual=snapshot();
      restoreTrace.push({
        stage,generation:transitionGeneration,targetY:desired?.y,y:actual?.y,zoom:actual?.zoom,
        layout:layout?.type,scrollY:layout?.scrollProperties?.viewY,
        viewH:layout?.viewSize?.pY,frameH:layout?.frameSize?.pY,
        scale:Number(window.app?.twipsToPixels),scaleType:typeof window.app?.twipsToPixels,
        pending:Boolean(layer?._restoringViewScroll),
        nativeHelper:typeof layer?._viewState?.onViewPositionMsg==='function',
        error:error ? String(error.message || error).slice(0,100) : undefined
      });
      if(restoreTrace.length>14) restoreTrace.shift();
    } catch(ignore) { }
  }
  function validViewport(value) {
    return value && ['x','y','zoom','part'].every(key => Number.isFinite(value[key]))
      && Math.abs(value.x)<=1e12 && Math.abs(value.y)<=1e12 && value.zoom>=0 && value.zoom<=30
      && Number.isInteger(value.part) && value.part>=0 && value.part<=1000000;
  }
  function restore(value, done, generation) {
    const current=()=>generation===undefined || generation===transitionGeneration;
    if(!current()) return;
    if (!validViewport(value)) {done?.();return;}
    traceRestore('restore-request',value);
    const drain = task => window.app?.layoutingService?.onDrain ? app.layoutingService.onDrain(task) : setTimeout(task,0);
    drain(() => {
      if (!current() || !map()) return;
      const layout = window.app?.activeDocument?.activeLayout;
      if (!layout) {done?.();return;}
      installViewportPin(layout);
      if (map().getDocType()!=='text' && map().getCurrentPartNumber?.() !== value.part) map().setPart?.(value.part);
      traceRestore('before-zoom',value);
      try {layout.applyZoom?.(value.zoom);}
      catch(error) {traceRestore('zoom-error',value,error);persistViewport();throw error;}
      traceRestore('after-zoom',value);
      drain(() => {
        if(!current()) return;
        const active=window.app?.activeDocument?.activeLayout, ratio=window.app.twipsToPixels;
        traceRestore('before-scroll',value);
        try {
        if (Number.isFinite(ratio)) {
          const layer=map()?._docLayer, nativeViewState=layer?._viewState;
          if(map().getDocType()==='text' && active?.type!=='ViewLayoutMultiPage' && typeof nativeViewState?.onViewPositionMsg==='function') {
            // The pinned native ViewState also protects the restored offset from
            // the next asynchronous cursor update; a direct layout scroll does not.
            nativeViewState.onViewPositionMsg('viewposition: x='+Math.round(value.x)+' y='+Math.round(value.y));
            ownedNativeRestore=layer._savedScrollPos || null;
          } else {
            let x=value.x,y=value.y;
            const frame=active?.frameSize;
            if(value.layoutType===active?.type && Number.isFinite(value.frameWidth)&&Number.isFinite(value.frameHeight)
                && frame && Math.abs(frame.x-value.frameWidth)>1){
              // Keep the document point at the viewport centre through rotation.
              x+=value.frameWidth/2-frame.x/2;y+=value.frameHeight/2-frame.y/2;
            }
            active?.scrollTo?.(x*ratio,y*ratio);
            if(active?.type==='ViewLayoutFileBased')map()._docLayer?._checkSelectedPart?.();
          }
        }
        } catch(error) {traceRestore('scroll-error',value,error);persistViewport();throw error;}
        traceRestore('after-scroll',value);
        drain(()=>{if(current()) done?.();});
      });
    });
  }
  function installViewportPin(layout) {
    if(!layout || layout.type!=='ViewLayoutWriter' || pinnedLayouts.has(layout)) return;
    const refresh=layout.refreshVisibleAreaRectangle;
    if(typeof refresh!=='function') return;
    layout.refreshVisibleAreaRectangle=function(...args) {
      const pin=heldViewport, scale=window.app?.twipsToPixels, properties=this.scrollProperties;
      if(pin?.layoutType===this.type && properties && Number.isFinite(scale)
          && Number.isFinite(pin.offsetX) && Number.isFinite(pin.offsetY)) {
        const x=pin.offsetX*scale, y=pin.offsetY*scale;
        if(Math.abs(properties.viewX-x)>0.01 || Math.abs(properties.viewY-y)>0.01)
          traceRestore('pin-refresh',pin);
        properties.viewX=x;properties.viewY=y;
      }
      return refresh.apply(this,args);
    };
    pinnedLayouts.add(layout);
  }
  function holdViewport(value) {
    const layout=window.app?.activeDocument?.activeLayout, scale=window.app?.twipsToPixels;
    const properties=layout?.scrollProperties, rect=layout?.viewedRectangle;
    if(!validViewport(value) || !properties || !rect || !Number.isFinite(scale) || scale<=0) {
      heldViewport=null;return;
    }
    heldViewport={...value,layoutType:layout.type,
      offsetX:properties.viewX/scale+value.x-rect.x1,
      offsetY:properties.viewY/scale+value.y-rect.y1};
    installViewportPin(layout);
  }
  function beginModeTransition(value) {
    if(!modeTransition || !heldViewport) holdViewport(value);
    transitionViewport=value;modeTransition=true;
    return ++transitionGeneration;
  }
  function settleModeTransition(value, generation) {
    // Native cursor activation can arrive after the synchronous permission event.
    // Keep tools gated through the layout drain and that short Android UI transition.
    restore(value,()=>setTimeout(()=>restore(value,()=>{
      if(generation!==transitionGeneration) return;
      modeTransition=false;update();traceRestore('settled',value);persistViewport();
    },generation),500),generation);
  }
  function releaseViewportPin() {
    heldViewport=null;
    const layer=map()?._docLayer;
    if(ownedNativeRestore && layer?._savedScrollPos===ownedNativeRestore) {
      layer._savedScrollPos=null;layer._restoringViewScroll=false;ownedNativeRestore=null;
    }
  }
  function cancelModeRestore(event) {
    if(!event.isTrusted || bar?.contains(event.target) || header?.contains(event.target) || bottom?.contains(event.target)) return;
    releaseViewportPin();
    if(modeTransition) {
      ++transitionGeneration;modeTransition=false;update();
    }
  }
  for(const name of ['pointerdown','touchstart','wheel','keydown','beforeinput','compositionstart'])
    document.addEventListener(name,cancelModeRestore,true);
  function persistViewport() {
    if(!initialViewportRestored) return;
    rememberRotationView();
    let value;
    try { value=(modeTransition && validViewport(transitionViewport) ? transitionViewport : snapshot()) || {error:'layout-unavailable',family:map()?.getDocType?.()}; }
    catch(error) { value={error:String(error.message || error),family:map()?.getDocType?.()}; }
    // The native validator stores only valid coordinates. Invalid values are
    // retained separately as bounded view diagnostics, never as document data.
    if(validViewport(value) && restoreTrace.length) {
      value.restoreTrace=restoreTrace.slice(-14);
      while(JSON.stringify(value).length>3500 && value.restoreTrace.length) value.restoreTrace.shift();
    }
    const text=JSON.stringify(value);
    if (text!==lastViewport) {bridge()?.saveStudioViewState?.(text);lastViewport=text;}
  }
  policy.flushView=persistViewport;
  function rememberViewport() {
    rememberRotationView();
    clearTimeout(persistTimer); persistTimer=setTimeout(persistViewport,250);
  }
  function installModeGate() {
    const m=map(), enter=m._switchToEditMode;
    if (typeof enter!=='function' || typeof m.setPermission!=='function') return false;
    m._switchToEditMode=function(...args) {
      if(!explicitEditRequest)return false;
      if(modeTransition || !initialViewportRestored) return false;
      const value=snapshot();
      if (new URLSearchParams(location.search).get('permission')!=='edit' || !bridge()?.requestStudioEdit?.()) {
        hint.textContent='이 문서는 편집할 수 없습니다.';return false;
      }
      const generation=beginModeTransition(value);traceRestore('begin-edit',value);
      policy.authorized=true;policy.wasAuthorized=true;
      const result=enter.apply(this,args);traceRestore('edit-returned',value);
      updateNow();refreshLayout();settleModeTransition(value,generation);return result;
    };
    const permission=m.setPermission;
    m.setPermission=function(value,...args) {
      if((value==='readonly'||value==='view')&&actions){try{flushSettings();}catch(error){UI.toast(error.message,true);return false;}}
      const viewport=modeTransition && validViewport(transitionViewport) ? transitionViewport : snapshot();
      const generation=beginModeTransition(viewport);traceRestore('begin-'+String(value).slice(0,20),viewport);
      const result=permission.call(this,value,...args);
      // Upstream commits a pending Calc cell before entering read-only mode.
      // Do not revoke the gate before that commit has reached the native core.
      if (value==='readonly' || value==='view') policy.authorized=false;
      updateNow();refreshLayout();settleModeTransition(viewport,generation);return result;
    };
    return true;
  }
  function uno(name, args) {
    if (!editable()) return;
    if(!['Copy','SelectAll'].includes(name))policy.lastEditCommand=Date.now();
    // Android's clipboard helper consumes EVERY command and drops its args.
    // It is only valid for argument-free clipboard operations.
    const settingsInput=document.activeElement?.matches('#studio-office-actions input[type=number],#studio-office-actions input[type=color]')?document.activeElement:null;
    const clipboard=['Copy','Cut','Paste','PasteSpecial','PasteUnformatted'].includes(name);
    if(clipboard&&!args&&map()._clip?.filterExecCopyPaste('.uno:'+name)) {map().focus(false);return;}
    if(name==='FontHeight'&&args?.['FontHeight.Height']&&typeof map().applyFontSize==='function')
      map().applyFontSize(String(args['FontHeight.Height'].value));
    else map().sendUnoCommand('.uno:'+name,args);
    if(settingsInput?.isConnected){if(document.activeElement!==settingsInput)settingsInput.focus({preventScroll:true});}
    else map().focus(false);
  }
  function command(label, name, needsObject = false) {
    return { label, name, needsObject, run: () => uno(name) };
  }
  const bundledFonts={
    '나눔고딕':'NanumGothic-Regular.ttf','나눔명조':'NanumMyeongjo-Regular.ttf','고운돋움':'GowunDodum-Regular.ttf','고운바탕':'GowunBatang-Regular.ttf',
    'NanumGothic':'NanumGothic-Regular.ttf','NanumMyeongjo':'NanumMyeongjo-Regular.ttf','Gowun Dodum':'GowunDodum-Regular.ttf','Gowun Batang':'GowunBatang-Regular.ttf','Lato':'Lato-Regular.ttf','Cousine':'Cousine-Regular.ttf',
    'Noto Sans KR':'NotoSansKR.ttf','Noto Sans KR Thin':'NotoSansKR.ttf','Caladea':'Caladea-Regular.ttf','Carlito':'Carlito-Regular.ttf',
    'Gentium Basic':'GenBasR.ttf','Gentium Book Basic':'GenBkBasR.ttf',
    'Liberation Mono':'LiberationMono-Regular.ttf','Liberation Sans':'LiberationSans-Regular.ttf',
    'Liberation Sans Narrow':'LiberationSansNarrow-Regular.ttf','Liberation Serif':'LiberationSerif-Regular.ttf'
  };
  const fontFaces=new Map();
  const state=name=>map()?.stateChangeHandler?.getItemValue('.uno:'+name);
  const fonts=()=>Object.keys(map()?.getToolbarCommandValues?.('.uno:CharFontName')||{}).filter(name=>name.trim()).sort();
  function button(label,run,parent=actions){
    const b=document.createElement('button');b.type='button';b.className='studio-office-action';b.textContent=label;b.setAttribute('aria-label',label);UI.retain(b);b.onclick=()=>{if(!b.disabled){releaseViewportPin();run();update();}};parent.append(b);return b;
  }
  function add(item,parent=actions){const b=button(item.label,item.run,parent);if(item.name)b.dataset.command=item.name;controls.push({b,item});return b;}
  function flushSettings(){return UI.flushFields(actions);}
  function closeSheet(){const restoreFocus=actions.contains(document.activeElement);try{flushSettings();}catch(error){UI.toast(error.message,true);return;}picker?.dispose();picker=null;groupOpen=false;fontList=false;sheet.hidden=true;renderDock();refreshLayout();if(restoreFocus&&editable())map().focus(false);}
  function openSheet(name){try{flushSettings();}catch(error){UI.toast(error.message,true);return;}activeTab=name;groupOpen=true;fontList=false;render();}
  function currentContext(){if(objectSelected())return '그림';if(map()?.getDocType()==='spreadsheet')return '셀';if(/table|cell/i.test(contextName))return '표';if(map()?.getDocType()==='presentation')return '슬라이드';return '표';}
  function renderDock(){
    tabs.replaceChildren();const context=currentContext();
    const family=map().getDocType();
    const dock=family==='spreadsheet'?[['셀','table'],['서식','char'],['수식','insert'],['삽입','insert'],['시트','table']]:
      family==='presentation'?[['슬라이드','table'],['글자','char'],['도형','insert'],['이미지','image'],['더보기','more']]:
      [['글자','char'],['문단','para'],[context,context==='그림'?'image':'table'],['삽입','insert'],['더보기','more']];
    for(const [label,icon] of dock){
      const b=UI.dockButton(label,icon,()=>{if(groupOpen&&activeTab===label)closeSheet();else openSheet(label);});b.setAttribute('aria-selected',String(groupOpen&&activeTab===label));tabs.append(b);
    }
  }
  function update(){reportUiTextFocus();if(!updateFrame)updateFrame=requestAnimationFrame(()=>{updateFrame=0;updateNow();});}
  function sync(node,key,value){if(node&&node[key]!==value)node[key]=value;}
  function attribute(node,name,value){if(node.getAttribute(name)!==String(value))node.setAttribute(name,String(value));}
  function updateNow(){
    reader?.sync();updateNavigation();
    if(initialViewportRestored&&!policy.initialIntentHandled){policy.initialIntentHandled=true;if(policy.modeSupported&&new URLSearchParams(location.search).get('studioopen')==='EDIT')setTimeout(()=>requestEditing(),0);}
    if(!bar)return;const editing=editable(),object=objectSelected();
    sync(bar.dataset,'editing',String(editing));const searching=groupOpen&&(activeTab==='찾기'||activeTab==='슬라이드 목록'||activeTab==='시트 목록');sync(bottom,'hidden',!editing&&!searching);sync(sheet,'hidden',!groupOpen||(!editing&&!searching));sync(tabs,'hidden',!editing);
    if(cellActions){const hidden=!(editing&&!modeTransition&&map().getDocType()==='spreadsheet'&&(window.app?.file?.textCursor?.visible||map().formulabar?.hasFocus?.()||map().formulabar?.isInEditMode?.()));if(cellActions.hidden!==hidden){cellActions.hidden=hidden;refreshLayout();}}
    sync(modeLabel,'textContent',editing?'편집 중':'원본 보기');
    attribute(modeButton,'aria-label','편집하기');
    sync(modeButton,'hidden',Boolean(bridge()?.isStudioConversionOnly?.())||editing||!policy.modeSupported||new URLSearchParams(location.search).get('permission')!=='edit');
    sync(modeButton,'disabled',modeTransition||!initialViewportRestored);
    sync(saveButton,'hidden',!editing&&!policy.changed);sync(saveButton,'disabled',modeTransition||!policy.changed);
    sync(undoButton,'hidden',!editing);sync(redoButton,'hidden',!editing);
    const search=header.querySelector('#studio-office-search');sync(search,'hidden',editing||!searchService());
    for(const {b,item}of controls){const value=item.name&&state(item.name);sync(b,'disabled',Boolean(!editing||modeTransition||(item.needsObject&&!object)||value==='disabled'));if(value==='true'||value==='false')attribute(b,'aria-pressed',value);else if(b.hasAttribute('aria-pressed'))b.removeAttribute('aria-pressed');}
    sync(undoButton,'disabled',!editing||modeTransition||state('Undo')==='disabled');sync(redoButton,'disabled',!editing||modeTransition||state('Redo')==='disabled');
    const back=header.querySelector('#studio-office-back');attribute(back,'aria-label',editing?'보기로 전환':'돌아가기');sync(back,'disabled',modeTransition||!initialViewportRestored);
    const input=actions.querySelector('[aria-label="크기(pt)"]');if(input&&document.activeElement!==input){const value=state('FontHeight');if(value!==undefined&&Number.isFinite(Number(value))){input.value=Number(value)>0?value:'';input.placeholder=Number(value)>0?'':'혼합';}}
    const font=actions.querySelector('[data-current-font]');if(font){const name=state('CharFontName')===undefined?'문서 글꼴':state('CharFontName')||'혼합 글꼴';sync(font,'textContent',name+(fonts().includes(name)?'':' · 대체 표시')+' ▾');attribute(font,'aria-label','글꼴 선택');attribute(font,'aria-description','현재 글꼴: '+name);}
    sync(hint,'textContent',editing?'편집 중':'원본 보기');
    const signature=JSON.stringify([map().getNumberOfParts?.(),map().getCurrentPartNumber?.(),map()._docLayer?._partNames,window.app?.calc?.getHiddenPartNameArray?.()]);
    if(signature!==partsSignature){partsSignature=signature;if(groupOpen&&['시트','시트 목록','슬라이드','슬라이드 목록'].includes(activeTab)){render();return;}}
    const context=currentContext();if(context!==previousContext){previousContext=context;if(groupOpen&&['그림','표','셀'].includes(activeTab))closeSheet();renderDock();}
  }
  function card(title){if(title){const h=document.createElement('div');h.className='studio-ios-section';h.textContent=title;actions.append(h);}const c=document.createElement('div');c.className='studio-ios-card';actions.append(c);return c;}
  function segment(parent){const el=document.createElement('div');el.className='studio-ios-segment';parent.append(el);return el;}
  function scroll(parent){const el=document.createElement('div');el.className='studio-ios-scroll';parent.append(el);return el;}
  function grid(parent){const el=document.createElement('div');el.className='studio-ios-grid';parent.append(el);return el;}
  function row(parent=actions){const r=document.createElement('div');r.className='studio-ui-fields';parent.append(r);return r;}
  function numeric(label,value,apply,options={},parent=actions){const input=UI.field(row(parent),label,value,v=>{if(editable()&&!modeTransition){releaseViewportPin();apply(v);}},{min:1,max:4096,...options});input.disabled=!editable();return input;}
  function palette(label,name,property=name,parent){
    const host=parent||card(label),r=row(host);
    const apply=value=>uno(name,{[property]:{type:'long',value:parseInt(value.slice(1),16)}});
    UI.field(r,label,'#000000',apply,{type:'color'});
    const swatches=document.createElement('div');swatches.className='studio-ios-swatches';host.append(swatches);
    for(const value of ['#000000','#e53935','#1e88e5','#43a047','#ffeb3b','#ffffff']){const b=button(label+' '+value,()=>apply(value),swatches);b.className='studio-office-action studio-ios-swatch';b.textContent='●';b.style.background=value;}
  }
  async function previewFont(name){
    if(!bundledFonts[name]||typeof FontFace==='undefined')return false;
    if(!fontFaces.has(name)){const face=new FontFace(name,'url("'+new URL('../unpack/user/fonts/'+bundledFonts[name],location.href).href+'")');fontFaces.set(name,face.load().then(loaded=>{document.fonts.add(loaded);return true;}));}
    return fontFaces.get(name);
  }
  function render(){
    if(!actions)return;const view=snapshot();picker?.dispose();picker=null;actions.replaceChildren();controls.length=0;renderDock();
    sheet.querySelector('.studio-ui-sheet-head strong').textContent=fontList?'글꼴':activeTab;sheet.hidden=!groupOpen;
    const family=map().getDocType();
    if(!groupOpen){update();refreshLayout();return;}
    if(fontList){
      const available=fonts();
      picker=UI.fontPicker(actions,{fonts:available,current:state('CharFontName'),onPick:name=>{if(!editable()||modeTransition)return;uno('CharFontName',{'CharFontName.FamilyName':{type:'string',value:name}});fontList=false;render();},preview:previewFont,key:'studio-office-fonts',note:'엔진이 실제 제공하는 글꼴 · 번들 파일이 없는 글꼴은 미리보기 제한을 표시합니다. 선택 영역 또는 이후 입력에 적용됩니다.'});
      update();refreshLayout();return;
    }
    if(activeTab==='시트 목록'){
      const count=map().getNumberOfParts(),current=map().getCurrentPartNumber(),hidden=new Set(window.app?.calc?.getHiddenPartNameArray?.()||[]);
      const sheetGrid=grid(card('시트 선택'));
      for(let i=0;i<count;i++){const name=map()._docLayer?._partNames?.[i]||('시트 '+(i+1));if(hidden.has(name))continue;
        const b=button(name,()=>{navigateTo(i);closeSheet();},sheetGrid);b.setAttribute('aria-pressed',String(i===current));}
      update();refreshLayout();return;
    }
    if(activeTab==='찾기'){
      const searchCard=card(),r=row(searchCard),q=document.createElement('input');r.className='studio-ui-fields studio-office-find-row';q.type='search';q.id='studio-office-search-query';q.setAttribute('aria-label','찾을 내용');q.placeholder='찾을 내용';r.append(q);
      const find=backwards=>{if(q.value&&searchService()){releaseViewportPin();searchService().search(q.value,backwards);}};
      button('이전 결과',()=>find(true),r);button('다음 결과',()=>find(false),r);
      q.onkeydown=e=>{if(e.key==='Enter'){e.preventDefault();find(false);}};
      update();refreshLayout();return;
    }else if(activeTab==='글자'||activeTab==='서식'){
      const fontCard=card('글꼴 · 크기');
      const font=button((state('CharFontName')||'문서 글꼴')+' ▾',()=>{fontList=true;render();},fontCard);font.className='studio-office-action studio-ios-disclosure';font.dataset.currentFont='true';font.setAttribute('aria-label','글꼴 선택');font.setAttribute('aria-description','현재 글꼴: '+(state('CharFontName')||'혼합 글꼴'));
      numeric('크기(pt)',state('FontHeight')!==undefined&&Number(state('FontHeight'))<=0?'':Number(state('FontHeight'))||12,v=>uno('FontHeight',{'FontHeight.Height':{type:'float',value:v}}),{step:.5},fontCard);
      const sizes=document.createElement('div');sizes.className='studio-ios-sizes';fontCard.append(sizes);for(const size of [8,9,10,11,12,14,16,18,20,24,28,32])button(String(size),()=>{actions.querySelector('[aria-label="크기(pt)"]')?.studioSet?.(size);uno('FontHeight',{'FontHeight.Height':{type:'float',value:size}});},sizes);
      const styleCard=card('스타일');
      const primaryStyle=segment(styleCard);for(const [label,name]of [['굵게','Bold'],['기울임','Italic'],['밑줄','Underline'],['취소선','Strikeout']])add(command(label,name),primaryStyle);
      const scriptStyle=segment(styleCard);for(const [label,name]of [['위 첨자','SuperScript'],['아래 첨자','SubScript']])add(command(label,name),scriptStyle);
      const colorCard=card('색상');
      palette('글자색',family==='text'?'Color':'FontColor',undefined,colorCard);
      if(family==='text')palette('형광펜·글자 배경색','CharBackColor',undefined,colorCard);
      if(family==='spreadsheet')palette('셀 배경색','BackgroundColor',undefined,colorCard);
      const extraGrid=grid(card('서식 도구'));
      if(family==='spreadsheet')add(command('셀 정렬·숫자·테두리','FormatCellDialog'),extraGrid);
      add(command('자간·장평·글자 위치','FontDialog'),extraGrid);add(command('선택 글자 서식 초기화','ResetAttributes'),extraGrid);
    }else if(activeTab==='문단'){
      if(family==='spreadsheet'){const cellBtn=add(command('셀 정렬·줄바꿈','FormatCellDialog'),card('셀 정렬'));cellBtn.className='studio-office-action studio-ios-disclosure';update();refreshLayout();return;}
      const alignSeg=segment(card('정렬'));
      for(const [label,name]of [['왼쪽 정렬','LeftPara'],['가운데 정렬','CenterPara'],['오른쪽 정렬','RightPara'],['양쪽 정렬','JustifyPara']])add(command(label,name),alignSeg);
      const listGrid=grid(card('목록 · 들여쓰기'));
      for(const [label,name]of [['글머리표','DefaultBullet'],['번호 매기기','DefaultNumbering'],['들여쓰기 증가','IncrementIndent'],['들여쓰기 감소','DecrementIndent']])add(command(label,name),listGrid);
      const pageGrid=grid(card('간격 · 페이지'));
      add(command('줄 간격·문단 간격·테두리','ParagraphDialog'),pageGrid);
      if(family==='text'){add(command('쪽 설정','PageDialog'),pageGrid);add(command('쪽 나누기','InsertPagebreak'),pageGrid);}
    }else if(activeTab==='표'){
      const structGrid=grid(card('표 · 행 · 열'));
      for(const [label,name]of [['표 삽입','InsertTable'],['위에 행','InsertRowsBefore'],['아래에 행','InsertRowsAfter'],['왼쪽 열','InsertColumnsBefore'],['오른쪽 열','InsertColumnsAfter'],['행 삭제','DeleteRows'],['열 삭제','DeleteColumns']])add(command(label,name),structGrid);
      const cellGrid=grid(card('셀 · 서식'));
      for(const [label,name]of [['셀 병합','MergeCells'],['셀 나누기','SplitCell'],['표·셀 서식','TableDialog'],['행 높이','SetRowHeight'],['열 너비','SetColumnWidth'],['표 삭제','DeleteTable']])add(command(label,name),cellGrid);
    }else if(activeTab==='수식'){
      const fxCard=card('수식 도구'),fxGrid=grid(fxCard);
      add(command('함수 마법사','FunctionDialog'),fxGrid);add(command('전체 다시 계산','CalculateHard'),fxGrid);
      button('수식 입력줄',()=>{closeSheet();map().formulabar?.focus();},fxGrid);
      button('더보기',()=>openSheet('더보기'),fxGrid);
      const help=document.createElement('p');help.className='studio-ios-note';help.textContent='선택한 셀의 수식은 엔진 수식 입력줄 또는 함수 마법사에서 편집합니다. 계산은 LibreOffice가 수행합니다.';fxCard.append(help);
    }else if(activeTab==='시트'){
      const count=map().getNumberOfParts?.()||0,current=map().getCurrentPartNumber?.()||0,hidden=new Set(window.app?.calc?.getHiddenPartNameArray?.()||[]);
      const strip=scroll(card('시트 선택'));
      for(let part=0;part<count;part++){if(hidden.has(map()._docLayer?._partNames?.[part]))continue;const b=button(map()._docLayer?._partNames?.[part]||('시트 '+(part+1)),()=>{map().setPart(part);render();},strip);b.setAttribute('aria-pressed',String(part===current));}
      const manageGrid=grid(card('시트 관리'));
      add({label:'새 시트',run:()=>{if(editable()&&typeof map().insertPage==='function')map().insertPage(count);}},manageGrid);
      add(command('시트 복제','DuplicateSheet'),manageGrid);add(command('행·열 고정','FreezePanes'),manageGrid);
      button('더보기',()=>openSheet('더보기'),manageGrid);
      const editCard=card('시트 이름 · 삭제'),rename=row(editCard),input=document.createElement('input');input.type='text';input.value=map()._docLayer?._partNames?.[current]||'';input.setAttribute('aria-label','시트 이름');input.maxLength=31;input.style.flex='1';rename.append(input);
      button('시트 이름 적용',()=>{if(!editable())return;const name=input.value.trim(),existing=map()._docLayer?._partNames||[];if(!name||/[\\/:*?\[\]]/.test(name)||existing.some((n,i)=>i!==current&&n.toLocaleLowerCase()===name.toLocaleLowerCase())){UI.toast('중복되거나 사용할 수 없는 시트 이름입니다.',true);return;}map().renamePage(name,current);},rename);
      const del=button('현재 시트 삭제',()=>{if(!editable())return;const confirm=row(editCard),note=document.createElement('span');note.className='studio-ios-note';note.textContent='선택한 시트와 내용을 삭제할까요?';confirm.append(note);button('시트 삭제 확인',()=>{if(!editable()||map().getCurrentPartNumber()!==current||map().getNumberOfParts()-(window.app?.calc?.getHiddenPartCount?.()||0)<=1){UI.toast('삭제할 시트를 다시 선택하세요.',true);return;}map().deletePage(current);render();},confirm);},editCard);del.className='studio-office-action studio-ios-disclosure';del.disabled=count-hidden.size<=1;
    }else if(activeTab==='도형'){
      const shapeGrid=grid(card('도형 삽입'));
      for(const [label,name]of [['텍스트 상자','Text'],['사각형','BasicShapes.rectangle'],['타원','BasicShapes.ellipse']])add(command(label,name),shapeGrid);
      const relSeg=segment(card('관련 도구'));
      button('선택 개체 도구',()=>openSheet('개체'),relSeg);button('문단',()=>openSheet('문단'),relSeg);
    }else if(activeTab==='셀'){
      const structGrid=grid(card('행 · 열 · 셀'));
      for(const [label,name]of [['행 삽입','InsertRowsBefore'],['열 삽입','InsertColumnsBefore'],['행 삭제','DeleteRows'],['열 삭제','DeleteColumns'],['셀 병합','MergeCells'],['행 높이','RowHeight'],['열 너비','ColumnWidth']])add(command(label,name),structGrid);
      const dataGrid=grid(card('서식 · 정렬 · 수식'));
      for(const [label,name]of [['셀 서식','FormatCellDialog'],['함수 마법사','FunctionDialog'],['오름차순','SortAscending'],['내림차순','SortDescending']])add(command(label,name),dataGrid);
      palette('셀 배경색','BackgroundColor',undefined,card('색상'));
    }else if(activeTab==='그림'||activeTab==='이미지'||activeTab==='개체'){
      const placeGrid=grid(card('삽입 · 배치'));
      add({label:'그림 삽입',run:()=>document.getElementById('insertgraphic')?.click()},placeGrid);
      add({label:'선택·이동',run:()=>{map()._docLayer.postKeyboardEvent('input',0,1280);map().focus(false);}},placeGrid);
      if(family==='text')add({label:'자유 배치',needsObject:true,run:()=>{uno('SetAnchorToPara');uno('WrapThrough');}},placeGrid);
      add(command('위치·크기','TransformDialog',true),placeGrid);
      const arrangeGrid=grid(card('정렬 · 순서 · 뒤집기'));
      for(const [label,name]of [['맨 앞으로','BringToFront'],['맨 뒤로','SendToBack'],['왼쪽 맞춤','ObjectAlignLeft'],['가운데 맞춤','AlignCenter'],['오른쪽 맞춤','ObjectAlignRight'],['좌우 뒤집기','FlipHorizontal'],['상하 뒤집기','FlipVertical']])add(command(label,name,true),arrangeGrid);
    }else if(activeTab==='삽입'){
      const insGrid=grid(card('개체 삽입'));
      add({label:'그림 삽입',run:()=>document.getElementById('insertgraphic')?.click()},insGrid);
      for(const [label,name]of [['텍스트 상자','Text'],['사각형','BasicShapes.rectangle'],['타원','BasicShapes.ellipse'],['하이퍼링크','HyperlinkDialog'],['특수문자','InsertSymbol']])add(command(label,name),insGrid);
      if(family==='text')add(command('표 삽입','InsertTable'),insGrid);
      if(family==='presentation')add(command('새 슬라이드','InsertPage'),insGrid);
    }else if(activeTab==='슬라이드'||activeTab==='슬라이드 목록'){
      const count=map().getNumberOfParts?.()||0,current=map().getCurrentPartNumber?.()||0;
      const list=scroll(card('슬라이드 목록'));list.setAttribute('aria-label','슬라이드 목록');
      for(let part=0;part<count;part++){const b=button('슬라이드 '+(part+1),()=>{if(modeTransition)return;map().setPart(part);if(editable()){map().deselectAll?.();map().selectPart?.(part,1,false);}render();},list);b.setAttribute('aria-pressed',String(part===current));}
      if(activeTab==='슬라이드'&&editable()){
        const slideCard=card('슬라이드 편집'),slideGrid=grid(slideCard);
        add(command('새 슬라이드','InsertPage'),slideGrid);add(command('슬라이드 복제','DuplicatePage'),slideGrid);
        const del=button('슬라이드 삭제',()=>{if(!editable()||map().getNumberOfParts()<=1)return;const confirm=row(slideCard);button('슬라이드 삭제 확인',()=>{if(editable()&&map().getCurrentPartNumber()===current&&map().getNumberOfParts()>1)uno('DeletePage');},confirm);},slideGrid);del.disabled=count<=1;
      }
    }else{
      const clipCard=card('클립보드'),clipSeg=segment(clipCard);
      for(const [label,name]of [['잘라내기','Cut'],['복사','Copy'],['붙여넣기','Paste']])add(command(label,name),clipSeg);
      const clipMore=segment(clipCard);
      for(const [label,name]of [['서식 없이 붙여넣기','PasteUnformatted'],['전체 선택','SelectAll']])add(command(label,name),clipMore);
      const toolsGrid=grid(card('도구 · 보기'));
      for(const [label,name]of [['찾기·바꾸기','SearchDialog'],['글자 모양','FontDialog']])add(command(label,name),toolsGrid);
      button(family==='presentation'?'슬라이드 도구':family==='spreadsheet'?'셀 도구':'표 도구',()=>openSheet(family==='presentation'?'슬라이드':family==='spreadsheet'?'셀':'표'),toolsGrid);
      button('개체',()=>openSheet('개체'),toolsGrid);button('읽기 모드로 전환',()=>map().setPermission('readonly'),toolsGrid);
    }
    update();refreshLayout();
    // Resizing the chrome keeps the current native document camera.
    if(validViewport(view)&&!modeTransition)restore(view);
  }
  async function saveAndClose(saveOriginal=true){
    if(modeTransition)return;
    try{
      const changed=flushSettings();
      if(!policy.changed&&(changed||Date.now()-(policy.lastEditCommand||0)<3000)){const end=Date.now()+3000;while(!policy.changed&&Date.now()<end)await new Promise(resolve=>setTimeout(resolve,40));}
      persistViewport();window.postMobileMessage(saveOriginal?'DOCUMENT_STUDIO_SAVE_AND_CLOSE':'BYE');
    }catch(error){UI.toast(String(error.message||error),true);}
  }
  function mount(){
    const wrapper=document.getElementById('toolbar-wrapper');if(!wrapper||!UI)return false;
    document.documentElement.dataset.studioOfficeHost='true';wrapper.classList.add('studio-office-host');
    bar=document.createElement('section');bar.id='studio-office-tools';bar.dataset.family=map().getDocType();wrapper.append(bar);
    header=document.createElement('header');header.className='studio-ui-header';header.id='studio-office-header';header.setAttribute('aria-label','문서');
    const back=UI.iconButton('studio-office-back','돌아가기','back',()=>{if(editable())map().setPermission('readonly');else{persistViewport();window.postMobileMessage('BYE');}});
    const title=document.createElement('strong');title.textContent=bridge()?.getStudioDocumentName?.()||'Office 문서';
    undoButton=UI.iconButton('studio-office-undo','실행 취소','undo',()=>{releaseViewportPin();uno('Undo');});
    redoButton=UI.iconButton('studio-office-redo','다시 실행','redo',()=>{releaseViewportPin();uno('Redo');});
    modeButton=document.createElement('button');modeButton.id='studio-office-edit';modeButton.className='studio-office-action';modeButton.textContent='편집하기';modeButton.onclick=()=>{requestEditing();update();};UI.retain(modeButton);
    saveButton=UI.iconButton('studio-office-save','저장 후 닫기','done',()=>{void saveAndClose();});
    const search=UI.iconButton('studio-office-search','찾기','search',()=>openSheet('찾기'));
    const more=UI.iconButton('studio-office-more','문서 메뉴','more');header.append(back,title,undoButton,redoButton,search,modeButton,saveButton,more);bar.append(header);
    modeLabel=document.createElement('span');modeLabel.id='studio-office-mode-label';hint=document.createElement('div');hint.id='studio-office-hint';hint.setAttribute('aria-live','polite');bar.append(modeLabel,hint);
    bottom=document.createElement('section');bottom.id='studio-office-bottom';bottom.setAttribute('aria-label','모바일 편집 도구');
    sheet=document.createElement('section');sheet.id='studio-office-sheet';sheet.hidden=true;UI.sheet(sheet,'글자',closeSheet);
    actions=document.createElement('div');actions.id='studio-office-actions';actions.setAttribute('role','toolbar');sheet.append(actions);
    tabs=document.createElement('div');tabs.id='studio-office-tabs';tabs.className='studio-ui-dock';tabs.setAttribute('role','toolbar');tabs.setAttribute('aria-label','편집 도구');cellActions=document.createElement('div');cellActions.className='studio-ui-fields';cellActions.hidden=true;cellActions.setAttribute('aria-label','셀 입력');
    button('셀 입력 완료',()=>{if(editable())app.dispatcher?.dispatch('acceptformula');},cellActions);
    button('셀 입력 취소',()=>{if(editable())app.dispatcher?.dispatch('cancelformula');},cellActions);
    bottom.append(sheet,cellActions,tabs);
    navigationBar=document.createElement('nav');navigationBar.id='studio-office-pages';navigationBar.setAttribute('aria-label','문서 탐색');
    const navButton=(label,text,action)=>{const b=document.createElement('button');b.type='button';b.textContent=text;b.setAttribute('aria-label',label);b.onclick=action;UI.retain(b);navigationBar.append(b);return b;};
    navigationPrevious=navButton('이전 페이지','‹',()=>navigateTo((navigationState()?.index||0)-1));
    navigationLabel=navButton('페이지 이동','1 / 1',choosePage);
    navigationZoom=navButton('화면 너비 맞춤','100%',fitWidth);
    navigationNext=navButton('다음 페이지','›',()=>navigateTo((navigationState()?.index||0)+1));
    const lower=document.getElementById('toolbar-down');if(lower)lower.before(navigationBar,bottom);else document.body.append(navigationBar,bottom);
    reader=UI.readingChrome({header,editable,capture:snapshot,restore,layout:refreshLayout,canToggle:()=>!modeTransition&&!objectSelected()&&!app.file?.textCursor?.visible});reader.bind(document);
    UI.popup(more,()=>[
      {label:policy.changed?'수정됨 · 작업 복사본 보호 중':editable()?'편집 모드 · 변경 사항 없음':'수정 없이 원본 보기',disabled:true},
      {separator:true},
      {heading:'보기 · 탐색'},
      {label:reader.fullscreen?'메뉴 표시':'전체 화면 보기',hidden:editable(),action:()=>reader.toggle()},
      {label:editable()?'찾기·바꾸기':'찾기',disabled:!editable()&&!searchService(),action:()=>editable()?uno('SearchDialog'):openSheet('찾기')},
      {label:'페이지 이동',hidden:family==='spreadsheet',action:choosePage},
      {label:'첫 페이지',hidden:family==='spreadsheet',action:()=>navigateTo(0)},
      {label:'마지막 페이지',hidden:family==='spreadsheet',action:()=>navigateTo(navigationState().count-1)},
      {label:'시트 목록',hidden:family!=='spreadsheet',action:()=>openSheet('시트 목록')},
      {label:'슬라이드 목록',hidden:map().getDocType()!=='presentation',action:()=>openSheet('슬라이드 목록')},
      {separator:true},
      {heading:'확대 · 화면'},
      {label:'확대 '+(navigationState()?.zoomPercent??'—')+'%',action:()=>{releaseViewportPin();window.app.activeDocument.activeLayout.applyZoom(map().getZoom()+1);}},
      {label:'축소',action:()=>{releaseViewportPin();window.app.activeDocument.activeLayout.applyZoom(Math.max(0,map().getZoom()-1));}},
      {label:'화면 너비에 맞춤',hidden:family==='spreadsheet'||typeof map()._docLayer?._fitWidthZoom!=='function',action:fitWidth},
      {label:map().uiManager?.isRulerVisible?.()?'눈금자 숨기기':'눈금자 표시',hidden:family!=='text',action:()=>{map().uiManager.toggleRuler();refreshLayout();}},
      {separator:true},
      {heading:'편집 · 변환'},
      {label:editable()?'읽기 모드로 전환':'편집하기',hidden:Boolean(bridge()?.isStudioConversionOnly?.())||!policy.modeSupported||new URLSearchParams(location.search).get('permission')!=='edit',disabled:modeTransition||!initialViewportRestored,action:()=>editable()?map().setPermission('readonly'):requestEditing()},
      {label:groupOpen?'도구 접기':'도구 펼치기',hidden:!editable(),action:()=>groupOpen?closeSheet():openSheet(activeTab)},
      {label:'PDF로 변환',disabled:modeTransition,action:async()=>{
        try{if(conversionComposing)throw Error('한글 조합 입력을 마친 뒤 변환하세요.');flushSettings();
          if(editable()&&map().getDocType()==='spreadsheet'&&app.file?.textCursor?.visible){
            app.dispatcher?.dispatch('acceptformula');const deadline=Date.now()+3000;
            while(app.file?.textCursor?.visible&&Date.now()<deadline)await new Promise(r=>setTimeout(r,40));
            if(app.file?.textCursor?.visible)throw Error('셀 입력을 완료한 뒤 다시 변환하세요.');
          }
          window.postMobileMessage('DOCUMENT_STUDIO_CONVERT_PDF');
        }catch(error){UI.toast(error.message,true);}
      }},
      {separator:true},
      {label:'작업 화면으로 돌아가기',action:()=>{void saveAndClose(false);}}
    ]);
    const family=map().getDocType();
    if(family==='text'&&map().uiManager?.isRulerVisible?.())map().uiManager.hideRuler();
    for(const element of [bar,bottom,navigationBar]){
      if(window.L?.DomEvent?.disableClickPropagation)L.DomEvent.disableClickPropagation(element);
      else for(const name of ['mousedown','touchstart','pointerdown','dblclick','contextmenu'])element.addEventListener(name,event=>event.stopPropagation());
    }
    policy.modeSupported=installModeGate();installPresentationFit();installPresentationPinchAnchor();installReaderDoubleTap();
    map().on('commandstatechanged',event=>{if(event.commandName==='.uno:ModifiedStatus'&&String(event.state)==='true'&&policy.wasAuthorized)policy.changed=true;update();});
    app.events.on('contextchange',event=>{contextName=String(event.detail?.context||event.context||'');update();});
    app.events.on('updatepermission',()=>{update();refreshLayout();if(modeTransition)restore(transitionViewport,undefined,transitionGeneration);});
    const zoomPill=document.createElement('div');zoomPill.id='studio-office-zoom-pill';document.body.append(zoomPill);
    let zoomPillTimer=0,zoomPillHide=0,lastZoomPct=-1;
    const showOfficeZoomPill=()=>{
      if(!initialViewportRestored)return;
      const pct=navigationState()?.zoomPercent;if(pct===null||pct===undefined||pct===lastZoomPct)return;
      lastZoomPct=pct;zoomPill.textContent=pct+'%';
      clearTimeout(zoomPillTimer);clearTimeout(zoomPillHide);
      zoomPill.style.display='block';zoomPill.style.opacity='1';
      zoomPillTimer=setTimeout(()=>{zoomPill.style.opacity='0';zoomPillHide=setTimeout(()=>{zoomPill.style.display='none';},160);},800);
    };
    map().on('moveend zoomend updateparts pagenumberchanged updatestatepagenumber',event=>{rememberViewport();update();if(event?.type==='zoomend')showOfficeZoomPill();});
    for(const name of ['pointerup','input','keyup','compositionend'])document.addEventListener(name,()=>{if(editable())update();},{passive:true});
    try{const saved=JSON.parse(bridge()?.getStudioViewState?.()||'{}');restore(saved,()=>{if(validViewport(saved))holdViewport(snapshot());initialViewportRestored=true;if(family==='presentation'){if(!validViewport(saved))fitPresentation();else slideFitZoom=presentationFitTarget();}update();persistViewport();if(bridge()?.isStudioConversionOnly?.())setTimeout(()=>window.postMobileMessage('DOCUMENT_STUDIO_CONVERT_PDF'),300);});}catch(ignore){initialViewportRestored=true;}
    render();policy.ready=true;return true;
  }
  const timer=setInterval(() => {
    try {
    if(window.app && app.LOUtil) app.LOUtil.isAIAssistantAvailable=()=>false;
    if(map() && map().wopi) {map().wopi.DisableAISettings=true;map().isAIConfigured=false;}
    if(map() && map()._docLoaded) {
      if(!bar) mount();
      // Only an explicit host EDIT launch may enter editing without a toolbar tap.
      if(bar && initialViewportRestored && !policy.initialIntentHandled) {
        policy.initialIntentHandled=true;
        if(policy.modeSupported && new URLSearchParams(location.search).get('studioopen')==='EDIT') requestEditing();
      }
    }
    if(policy.ready) {
      clearInterval(timer);
      // A cheap coordinate sampler covers layout scrolls that emit no map event.
      // It never rebuilds tools, and runs only while this document is visible.
      viewSampler=setInterval(()=>{if(document.visibilityState==='visible'){persistViewport();updateNavigation();if(editable())update();}},1000);
    }
    } catch(error) {
      // Keep bounded local diagnostics when an upstream UI API prevents mounting.
      // No document text is read, serialized or sent to a logging service.
      bridge()?.saveStudioViewState?.(JSON.stringify({
        error:'host-policy-update',name:String(error.name),message:String(error.message).slice(0,300),
        ready:policy.ready,family:map()?.getDocType?.()
      }));
    }
    if(++attempts>=300 && !policy.ready) clearInterval(timer);
  },200);
  window.addEventListener('pagehide',()=>{++rotationGeneration;persistViewport();clearInterval(timer);clearInterval(viewSampler);cancelAnimationFrame(updateFrame);clearTimeout(persistTimer);},{once:true});
})();
