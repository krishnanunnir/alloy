import type { JsxPreset } from './jsx-presets.ts';

// Inline these helpers in the Studio source so a remix is self-contained.
const digits = `
const values = ["floor(df(H)/10)", "df(H)%10", "floor(df(m)/10)", "df(m)%10"];
const visible = (place,n) => f("if("+values[place]+"="+n+",1,0)");
const count = [3,10,6,10];
`;

export const STYLE_PRESETS: JsxPreset[] = [
  {
    id: 'pop_stamp', name: 'Bold Pop · Stamp', w: 336, h: 168, mode: 'jsx', css: '',
    desc: 'A chunky clock with a tangerine date stamp. Tap the stamp for Calendar or the time for alarms.',
    jsx: `${digits}
// Custom heavy numerals, drawn on a 46 × 70 grid.
const shapes = [
  "M23 0C54 0 54 70 23 70C-8 70 -8 0 23 0ZM23 17C14 17 14 53 23 53C32 53 32 17 23 17Z",
  "M3 10L21 1H36V69H16V22L3 27Z",
  "M1 23Q2 0 24 0C49 0 54 26 34 43L22 53H46V69H1V55L25 29C35 16 20 10 18 24Z",
  "M1 19Q5 0 24 0C44 0 51 21 37 33C55 46 45 70 23 70Q4 70 0 51L17 47C19 58 33 53 27 44Q25 41 15 42V28C37 29 25 6 18 23Z",
  "M0 40L21 1H41V40H46V55H41V69H23V55H0ZM14 40H24V21Z",
  "M4 1H44V17H19L18 26C49 17 59 68 24 70Q5 70 0 52L17 47C22 62 37 46 25 40Q19 38 14 42L1 38Z",
  "M19 1H40L23 25C53 21 55 70 23 70C3 70 -6 51 4 30ZM23 39C14 39 14 55 23 55C32 55 32 39 23 39Z",
  "M0 1H46V15L21 69H1L26 18H0Z",
  "M23 0C44 0 50 21 38 33C54 45 46 70 23 70C0 70 -8 45 8 33C-4 21 2 0 23 0ZM23 14C16 14 16 27 23 27C30 27 30 14 23 14ZM23 41C14 41 14 56 23 56C32 56 32 41 23 41Z",
  "M27 69H6L23 45C-7 49 -9 0 23 0C43 0 52 19 42 40ZM23 31C32 31 32 15 23 15C14 15 14 31 23 31Z"
];
const stamp = Array.from({length:120},(_,i)=>{
  const a=i*Math.PI/60, r=34+1.9*Math.cos(10*a);
  return (i?"L":"M")+(283+r*Math.cos(a)).toFixed(1)+" "+(68+r*Math.sin(a)).toFixed(1);
}).join("")+"Z";
export default function Stamp(){
  return <Widget className="relative overflow-hidden rounded-[32px] bg-[#FFDA0C]" touch="open_clock">
    {[17,68,142,193].map((x,i)=>shapes.slice(0,count[i]).map((d,n)=>
      <svg className="absolute top-[36px] w-[46px] h-[70px]" style={{left:x+"px"}} viewBox="0 0 46 70" vis={visible(i,n)}>
        <path d={d} fill="#100F0B"/>
      </svg>))}
    {[54,82].map(y=><div className="absolute left-[119px] size-[17px] rounded-full bg-[#100F0B]" style={{top:y+"px"}}/>)}
    <svg className="absolute inset-0" viewBox="0 0 336 168"><path d={stamp} fill="#FF5020"/></svg>
    <div className="absolute left-[248px] top-[33px] size-[70px] text-center font-bold text-white" rot="-12" touch="open_calendar">
      <div className="absolute left-[9px] top-[14px] w-[52px] h-[18px] text-[14px]" fit>{f("upper(df(EEE))")}</div>
      <div className="absolute left-[8px] top-[29px] w-[54px] h-[30px] text-[24px]">{f("df(d)")}</div>
    </div>
    <div className="absolute left-[22px] top-[125px] w-[291px] h-[26px] text-[17px] font-bold text-[#392B00]" fit touch="open_calendar">{f('df("EEEE, d MMMM")')}</div>
  </Widget>;
}`,
  },
  {
    id: 'retro_valley', name: 'Retro · Cloud Valley', w: 336, h: 168, mode: 'jsx', css: '',
    desc: 'Local weather and time in a pixel landscape. The sky changes from daylight to sunset and moonlight.',
    jsx: `const dusk = f("if(df(H)>=17 & df(H)<20,1,0)");
const night = f("if(df(H)>=20 | df(H)<6,1,0)");
// Pixel sprites share a four-unit grid. Batch each ink into a single native path.
function sprite(x,y,rows,inks,scale=4){
  return inks.map((fill,index)=>{
    let d="";
    rows.forEach((row,j)=>{
      for(const run of row.matchAll(new RegExp(index+"+","g"))){
        const width=run[0].length*scale;
        d+="M"+(x+run.index*scale)+" "+(y+j*scale)+"h"+width+"v"+scale+"h-"+width+"Z";
      }
    });
    return <path d={d} fill={fill}/>;
  });
}
const cloud=[".....00000....","...00000000...","..00000000000.","00000000000000",".111111111111."];
const tree=["...00...","..0100..",".011100.","01111100","01111000",".000000.","...22...","...22..."];
const disc=["..0000..",".000000.","00000000","00000000","00000000","00000000",".000000.","..0000.."];
export default function Valley(){
  return <Widget className="relative overflow-hidden rounded-[26px] bg-[#51A7F9]">
    <div className="absolute inset-0" style={{background:"linear-gradient(180deg,#4898F5,#A7ECFF)"}}/>
    <div className="absolute inset-0" vis={dusk} style={{background:"linear-gradient(180deg,#9874BF,#FF9981,#FFDA79)"}}/>
    <div className="absolute inset-0" vis={night} style={{background:"linear-gradient(180deg,#25316D,#706EC5,#F5A58C)"}}/>
    <svg className="absolute inset-0" viewBox="0 0 336 168">
      {sprite(256,16,disc,["#FFDA31"],5)}
    </svg>
    <svg className="absolute inset-0" viewBox="0 0 336 168" vis={night}>
      {sprite(256,16,disc,["#FFF9C7"],5)}
      <path fill="#FFFBCB" d={Array.from({length:25},(_,i)=>"M"+(152+(i*73)%176)+" "+(6+(i*23)%70)+"h2v2h-2Z").join("")}/>
    </svg>
    <svg className="absolute inset-0" viewBox="0 0 336 168">
      {sprite(166,22,cloud,["#FFFDEE","#D9E4F3"],3)}
      {sprite(226,48,cloud,["#FFFDEE","#D9E4F3"])}
      {sprite(300,29,cloud,["#FFFDEE","#D9E4F3"],3)}
      <path fill="#6792AC" d="M0 112H140V100H164V92H180V84H192V76H204V68H220V76H232V84H244V92H272V104H336V148H0Z"/>
      <path fill="#FFF9EC" d="M180 92V84H192V76H204V68H220V76H232V84H244V92H228V88H216V80H208V88H196V92Z"/>
      <path fill="#398971" d="M0 116H152V108H168V100H188V108H208V116H244V104H260V96H284V88H308V80H336V146H0Z"/>
      <path fill="#78CC58" d="M0 120H336V136H0Z"/>
      <path fill="#217139" d="M0 136H336V168H0Z"/>
      <path fill="#18522C" d="M0 144H336V168H0Z"/>
      {sprite(155,90,tree,["#134F3A","#30A455","#563929"],5)}
      {sprite(197,106,tree,["#174C39","#30954D","#563929"],3)}
      {sprite(279,82,tree,["#12492F","#239647","#513826"],6)}
      <path fill="#F6E965" d="M242 126h4v4h-4ZM259 122h4v4h-4ZM268 130h4v4h-4ZM318 126h4v4h-4Z"/>
    </svg>
    <div className="absolute left-[15px] top-[15px] w-[132px] h-[138px] rounded-[12px] bg-[rgba(15,42,61,0.75)] font-mono text-white">
      <div className="absolute left-[12px] top-[10px] w-[108px] h-[16px] text-[12px] font-bold" fit>{f("upper(li(city))")}</div>
      <div className="absolute left-[10px] top-[25px] w-[110px] h-[53px] text-[46px] font-bold" fit>{f("wi(temp)")}°</div>
      <div className="absolute left-[12px] top-[79px] w-[106px] h-[18px] text-[13px]" fit>{f("upper(wi(cond))")}</div>
      <div className="absolute left-[12px] top-[101px] w-[108px] h-[28px] text-[20px] font-bold text-[#FFE95E]" touch="open_clock" fit>{f('df("hh:mm a")')}</div>
    </div>
  </Widget>;
}`,
  },
  {
    id: 'matrix_signal', name: 'Dot Matrix · Signal', w: 336, h: 168, mode: 'jsx', css: '',
    desc: 'A white LED clock with a red status light, date and battery readout. Tap the date for Calendar.',
    jsx: `${digits}
// Group LEDs by the set of digits that light them. No bitmap font required.
const glyphs = [
  "01110/10001/10001/10001/10001/10001/01110",
  "00100/01100/00100/00100/00100/00100/01110",
  "01110/10001/00001/00010/00100/01000/11111",
  "11110/00001/00001/01110/00001/00001/11110",
  "00010/00110/01010/10010/11111/00010/00010",
  "11111/10000/10000/11110/00001/00001/11110",
  "01110/10000/10000/11110/10001/10001/01110",
  "11111/00001/00010/00100/01000/01000/01000",
  "01110/10001/10001/01110/10001/10001/01110",
  "01110/10001/10001/01111/00001/00001/01110",
].map(s=>s.replaceAll("/",""));
function dot(x,y,r){
  return "M"+(x-r)+" "+y+"a"+r+" "+r+" 0 1 0 "+(2*r)+" 0a"+r+" "+r+" 0 1 0 "+(-2*r)+" 0Z";
}
function digit(x,place){
  const groups={};
  let off="";
  for(let i=0;i<35;i++){
    const d=dot(x+i%5*11,28+Math.floor(i/5)*11,4.3);
    off+=d;
    const match=glyphs.slice(0,count[place]).map((g,n)=>g[i]==="1"?values[place]+"="+n:"").filter(Boolean).join(" | ");
    if(match) groups[match]=(groups[match]||"")+d;
  }
  return <>
    <svg className="absolute inset-0" viewBox="0 0 336 168"><path d={off} fill="#303033"/></svg>
    {Object.entries(groups).map(([match,d])=>
      <svg className="absolute inset-0" viewBox="0 0 336 168" vis={f("if("+match+",1,0)")}><path d={d} fill="#F9F8F3"/></svg>)}
  </>;
}
export default function Signal(){
  return <Widget className="relative overflow-hidden rounded-[28px] bg-[#171719]" touch="open_clock">
    {[31,97,195,261].map(digit)}
    <svg className="absolute inset-0" viewBox="0 0 336 168">
      <path d={dot(168,48,4.3)+dot(168,74,4.3)} fill="#FF423B"/>
      <path d="M24 115H312" stroke="#404042" strokeWidth="1.2" fill="none"/>
    </svg>
    <div className="absolute left-[25px] top-[121px] w-[191px] h-[35px] font-mono text-[16px] tracking-[1px] text-[#D2D1CC]" fit touch="open_calendar">{f('upper(df("EEE dd MMM"))')}</div>
    <div className="absolute left-[243px] top-[121px] w-[68px] h-[35px] font-mono text-[16px] text-right text-[#D2D1CC]">{f("bi(level)")} %</div>
    <div className="absolute left-[238px] top-[134px] size-[8px] rounded-full bg-[#FF423B]"/>
  </Widget>;
}`,
  },
  {
    id: 'mission_control', name: 'Mission Control · 1965', w: 360, h: 760, kind: 'widget', mode: 'jsx', css: '',
    desc: 'A riveted 1960s console for the whole home screen: CRT clock, weather and battery gauges, a media deck and eight app switches.',
    jsx: `// Mission Control · 1965: a riveted console with a green CRT clock, two needle gauges,
// a media deck and eight toggle-switch app launchers. Geometry is built here at compile time.
const W = 360, H = 760;
const r2 = (v) => Math.round(v * 100) / 100;
const px = (v) => v + 'px';
const box = (x, y, w, h) => ({ left: px(x), top: px(y), width: px(w), height: px(h) });
// Eight launcher cells; each label and package is a Quick Global.
const APPS = [
  ['BROWSER', 'com.android.chrome'], ['YOUTUBE', 'com.google.android.youtube'],
  ['MAPS', 'com.google.android.apps.maps'], ['GMAIL', 'com.google.android.gm'],
  ['PHOTOS', 'com.google.android.apps.photos'], ['CALENDAR', 'com.google.android.calendar'],
  ['PLAY STORE', 'com.android.vending'], ['SETTINGS', 'com.android.settings'],
];
const CELL_W = 74, CELL_H = 71;
const cellX = (i) => 20 + (i % 4) * (CELL_W + 8);
const cellY = (i) => 562 + Math.floor(i / 4) * (CELL_H + 8);
const LABEL = '#C4C2B6', EMBOSS = '0 1px 1px #000';
const seq = (n, fn) => Array.from({length:n}, (_, i) => fn(i));
const stops = colors => colors.split(' ').map((color,i,a) =>
  <stop offset={i/(a.length-1)} stopColor={'#'+color}/>);
const metal = '181b19 74746a e5e0c8 8e8b7d 34352f 676961 dddbc8 fffff6 524e43';
const linear = (id, colors, x=1, y=1) =>
  <linearGradient id={id} x2={x} y2={y}>{stops(colors)}</linearGradient>;
const radial = (id, colors, cx, cy, r) =>
  <radialGradient id={id} cx={cx} cy={cy} r={r}>{stops(colors)}</radialGradient>;
const use = (id,x,y,angle=0,scale=1) =>
  <use href={'#'+id} transform={'translate('+x+' '+y+') rotate('+angle+') scale('+scale+')'}/>;
const screw = (x,y,s=1) => use('bolt',x,y,(x*17+y*13)%29-14,s);
const boxArt = (x,y,width,height,rx,fill,stroke='none',strokeWidth=1) =>
  <rect {...{x,y,width,height,rx,fill,stroke,strokeWidth}}/>;
const disc = (r,fill,stroke='none',strokeWidth=1) => <circle {...{r,fill,stroke,strokeWidth}}/>;
const chrome = 'url(#chrome)', rim = 'url(#rim)', steel = 'url(#steel)', lip = 'url(#lip)';
const shadow = 'url(#shade)';
const stamp = (label,x,y,size,width,color='#dad6bd') =>
  <text {...{x,y}} fontFamily="Arial Narrow, Arial" fontWeight="600" fontSize={size} textAnchor="middle"
    textLength={width} lengthAdjust="spacingAndGlyphs" fill={color} stroke="#060706" strokeWidth=".22">{label}</text>;

// One fixed lighting direction across all the machined parts.
function Finishes({meters}) {
  return <defs>
    {linear('chrome',metal)}
    {linear('rim','fffcec 918f7e 353631 13140f 757465 cecbb5',.22,1)}
    {linear('steel','41413b 707064 504e44 939284 bfbba6 666659 47483f',1,.38)}
    {linear('lip','292821 050603 030403 56554b d6d0b8',.17,1)}
    {radial('dome','ffffff c7c5b5 69685f 24251e 767468',.72,.21,.86)}
    {meters && radial('dial','595941 323323 1b1c14 0d0e0b 020302',.4,.3,.71)}
    <filter id="shade" x="-60%" y="-60%" width="230%" height="240%">
      <feDropShadow dx="-2" dy="3" stdDeviation="2" flood-opacity=".92"/>
    </filter>
    <g id="bolt" filter={shadow}>
      {disc(9,'#0a0a08',lip)}
      {disc(8,'url(#dome)',rim,.7)}
      <path d="M-6 -3Q-2 -10 5 -5" fill="none" stroke="#fffde4" strokeWidth=".7"/>
      <path d="M-4 -3L4 5M4 -3L-4 5" stroke="#e5deca" strokeWidth="2.5"/>
      <path d="M-3.6 -3.6L3.6 3.6M3.6 -3.6L-3.6 3.6" stroke="#0a0905" strokeWidth="2"/>
    </g>
    <filter id="wear" color-interpolation-filters="sRGB">
      <feTurbulence type="fractalNoise" baseFrequency=".8" numOctaves="3" seed="13"/>
      <feColorMatrix type="saturate" values="0"/>
    </filter>
    <filter id="brush">
      <feTurbulence type="fractalNoise" baseFrequency=".015 .82" numOctaves="2"/>
      <feColorMatrix type="saturate" values="0"/>
    </filter>
    {meters && <clipPath id="faceplate"><rect x="-68" y="-68" width="136" height="136" rx="10"/></clipPath>}
    {!meters && <>
      {linear('paint','132125 29454e 1a343d 142a32 0d1a20 0a1115',.15,1)}
      {linear('bakelite','121515 303334 1f2222 2b2b29 181a19',.8,1)}
      {linear('shaft','0a0a08 565449 eee9d3 77766c 37372f 191911 615f50 dbd7be 24231e',1,0)}
      {radial('tube','185844 104636 093728 042117 010605',.51,.47,.68)}
      {radial('badge','4087ad 124765 082038 01070f',.4,.28,.7)}
      <filter id="soft"><feGaussianBlur stdDeviation="3"/></filter>
      <g id="key" filter={shadow}>
        {disc(15,'#090a09',chrome,1.4)}
        {disc(12.7,rim,'#050504',1.2)}
        {disc(11,'url(#steel)','#ede8d5',.6)}
        <path d="M-9 5Q-1 -2 10 -4A11 11 0 0 0 -9 5" fill="#ffefd5" opacity=".19"/>
      </g>
      <g id="toggle" filter={shadow}>
        {boxArt(-37,-37,74,71,5,'url(#bakelite)',steel,.85)}
        {boxArt(-35,-35,70,67,4,'none','#090b0a',.65)}
        <g filter={shadow}>
          {disc(20,'#171613',steel,1.4)}
          {disc(18,steel,chrome)}
          <path d="M-16 0L-8 -14H8L16 0L8 14H-8Z" fill={steel} stroke={rim} strokeWidth="1.5"/>
          {disc(12,'#15150f',lip,1.2)}
          {disc(10,'url(#shaft)',rim)}
          {disc(7,'#141411',chrome)}
        </g>
        <path d="M-6 0L-15 20Q-10 31 0 23L5 1Z" filter="url(#soft)" fill="black"/>
        <g transform="rotate(12)">
          <path d="M-4 0Q-4 -5 4 -2L6 19H-6Z" fill="url(#shaft)" stroke="#151510" strokeWidth=".6"/>
          <ellipse cy="19" rx="6.4" ry="5.6" fill="url(#dome)" stroke={chrome} strokeWidth="1.3"/>
          <ellipse cy="20" rx="4.6" ry="3.7" fill={steel} stroke={lip} strokeWidth=".7"/>
          <path d="M-5 15Q0 10 5 15M-3 1L-3.5 8" stroke="#fffde1" strokeWidth=".8" fill="none"/>
        </g>
      </g>
    </>}
  </defs>;
}

function Dial({cx,title,step,units}) {
  const divisions = step === 5 ? 8 : 10;
  const angle = i => (i*270/divisions-135)*Math.PI/180;
  const point = (i,r) => r2(r*Math.sin(angle(i)))+' '+r2(-r*Math.cos(angle(i)));
  return <g transform={'translate('+cx+' 390)'}>
    {stamp(title,0,-74,13,82)}
    <g filter={shadow}>
      {boxArt(-68,-68,136,136,10,steel,rim,1.3)}
      {disc(69,'#171713',lip,1.5)}
      {disc(67,steel,chrome,1.6)}
      {disc(62,'none','#302e25',.6)}
    </g>
    {/* Brush only the bezel. The glass sits above the metal. */}
    <g clipPath="url(#faceplate)">
      <rect x="-68" y="-68" width="136" height="136" filter="url(#wear)" opacity=".48" style={{mixBlendMode:'overlay'}}/>
      <rect x="-68" y="-68" width="136" height="136" filter="url(#brush)" opacity=".32" style={{mixBlendMode:'overlay'}}/>
    </g>
    {disc(60,'#14130f',lip,1.3)}
    {disc(55,'url(#dial)','#030402',3)}
    {[-57,57].map(x=>[-57,57].map(y=>screw(x,y,.94)))}
    <path d={seq(divisions*5+1,i=>'M'+point(i/5,49)+'L'+point(i/5,i%5?46:43)).join('')} stroke="#d6ceab" strokeWidth=".55"/>
    {seq(divisions+1,i=>stamp(i*step,37*Math.sin(angle(i)),2.5-37*Math.cos(angle(i)),7.5,i*step===100?12:i*step>=10?8:4))}
    {stamp(units[0],0,33,8,32,'#c1c49e')}
    {stamp(units[1],0,42,8,32,'#acb18d')}
    <path d="M-50 8Q-52 -44 0 -51Q25 -51 37 -35Q-9 -31 -50 8" fill="#fff" opacity=".09"/>
    <path d="M-44 -12Q-36 -38 4 -48M10 47Q39 39 48 11" fill="none" stroke="#fffde0" strokeWidth="1.4" opacity=".3"/>
    <path d="M-39 -11Q-19 -23 -9 -41M13 33Q28 13 46 7" stroke="#fff" opacity=".16"/>
  </g>;
}

function Hardware() {
  return <svg className="absolute inset-0" viewBox="0 0 360 760">
    <Finishes/>
    {boxArt(0,0,W,H,0,'url(#paint)')}
    {boxArt(-3,-4,366,768,25,'none',steel,17)}
    {boxArt(2,2,356,756,20,'none',lip,2)}
    <g filter={shadow}>
      {boxArt(99,10,162,29,3,steel,rim)}
      {boxArt(101,12,158,25,2,'#181b19bb',lip,.8)}
      {stamp('MISSION CONTROL',180,24,14,128)}
      {stamp('1965',180,35,10,28)}
      <path d="M116 31H160M200 31H244" stroke="#aba997"/>
      {boxArt(12,46,336,254,25,steel,rim,2)}
      {boxArt(16,49,328,248,22,'none','#fffde0',.55)}
      {boxArt(24,56,312,235,26,'#060906',lip,3)}
    </g>
    {boxArt(33,66,294,218,26,'url(#tube)')}
    <rect x="34" y="67" width="292" height="216" rx="26" fill="none" stroke="black" strokeWidth="10" filter="url(#soft)"/>
    <path d="M41 249Q38 191 44 115Q44 83 80 82L237 83Q116 142 41 249" fill="#ecfff3" opacity=".09"/>
    <path d="M282 268Q307 208 318 143L317 245Q317 270 282 268" fill="#d8ffe1" opacity=".06"/>
    <g filter="url(#soft)" opacity=".44">{stamp('MISSION TIME',180,92,12,82,'#a8ff88')}</g>
    {stamp('MISSION TIME',180,92,12,82,'#a8df9e')}
    <path d="M119 85H134M122 88H134M125 91H134M226 85H241M226 88H238M226 91H235" stroke="#9ac98a"/>
    <path d="M180 72l1 3h4l-3 2 1 3-3-2-3 2 1-3-3-2h4Z" fill="#99cd92"/>
    {[26,334].map(x=>[60,286].map(y=>screw(x,y,.69)))}
    <g filter={shadow}>
      {boxArt(22,466,316,86,8,'url(#bakelite)',steel,1.6)}
      {boxArt(25,469,310,80,6,'none',lip,.7)}
      {boxArt(94,474,172,38,5,'#0b100e',lip,1)}
      {[62,124,180,236,298].map(x=>use('key',x,531))}
    </g>
    {[31,329].map(x=>[475,543].map(y=>screw(x,y,.42)))}
    {[40,274].map(x=>seq(8,i=>boxArt(x,478+i*4.2,46,2.6,1,'#030405',lip,.8)))}
    {[556,713].map(y=>boxArt(0,y,360,4,0,rim))}
    {seq(8,i=>use('toggle',cellX(i)+37,cellY(i)+37))}
    {[70,211].map(x=>seq(4,i=>boxArt(x,727+i*5,79,2,1,rim)))}
    <g transform="translate(180 734)" filter={shadow}>
      {disc(25,steel,rim,2)}
      {disc(21,'url(#badge)',lip,2)}
      <ellipse rx="18" ry="6" transform="rotate(-32)" fill="none" stroke="#e4bd69" strokeWidth="1.6"/>
      <path d="M0 -14L3 -3L13 0L3 3L0 14L-3 3L-13 0L-3 -3Z" fill={rim} stroke="#fff6c2"/>
      <ellipse cx="-4" cy="-10" rx="12" ry="6" fill="#fff" opacity=".17"/>
    </g>
    {[16,344].map(x=>[21,306,556,734].map(y=>screw(x,y)))}
    <rect width={W} height={H} filter="url(#wear)" opacity=".73" style={{mixBlendMode:'overlay'}}/>
    <path d={seq(160,i=>'M'+(i*127%359)+' '+(i*i*17%753)+'l'+(2+i%14)+' '+(i%7-3)).join('')} stroke="#100c06" strokeWidth=".65" opacity=".21"/>
    <path d={seq(420,i=>'M'+(i*127%360)+' '+(i*i*13%751)+'l'+(1+i%7)+' '+(i%5-2)).join('')} stroke="#fffde1" strokeWidth=".55" opacity=".13"/>
    <rect width={W} height={H} filter="url(#brush)" opacity=".36" style={{mixBlendMode:'overlay'}}/>
  </svg>;
}

// A smaller bake keeps the printed tick marks sharp.
function Scales() {
  return <svg className="absolute" style={box(13,302,334,166)} viewBox="13 302 334 166">
    <Finishes meters/>
    <Dial cx={95} title="TEMPERATURE" step={5} units={['DEGREES','CELSIUS']}/>
    <Dial cx={265} title="POWER SUPPLY" step={10} units={['PERCENT','OUTPUT']}/>
  </svg>;
}

${digits}
// Condensed numerals with narrow counters. Only the matching four paths are visible.
const zero = 'M0 20Q0 0 21 0T42 20V146Q42 166 21 166T0 146ZM16 17V149Q16 154 21 154T26 149V17Q26 12 21 12T16 17Z';
const shapes = [
  zero,
  'M3 16Q15 15 18 2H32V164H16V28H3Z',
  'M0 20Q0 0 21 0T42 20V47Q42 58 38 71L16 139V151H42V164H0V142Q0 134 4 121L26 53V17Q26 12 21 12T16 17V40H0Z',
  'M0 20Q0 0 21 0T42 20V69Q42 79 34 82Q42 85 42 95V146Q42 166 21 166T0 146V124H16V149Q16 154 21 154T26 149V94Q26 89 19 89H13V76H19Q26 76 26 71V17Q26 12 21 12T16 17V40H0Z',
  'M0 2H14V128H23V2H38V128H42V141H38V164H23V141H0Z',
  'M1 2H41V15H16V68Q42 59 42 84V146Q42 166 21 166T0 146V124H16V149Q16 154 21 154T26 149V85Q26 77 16 81V87H0Z',
  'M0 20Q0 0 21 0T42 20V40H26V17Q26 12 21 12T16 17V70Q42 59 42 86V146Q42 166 21 166T0 146ZM16 84V149Q16 154 21 154T26 149V86Q26 78 16 84Z',
  'M0 2H42V17L20 164H4L26 15H0Z',
  'M0 20Q0 0 21 0T42 20V68Q42 78 35 82Q42 86 42 96V146Q42 166 21 166T0 146V96Q0 86 7 82Q0 78 0 68ZM16 17V70Q16 76 21 76T26 70V17Q26 12 21 12T16 17ZM16 94V149Q16 154 21 154T26 149V94Q26 89 21 89T16 94Z',
  'M0 20Q0 0 21 0T42 20V146Q42 166 21 166T0 146V124H16V149Q16 154 21 154T26 149V96Q0 108 0 80ZM16 17V80Q16 88 26 82V17Q26 12 21 12T16 17Z'
];
function Time() {
  return <>
    {[67,118,200,251].map((x,i)=>seq(count[i],n=>
      <svg className="absolute" style={box(x,98,42,166)} viewBox="0 0 42 166" vis={visible(i,n)}>
        <linearGradient id={'silver'+i+n} x2="0" y2="1"><stop offset="0" stopColor="#c4c5c1"/><stop offset="1" stopColor="#6c706a"/></linearGradient>
        <path d={shapes[n]} fill={'url(#silver'+i+n+')'}/>
      </svg>))}
    {[159,220].map((y,i)=><div className="absolute" style={{...box(173,y,14,16),background:i?'#858781':'#b1b4af'}}/>)}
    <svg className="absolute" style={box(43,82,274,190)} viewBox="0 0 274 190">
      <path d={seq(95,i=>'M0 '+(i*2+1)+'H274').join('')} stroke="rgba(0,0,0,.055)" strokeWidth=".55" fill="none"/>
    </svg>
    <div className="absolute" style={box(30,98,300,166)} touch="open_clock|haptic"/>
    <div className="absolute text-center text-[10px] font-semibold leading-none" style={{...box(80,265,200,14),color:'#9da99b'}} touch="open_calendar|haptic">{f('df("dd/MM/yyyy EEE")')}</div>
  </>;
}
function Meter({cx,value,readout}) {
  return <>
    <div className="absolute text-center text-[11px] font-mono leading-none" style={{...box(cx-24,400,48,12),color:'#dbdaca'}}>{readout}</div>
    <div className="absolute" style={box(cx-52,338,104,104)} rot={value}>
      <svg className="absolute inset-0" viewBox="0 0 104 104">
        <path d="M49 54L52 18L55 54Z" fill="#d9d9cb"/>
      </svg>
    </div>
    <div className="absolute rounded-full" style={{...box(cx-7,383,14,14),background:'radial-gradient(circle,#deded4,#b6b6ab 72%,#59594f)',boxShadow:'0 1px 3px #000'}}/>
  </>;
}
function Button({x,touch,children}) {
  return <div className="absolute" style={box(x,516,30,30)} touch={touch+'|haptic'}>{children}</div>;
}
const glyph = (d,vis) => <svg className="absolute" style={box(8,8,14,14)} viewBox="0 0 12 12" vis={vis}><path d={d} fill="#191813"/></svg>;

export default function MissionControl() {
  return (
    <Widget className="relative overflow-hidden" style={{ background: '#122327' }} name="Mission Control">
      {APPS.map(([label, pkg], i) => <>
        <Global name={'app' + (i + 1) + '_label'} type="text" label={'Switch ' + (i + 1) + ' label'} value={label} />
        <Global name={'app' + (i + 1)} type="text" label={'Switch ' + (i + 1) + ' app (package)'} value={pkg} />
      </>)}

      <Hardware />
      <Scales />
      <Time />
      <Meter cx={95} value={f('clamp(wi(temp),0,40)*6.75-135')} readout={f('wi(temp)') + '°C'} />
      <Meter cx={265} value={f('clamp(bi(level),0,100)*2.7-135')} readout={f('bi(level)') + '%'} />
      <div className="absolute rounded-[6px]" style={box(94, 474, 172, 38)} touch="media:toggle|haptic" name="Now Playing">
        <div className="absolute text-center text-[10px] font-bold leading-none tracking-[0.08em]" style={{ ...box(6, 6, 158, 12), color: '#cfcec1' }} fit>{f('upper(if(mi(title)="","NO SIGNAL",mi(title)))')}</div>
        <div className="absolute text-center text-[9px] font-semibold leading-none tracking-[0.08em]" style={{ ...box(6, 21, 158, 11), color: '#adae9f' }} fit>{f('upper(if(mi(artist)="","STANDING BY",mi(artist)))')}</div>
      </div>
      <Button x={47} touch="volume_step:-1">{glyph('M1.5 3H10.5L6 10Z')}</Button>
      <Button x={109} touch="media:prev">{glyph('M1 6L6 2.5V9.5ZM6 6L11 2.5V9.5Z')}</Button>
      <Button x={165} touch="media:toggle">
        {glyph('M2.5 1.5h2.6v9H2.5ZM6.9 1.5h2.6v9H6.9Z', '$if(mi(playing)=1, 1, 0)$')}
        {glyph('M3 1.2V10.8L10.6 6Z', '$if(mi(playing)=1, 0, 1)$')}
      </Button>
      <Button x={221} touch="media:next">{glyph('M11 6L6 2.5V9.5ZM6 6L1 2.5V9.5Z')}</Button>
      <Button x={283} touch="volume_step:+1">{glyph('M1.5 9H10.5L6 2Z')}</Button>

      {/* Launcher cells */}
      {APPS.map((_, i) => (
        <div className="absolute rounded-[6px]" style={box(cellX(i), cellY(i), CELL_W, CELL_H)} touch={'launch_app:$gv(app' + (i + 1) + ')$|haptic'} name={'Switch ' + (i + 1)}>
          <div className="absolute text-center text-[10px] font-bold leading-none tracking-[0.04em]" style={{ ...box(3, 5, CELL_W - 6, 12), fontFamily: '"Roboto Condensed",sans-serif-condensed', color: LABEL, textShadow: EMBOSS }} fit>{f('upper(gv(app' + (i + 1) + '_label))')}</div>
        </div>
      ))}
    </Widget>
  );
}`,
  },
];
