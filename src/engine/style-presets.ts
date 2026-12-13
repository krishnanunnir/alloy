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
];
