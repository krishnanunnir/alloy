import type { JsxPreset } from './jsx-presets.ts';

// Inline the drawing helpers used by each design so every remix stands alone in Studio.
const helpers = {
  box: 'const box=(x,y,w,h)=>({position:"absolute",left:x+"px",top:y+"px",width:w+"px",height:h+"px"});',
  label: `function label(value,x,y,w,h,size,color,style="",touch=""){
  return <div className={"absolute text-["+size+"px] leading-["+h+"px] "+style} style={{...box(x,y,w,h),color}} fit touch={touch}>{value}</div>;
}`,
  panel: `function panel(x,y,w,h,background,r=80,shadow="none"){
  return <div style={{...box(x,y,w,h),background,borderRadius:r+"px",boxShadow:shadow}}/>;
}`,
  draw: `function draw(paths,vis=""){
  return <svg className="absolute inset-0" viewBox="0 0 336 168" vis={vis}>
    {paths.map(([fill,d,stroke="none",width=1])=><path d={d} fill={fill} stroke={stroke} strokeWidth={width} strokeLinecap="round" strokeLinejoin="round"/>)}
  </svg>;
}`,
  repeat: 'const repeat=(n,fn)=>Array.from({length:n},(_,i)=>fn(i)).join(" ");',
  tap: 'const tap=(name,action,x,y,w,h)=><div className="absolute" name={name} touch={action} style={box(x,y,w,h)}/>;',
};
function design(id:string,name:string,desc:string,background:string,body:string):JsxPreset {
  const lib=Object.entries(helpers).filter(([key])=>key==='box'||body.includes(key+'(')).map(([,v])=>v).join('\n');
  return {id,name,desc,w:336,h:168,css:'',mode:'jsx',jsx:`${lib}

export default function Main(){
  return <Widget className="relative overflow-hidden rounded-[28px]" style={{background:"${background}"}}>
    ${body.trim()}
  </Widget>;
}`};
}

export const DAILY_PRESETS:JsxPreset[] = [
  design('pop_stride','Bold Pop · Stride','Steps today and progress toward your health goal.','#C7F632',`
    {panel(178,10,148,148,"#254CFF")}
    <Progress kind="ring" value="$hc(pct)$" thickness={9} track="#1536AB" fill="#FFFFFF" style={box(183,15,138,138)}/>
    {draw([
      ["#FFF6DE","M202 95L221 60L239 70L250 51L270 80L295 94Q304 100 298 110L201 110Z"],
      ["#FF5B29","M214 74L229 83L247 73L240 92L213 99L203 93ZM249 53L269 80L263 87L243 63Z"],
      ["#141823","M201 105H299V112H201Z"],
      ["none","M247 72L257 65M252 80L263 73M259 87L269 81M222 52L212 42M230 49L229 38M214 58L201 55","#FFFFFF",3]
    ])}
    {label("STEPS TODAY",21,17,151,24,15,"#182102","font-bold")}
    {label("$hc(steps)$",17,40,157,70,59,"#101600","font-bold")}
    {label("of $hc(goal)$ steps",21,115,151,26,17,"#253501","font-bold")}`),
  design('matrix_charge','Dot Matrix · Charge','A 50-light battery gauge and live charging status.','#19191B',`
    {label("POWER",21,12,120,26,14,"#E0DFE3","font-mono tracking-[2px]")}
    {label('$if(bi(charging)=1,"CHARGING","ON BATTERY")$',166,12,147,26,13,"#FD5749","text-right font-mono")}
    {Array.from({length:50},(_,i)=><div className="absolute size-[9px] rounded-full bg-[#39393D]" style={box(22+Math.floor(i/5)*15,52+(4-i%5)*17,9,9)}
      bgExpr={f("if(bi(level)>="+(2*i+1)+", '#FF493F', '#39393D')")}/>)}
    {label("$bi(level)$",176,45,112,87,73,"#FAF9F5","font-mono text-right font-bold")}
    {label("%",290,74,30,48,30,"#FAF9F5","font-mono")}
    {panel(22,144,292,2,"#39393D")}`),
  design('neon_drive','Neon · Night Drive','A synthwave player. Tap previous, play or pause, and next.','linear-gradient(135deg,#341640,#161532,#0F203C)',`
    {panel(15,17,122,134,"linear-gradient(180deg,#321E68,#C046A9,#FF837E)",15)}
    {panel(45,35,62,62,"linear-gradient(180deg,#FFEB82,#FF5381)",31,"0 0 14px #FF5A9C")}
    {draw([
      ["none",repeat(5,i=>"M44 "+(64+6*i)+"H108"),"#B04394",2],
      ["#211542","M15 104L15 76L30 63L51 87L59 81L74 98L105 69L116 78L137 58V137Q137 151 123 151H29Q15 151 15 137Z"],
      ["none",repeat(11,i=>"M"+(55+4*i)+" 99L"+(18+11.5*i)+" 143")+"M16 99H136M16 103H136M16 110H136M16 120H136M16 134H136","#FF55C8",1],
      ["none","M27 39h4M29 37v4M110 28h4M112 26v4M117 53h3M36 51h2","#FFFAF6",1.4]
    ])}
    {label("$mi(title)$",153,16,164,32,21,"#FFF8FC","font-bold")}
    {label("$mi(artist)$",154,48,163,23,15,"#EAB7EA")}
    <Progress kind="linear" value="$mi(percent)$" thickness={4} fill="#FF7CDE" track="#604467" style={box(155,81,161,4)}/>
    {panel(213,97,46,46,"#FFB2ED",23,"0 0 12px #B93094")}
    {draw([["#FFF2FF","M168 113H171V129H168ZM185 113L172 121L185 129ZM287 113L300 121L287 129ZM301 113H304V129H301Z"]])}
    {draw([["#2C1643","M230 111L246 120L230 130Z"]],f('if(mi(state)="PLAYING",0,1)'))}
    {draw([["#2C1643","M229 112H234V129H229ZM238 112H243V129H238Z"]],f('if(mi(state)="PLAYING",1,0)'))}
    {tap("Previous","media:prev",149,95,55,59)}{tap("Play or pause","media:toggle",204,95,62,59)}{tap("Next","media:next",266,95,59,59)}`),
  design('paper_bulletin','Paper · The Daily','The next calendar entry in a newspaper layout. Tap to open Calendar.','#F5F0E4',`
    <div className="absolute inset-0" texture="grain" textureAlpha={0.075}/>
    {label("The Daily Bulletin",15,7,306,44,33,"#231E1A","font-serif font-bold text-center")}
    {draw([["none","M18 52H318M18 77H318","#27211D",1.7],["none","M18 55H318M18 80H318","#27211D",0.6]])}
    {label('$df(yyyy)$',19,56,66,20,10,"#2F2922","font-mono")}
    {label('$upper(df("EEEE, d MMMM"))$',76,56,184,20,11,"#2F2922","font-mono font-bold text-center")}
    {label("FREE",263,56,54,20,10,"#2F2922","font-mono text-right")}
    {label('$if(ci(title,0)="","Nothing scheduled",ci(title,0))$',20,86,296,40,25,"#211B18","font-serif text-center font-bold")}
    {label('$if(ci(title,0)="","Open calendar","Next up  /  "+ci(start,0))$',20,127,296,24,15,"#AF3323","font-serif italic text-center")}
    {tap("Calendar","open_calendar",0,0,336,168)}`),
  design('retro_deck','Retro · Pocket Volume','A handheld volume controller. Use the minus and plus buttons to adjust media volume.','linear-gradient(145deg,#FFF3CE,#D5C29B)',`
    {panel(15,16,185,134,"#24252A",17,"0 4px 2px #AD9E81")}
    {panel(27,28,161,107,"linear-gradient(145deg,#9DA950,#CBDC71)",7)}
    {label("♫  VOLUME",38,34,130,21,14,"#263319","font-mono font-bold")}
    {label("$si(vol)$%",37,53,140,49,43,"#223010","font-mono font-bold")}
    {Array.from({length:14},(_,i)=><div className="absolute bg-[#A8BC55]" style={box(39+10*i,108,7,14)}
      bgExpr={f("if(si(vol)>"+Math.floor(i*100/14)+", '#273314', '#98A84B')")}/>)}
    {draw([["none",repeat(6,i=>"M"+(238+i*10)+" 25l6 13"),"#9B8B70",4]])}
    {[0,1].map(i=><div className="absolute" style={box(211+54*i,80-23*i,50,54)}>
      {panel(0,0,50,50,"#B19E7F")}
      {panel(4,2,42,42,"linear-gradient(145deg,#FF6646,#C52D21)",21,"0 4px 1px #83251B")}
      {label(i?"+":"−",4,0,42,43,27,"#FFF1D5","text-center font-bold")}
      {tap(i?"Louder":"Quieter",i?"volume_step:up":"volume_step:down",0,0,50,54)}
    </div>)}`),
  design('terminal_usage','Terminal · Screen Report','Screen time, pickups and your two most used apps from Android usage access.','linear-gradient(135deg,#212624,#101513)',`
    {["#FF7566","#FFC75E","#61DA8C"].map((c,i)=>panel(18+i*16,16,10,10,c))}
    {label("usage  —  today",93,9,150,24,12,"#BAC5B9","font-mono text-center")}
    {panel(16,35,304,1,"#434A45")}
    {label("$ut(total)$",18,45,176,44,33,"#ADF39C","font-mono font-bold")}
    {label("$ut(pickups)$ pickups",194,54,122,30,14,"#FFCD77","font-mono text-right")}
    {[0,1].map(i=><div style={box(19,94+i*28,300,26)}>
      {label(">",0,0,17,24,15,"#7CE59F","font-mono")}
      {label("$ut(app,"+i+")$",20,0,150,24,14,"#F4F2DA","font-mono")}
      <Progress kind="linear" value={f("ut(app_pct,"+i+")")} thickness={6} track="#36453D" fill={i?"#F6BD72":"#88DEA8"} style={box(169,10,64,6)}/>
      {label("$ut(app_time,"+i+")$",235,0,63,24,12,"#DFE5D8","text-right font-mono")}
    </div>)}`),
  design('clay_sip','Clay · Sip','Count glasses toward eight. Tap + to log one and Reset to start a new day.','linear-gradient(145deg,#EDF9FF,#B2CEE9)',`
    {panel(13,12,130,142,"linear-gradient(145deg,#C5D9F3,#F2FDFF)",42,"0 5px 8px #849FBB")}
    {draw([
      ["#92C4EE","M76 27C62 53 37 73 37 96A41 41 0 0 0 119 96C119 73 93 52 76 27Z"],
      ["#4F9DE5","M39 84Q62 74 79 84T117 84C131 153 24 153 39 84Z"],
      ["#367EC4","M42 112Q59 134 81 130Q103 129 115 111Q106 137 78 137Q52 137 42 112Z"],
      ["none","M51 86Q53 75 65 61","#E6F8FF",6],
      ["none","M67 104Q78 115 89 104","#1F4F82",3]
    ])}
    {[63,93].map(x=>panel(x,88,5,7,"#183C67"))}
    {label("Water",163,16,108,28,20,"#315172","font-bold")}
    {label("$st(counter,sip)$ / 8",161,43,153,51,43,"#1A3657","font-bold")}
    {panel(164,104,81,43,"linear-gradient(180deg,#F6FCFF,#D9EAFE)",22,"0 4px 5px #87A6C5")}
    {panel(260,94,53,53,"linear-gradient(160deg,#699EFF,#2461C8)",27,"0 5px 6px #738EB6")}
    {label("Reset",164,103,81,45,15,"#254A78","font-bold text-center","counter_reset:sip")}
    {label("+",260,92,53,55,34,"#FFFFFF","font-bold text-center","counter_step:sip:1|haptic")}`),
  design('pop_lamp','Bold Pop · Torch','Tap anywhere to turn the flashlight on or off.','#FFDB14',`
    {panel(14,14,140,140,"#FF5834")}
    {draw([["#FFF4BF","M43 168L67 87L103 87L128 168Z"]],f("if(si(torch)=1,1,0)"))}
    {draw([
      ["#282324","M63 68H106V85H63ZM81 32H88V62H81Z"],
      ["#263EF5","M51 72Q53 49 84 49Q113 49 117 72L130 89H38Z"],
      ["#151920","M38 85H130V91H38Z"],
      ["none","M49 53L42 46M116 52L125 43M84 25V18","#FFF8D0",4]
    ])}
    {label("Flashlight",166,26,151,38,28,"#11100B","font-bold")}
    {panel(169,80,137,62,"#171711")}
    {label('$if(si(torch)=1,"ON","OFF")$',183,90,58,42,21,"#FFFFFF","text-center font-bold")}
    <div className="absolute rounded-full bg-[#FFFFFF]" style={box(249,87,48,48)} bgExpr={f("if(si(torch)=1,'#C7F632','#FFFFFF')")}/>
    {tap("Toggle flashlight","toggle_flashlight|haptic",0,0,336,168)}`),
  design('mint_three','Material · Top Three','Set three tasks in My widgets. Tap each row to mark it done or undo it.','#E2F2E8',`
    {["Water plants","Take a walk","Read a chapter"].map((task,i)=><div key={i}>
      <Global name={"task"+i} type="text" label={"Task "+(i+1)} value={task}/>
      <Global name={"done"+i} type="switch" label={"Done "+(i+1)} value="false"/>
    </div>)}
    {panel(10,10,108,148,"#BCE4CE",54)}
    {label("TOP 3",18,35,92,22,14,"#226047","text-center font-bold")}
    {label('$if(gv(done0)="true",1,0)+if(gv(done1)="true",1,0)+if(gv(done2)="true",1,0)$/3',15,56,98,56,40,"#103D2B","text-center font-bold")}
    {label("done",18,107,92,22,14,"#226047","text-center")}
    {[0,1,2].map(i=><div style={box(128,10+i*50,198,48)}>
      {panel(0,2,198,44,"#FAFFF9",22)}
      <div className="absolute rounded-full bg-[#DCEFE0]" style={box(10,11,26,26)} bgExpr={f('if(gv(done'+i+')="true","#166744","#DCEFE0")')}/>
      <svg className="absolute left-[10px] top-[11px] size-[26px]" viewBox="0 0 26 26" vis={f('if(gv(done'+i+')="true",1,0)')}>
        <path d="M6 13L11 18L20 8" fill="none" stroke="#FFFFFF" strokeWidth="2.5"/>
      </svg>
      {label("$gv(task"+i+")$",44,4,143,40,15,"#153F2C","font-bold")}
      {tap("Task "+(i+1),"toggle_global:done"+i+"|haptic",0,0,198,48)}
    </div>)}`),
  design('coast_breeze','Woodblock · Sea Breeze','Wind speed and relative humidity over a layered seascape.','linear-gradient(180deg,#F4C896,#FFE8C7)',`
    {panel(229,17,72,72,"#EE6242")}
    {draw([
      ["#91B8B4","M0 116L68 99L110 110L189 90L245 109L336 72V168H0Z"],
      ["#347D89","M0 123Q72 117 104 126T194 119Q262 90 336 108V168H0Z"],
      ["#FDF4DB","M176 114Q221 67 224 27L224 106ZM230 48L256 102L230 103Z"],
      ["#153D55","M224 28H227V117H224ZM177 117L266 107L251 124H197Z"],
      ["#17596B","M0 130Q40 118 103 136T206 132T336 119V168H0Z"],
      ["#12374B","M0 151Q44 130 107 150T220 149T336 133V168H0Z"],
      ["none","M28 141q22 -6 42 0M91 154l30 6M154 139q25 0 43 -6M254 143l31 -8M296 151l22 -4","#9ACCC2",2],
      ["none","M147 37q7 -3 12 4q3 -9 12 -9M176 21q6 -2 9 3q3 -6 9 -6","#173D4C",2]
    ])}
    {label("WIND  /  km/h",20,12,129,22,14,"#12374B","font-bold tracking-[2px]")}
    {label("$wi(wind)$",17,33,144,53,47,"#12374B","font-serif")}
    {label("Humidity  $wi(hum)$%",20,84,146,24,15,"#12374B","font-bold")}`),
];
