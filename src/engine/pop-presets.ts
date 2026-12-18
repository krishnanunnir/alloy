import type { JsxPreset } from './jsx-presets.ts';
import { GROOVE_CLOCK_CSS, GROOVE_TAPE_CSS } from './pop-fonts.ts';

// Widget Pop illustrations. String.raw keeps regex backslashes in the JSX intact.
export const POP_PRESETS: JsxPreset[] = [
  {
    id: 'pop_frog', name: 'Frog Radio', w: 336, h: 168, mode: 'jsx', css: '',
    desc: "A frog radio with the time across its wide smile and the date on its chin. Its eyes droop sleepily at night. Tap to open the clock.",
    jsx: String.raw`
// Frog Radio: a frog that is also a little radio. Mouth = display, cheeks = speakers, eyes tell day from night.
const box = (x,y,w,h=w) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const paper='#E9FFDB', lead='#71DA79', coral='#FF986D', ink='#17372E';
const leadHi='#A5EFA2', leadLo='#4DB862', leadDeep='#379A52', glass='#FAFFF5', coralLo='#E9713F';
const awake=f('if(ai(isday)=0,0,1)'), asleep=f('if(ai(isday)=0,1,0)');

const n = v => Math.round(v*10)/10;
const pt = (cx,cy,r,a) => [cx+r*Math.cos(a*Math.PI/180), cy+r*Math.sin(a*Math.PI/180)];
// Circular arc as cubic segments (y-down, degrees, clockwise on screen); SVG transforms and A commands are avoided.
function arc(cx,cy,r,a0,a1){
  const steps=Math.ceil(Math.abs(a1-a0)/90), da=(a1-a0)/steps, k=4/3*Math.tan(da*Math.PI/720);
  let d='';
  for(let i=0;i<steps;i++){
    const s=a0+i*da, e=s+da, p0=pt(cx,cy,r,s), p1=pt(cx,cy,r,e), rs=s*Math.PI/180, re=e*Math.PI/180;
    d+='C'+n(p0[0]-k*r*Math.sin(rs))+' '+n(p0[1]+k*r*Math.cos(rs))+' '+n(p1[0]+k*r*Math.sin(re))+' '+n(p1[1]-k*r*Math.cos(re))+' '+n(p1[0])+' '+n(p1[1]);
  }
  const p=pt(cx,cy,r,a0);
  return {m:'M'+n(p[0])+' '+n(p[1]), d};
}
const stroke = (cx,cy,r,a0,a1) => { const a=arc(cx,cy,r,a0,a1); return a.m+a.d; };

const EL=74, ER=262, EY=39;           // eye centres
const AX=157, AY=15;                  // antenna tip

const tl=arc(EL,40,33,155,385), tr=arc(ER,40,33,155,385);
const body='M8 172L8 100C8 77 21 61 40 56L44.1 53.9'+tl.d+'C102.4 57.1 109 53 117 53C140 50.5 196 50.5 219 53C227 53 233.6 57.1 232.1 53.9'+tr.d+'L296 56C315 61 328 77 328 100L328 172Z';
const mouth='M71 68L265 68C276 68 282 75 279 85C271 113 232 128 168 128C104 128 65 113 57 85C54 75 60 68 71 68Z';
const mouthDrop='M71 73L265 73C276 73 283 80 280 90C272 119 232 134 168 134C104 134 64 119 56 90C53 80 60 73 71 73Z';
const mouthFace='M72 73L264 73C273 73 277 78 275 86C267 111 230 125 168 125C106 125 69 111 61 86C59 78 63 73 72 73Z';

function Eye({cx, look}){
  const lid=arc(cx,EY,21.5,170,370);
  const lidD=lid.m+lid.d+'C'+n(cx+12)+' '+n(EY+11)+' '+n(cx-12)+' '+n(EY+11)+' '+n(cx-21.2)+' '+n(EY+3.7)+'Z';
  return <div style={box(0,0,336,168)}>
    <svg style={box(0,0,336,168)} viewBox="0 0 336 168">
      <circle cx={cx} cy={EY+2.5} r="24.5" fill={leadDeep} opacity=".55"/>
      <circle cx={cx} cy={EY} r="21.5" fill={glass} stroke={ink} strokeWidth="3"/>
    </svg>
    <svg style={box(0,0,336,168)} viewBox="0 0 336 168" vis={awake}>
      <circle cx={cx+look} cy={EY+4} r="13.5" fill={coral} stroke={ink} strokeWidth="2.4"/>
      <circle cx={cx+look} cy={EY+4.5} r="8.6" fill={ink}/>
      <circle cx={cx+look-4} cy={EY-0.5} r="3.6" fill="#FFFFFF"/>
      <circle cx={cx+look+4} cy={EY+8.5} r="1.6" fill="#FFFFFF" opacity=".85"/>
      <path fill="none" stroke={ink} strokeWidth="2.6" strokeLinecap="round" opacity=".16" d={stroke(cx,EY,17,205,335)}/>
    </svg>
    <svg style={box(0,0,336,168)} viewBox="0 0 336 168" vis={asleep}>
      <circle cx={cx+look} cy={EY+9} r="11" fill={coral} stroke={ink} strokeWidth="2.4"/>
      <circle cx={cx+look} cy={EY+10} r="6.6" fill={ink}/>
      <path fill="#7FE085" stroke={ink} strokeWidth="3" strokeLinejoin="round" d={lidD}/>
      <path fill="none" stroke={leadHi} strokeWidth="2.4" strokeLinecap="round" d={stroke(cx,EY,16,215,290)}/>
      <path fill="none" stroke={leadDeep} strokeWidth="2" strokeLinecap="round" opacity=".7" d={'M'+(cx-13)+' '+(EY+2.5)+'C'+(cx-5)+' '+(EY+6)+' '+(cx+5)+' '+(EY+6)+' '+(cx+13)+' '+(EY+2.5)}/>
    </svg>
  </div>
}

function Cheek({cx}){
  const cy=101, holes=[<circle cx={cx} cy={cy+1} r="2.1" fill={ink} opacity=".82"/>];
  for(let i=0;i<6;i++){ const p=pt(cx,cy+1,7.6,i*60); holes.push(<circle cx={n(p[0])} cy={n(p[1])} r="2.1" fill={ink} opacity=".82"/>); }
  return [
    <circle cx={cx} cy={cy+3} r="18" fill={leadDeep} opacity=".6"/>,
    <circle cx={cx} cy={cy} r="17" fill="url(#cheek)"/>,
    <path fill="none" stroke={coralLo} strokeWidth="2" strokeLinecap="round" opacity=".7" d={stroke(cx,cy,14.6,20,160)}/>,
    <path fill="none" stroke="#FFFFFF" strokeWidth="2.2" strokeLinecap="round" opacity=".6" d={stroke(cx,cy,13.6,205,265)}/>,
    ...holes
  ];
}

const zed = (x,y,s) => 'M'+x+' '+y+'L'+(x+s)+' '+y+'L'+x+' '+(y+s)+'L'+(x+s)+' '+(y+s);

export default function FrogRadio(){
  return <Widget className="relative overflow-hidden rounded-[28px]" style={{background:'linear-gradient(180deg,#F5FFEC,#DDF9CC)'}} touch="open_clock">
    <svg style={box(0,0,336,168)} viewBox="0 0 336 168">
      <defs>
        <linearGradient id="skin" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#8BE78D"/><stop offset=".45" stopColor={lead}/><stop offset="1" stopColor="#55C767"/></linearGradient>
        <linearGradient id="cheek" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#FFB692"/><stop offset="1" stopColor="#FF875A"/></linearGradient>
        <linearGradient id="glass" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#FFFFFF"/><stop offset="1" stopColor="#E6FADB"/></linearGradient>
        <linearGradient id="tip" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#FFB692"/><stop offset="1" stopColor="#FF875A"/></linearGradient>
      </defs>

      {/* soft halo behind the head */}
      <ellipse cx="168" cy="60" rx="150" ry="62" fill="#FFFFFF" opacity=".55"/>

      {/* antenna */}
      <path fill="none" stroke={ink} strokeWidth="2.4" strokeLinecap="round" d={'M168 53L'+(AX+1.5)+' '+(AY+5)}/>
      <path fill="none" stroke={ink} strokeWidth="4.6" strokeLinecap="round" d="M168 53L164.6 41"/>
      <circle cx={AX} cy={AY} r="6" fill="url(#tip)" stroke={ink} strokeWidth="2.4"/>
      <circle cx={AX-1.8} cy={AY-1.8} r="1.5" fill="#FFFFFF" opacity=".9"/>

      {/* body */}
      <path fill="url(#skin)" d={body}/>
      <path fill="none" stroke={leadHi} strokeWidth="2.6" strokeLinecap="round" d={stroke(EL,40,29,196,262)}/>
      <path fill="none" stroke={leadHi} strokeWidth="2.6" strokeLinecap="round" d={stroke(ER,40,29,196,262)}/>
      <path fill="none" stroke={leadHi} strokeWidth="2.4" strokeLinecap="round" opacity=".8" d="M126 56.4C150 54.6 186 54.6 210 56.4"/>
      <path fill="none" stroke={leadHi} strokeWidth="2.4" strokeLinecap="round" opacity=".7" d="M12.5 96C13 82 20 70 31 64"/>
      <ellipse cx="168" cy="50.5" rx="7" ry="3" fill={ink}/>

      {/* freckles and nostrils */}
      <ellipse cx="19" cy="134" rx="4.6" ry="3.6" fill={leadLo} opacity=".75"/>
      <circle cx="29" cy="142" r="2.4" fill={leadLo} opacity=".75"/>
      <ellipse cx="317" cy="134" rx="4.6" ry="3.6" fill={leadLo} opacity=".75"/>
      <circle cx="307" cy="142" r="2.4" fill={leadLo} opacity=".75"/>
      <circle cx="313" cy="72" r="2.6" fill={leadLo} opacity=".7"/>
      <circle cx="23" cy="72" r="2.6" fill={leadLo} opacity=".7"/>
      <ellipse cx="159" cy="60.5" rx="2.3" ry="2.7" fill={ink}/>
      <ellipse cx="177" cy="60.5" rx="2.3" ry="2.7" fill={ink}/>

      <Cheek cx={31}/><Cheek cx={305}/>

      {/* mouth display: drop shadow, bezel, recessed glass */}
      <path fill={leadDeep} opacity=".6" d={mouthDrop}/>
      <path fill="#CDEFC0" stroke={ink} strokeWidth="3" strokeLinejoin="round" d={mouth}/>
      <path fill="url(#glass)" d={mouthFace}/>
      <path fill="none" stroke="#FFFFFF" strokeWidth="3" strokeLinecap="round" d="M70 88L78 79"/>
      <circle cx="82.5" cy="77" r="1.6" fill="#FFFFFF"/>
      <path fill="none" stroke={ink} strokeWidth="2.6" strokeLinecap="round" d="M50 73C47.5 70 47.5 66 50 63"/>
      <path fill="none" stroke={ink} strokeWidth="2.6" strokeLinecap="round" d="M286 73C288.5 70 288.5 66 286 63"/>

      {/* chin plate for the date */}
      <rect x="99" y="137" width="138" height="24" rx="12" fill={leadDeep} opacity=".75"/>
      <rect x="99" y="139.5" width="138" height="22.5" rx="11.2" fill="#F1FFE7"/>
      <circle cx="111.5" cy="150.8" r="3" fill={coral} stroke={ink} strokeWidth="1.6"/>
      <circle cx="224.5" cy="150.8" r="3" fill={coral} stroke={ink} strokeWidth="1.6"/>

    </svg>

    {/* day: the radio is on air. night: it snores. */}
    <svg style={box(0,0,336,168)} viewBox="0 0 336 168" vis={awake}>
      <path fill="none" stroke={leadLo} strokeWidth="2.4" strokeLinecap="round" d={stroke(AX,AY,11,-38,38)}/>
      <path fill="none" stroke={leadLo} strokeWidth="2.4" strokeLinecap="round" opacity=".55" d={stroke(AX,AY,17,-32,32)}/>
      <path fill="none" stroke={leadLo} strokeWidth="2.4" strokeLinecap="round" d={stroke(AX,AY,11,142,218)}/>
      <path fill="none" stroke={leadLo} strokeWidth="2.4" strokeLinecap="round" opacity=".55" d={stroke(AX,AY,17,148,212)}/>
    </svg>
    <svg style={box(0,0,336,168)} viewBox="0 0 336 168" vis={asleep}>
      <path fill="none" stroke={ink} strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" d={zed(187,35,6)}/>
      <path fill="none" stroke={ink} strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" opacity=".75" d={zed(198,20,8)}/>
      <path fill="none" stroke={ink} strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round" opacity=".5" d={zed(212,5,10)}/>
    </svg>

    <Eye cx={EL} look={3.5}/>
    <Eye cx={ER} look={-3.5}/>
    <div className="text-center font-extrabold tracking-tight text-[50px] leading-[56px]" style={{...box(86,70,164,54),color:ink}} fit>{f('df("HH:mm")')}</div>
    <div className="text-center font-bold uppercase tracking-wide text-[12px] leading-[22px]" style={{...box(120,140,96,22),color:ink}} fit>{f('df("EEE d MMM")')}</div>
  </Widget>
}
`,
  },
  {
    id: 'pop_gumball', name: 'Gumball', w: 168, h: 168, mode: 'jsx', css: '',
    desc: "A gumball machine with 20 gumballs, each worth five percent of battery. The coin knob shows a bolt while charging.",
    jsx: String.raw`
const box = (x,y,w,h=w) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const ink='#43274D', paper='#FFF1F6', lead='#FF588B', teal='#52DAD1';
const n = v => Math.round(v*100)/100;
const CX=84, CY=58, R=47; // globe
// Gravity-dropped pile (packed for a r=50 globe at 84,62), lowest first: ball i shows above i*5 %, so the pile drains from the top.
const PILE=[[81.7,100.5,7.9],[97.9,98,7.9],[65.8,95.9,8],[112,88.5,8],[86.7,84.5,8.4],[53.3,84.3,8.5],[70,80,8],[101.3,75.9,8],[120.4,74.4,7.9],[81.6,68.2,8.1],[47.2,68.1,8.2],[64.7,64.1,8.2],[109.7,61.4,8.2],[93,55.7,8.2],[52.8,51.6,8.5],[75.9,51.8,7.9],[119.5,47.8,8],[103.2,42.5,8],[86.7,39.5,7.9],[64.5,38.5,8.5]]
  .map(([x,y,r])=>[n(CX+(x-84)*R/50), n(CY+(y-62)*R/50), n(r*R/50)]);
// light, body, deep, edge
const CANDY=[['#FFA9C3',lead,'#DB3A70','#C02C5E'],['#B4F5F0',teal,'#2BB0A7','#1F968E'],['#FFE9A8','#FFC94D','#E9A62A','#CF8C17'],['#FFDCE8','#FF9DBD','#EC74A0','#D95C8A']];
const circle=(cx,cy,r)=>'M'+n(cx-r)+' '+n(cy)+'a'+r+' '+r+' 0 1 0 '+2*r+' 0a'+r+' '+r+' 0 1 0 '+(-2*r)+' 0Z';
const pt=(deg,r,cx=CX,cy=CY)=>n(cx+Math.cos(deg*Math.PI/180)*r)+' '+n(cy+Math.sin(deg*Math.PI/180)*r);
const arc=(a,b,r)=>'M'+pt(a,r)+'A'+r+' '+r+' 0 0 1 '+pt(b,r);
const star=(x,y,s)=>'M'+x+' '+(y-s)+'Q'+x+' '+y+' '+(x+s)+' '+y+'Q'+x+' '+y+' '+x+' '+(y+s)+'Q'+x+' '+y+' '+(x-s)+' '+y+'Q'+x+' '+y+' '+x+' '+(y-s)+'Z';
const stops=(cs)=>cs.map((c,i)=><stop offset={i/(cs.length-1)} stopColor={c}/>);

export default function Gumball(){
  return <Widget className="relative overflow-hidden rounded-[28px]" style={{background:'linear-gradient(180deg,#FFF8FA,#FFF1F6 55%,#FFE1EB)'}}>
    {/* backdrop: halo, sparkles, ground shadow, glass body */}
    <svg style={box(0,0,168)} viewBox="0 0 168 168">
      <defs>
        <radialGradient id="gb_floor" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stopColor={ink} stopOpacity="0.34"/><stop offset="0.6" stopColor={ink} stopOpacity="0.14"/><stop offset="1" stopColor={ink} stopOpacity="0"/></radialGradient>
        <radialGradient id="gb_glass" cx="0.36" cy="0.3" r="0.78"><stop offset="0" stopColor="#FFFFFF"/><stop offset="0.55" stopColor="#EAFBF9"/><stop offset="1" stopColor="#BFEDE9"/></radialGradient>
      </defs>
      <path d={circle(CX,CY+4,62)} fill="#FFE3EC"/>
      <path d={star(146,34,6.5)} fill={teal}/>
      <path d={star(20,70,4.5)} fill="#FFC94D"/>
      <path d={circle(151,84,2.2)} fill={lead} opacity="0.55"/>
      <path d="M12 158a72 6.5 0 1 0 144 0a72 6.5 0 1 0 -144 0Z" fill="url(#gb_floor)"/>
      <path d={circle(CX,CY,R)} fill="url(#gb_glass)"/>
    </svg>
    {/* gumballs */}
    <svg style={box(0,0,168)} viewBox="0 0 168 168">
      <defs>{CANDY.map((c,k)=><radialGradient id={'gb_c'+k} cx="0.36" cy="0.3" r="0.8">{stops(c.slice(0,3))}</radialGradient>)}</defs>
      {PILE.map(([x,y,r],i)=>{
        const k=(i*3+Math.floor(i/4))%4, on=f('if(bi(level)>'+i*5+',1,0)');
        return [
          <path d={circle(x,y,r)} fill={'url(#gb_c'+k+')'} stroke={CANDY[k][3]} strokeWidth="1" vis={on}/>,
          <path d={'M'+n(x-r*.56)+' '+n(y-r*.08)+'Q'+n(x-r*.52)+' '+n(y-r*.56)+' '+n(x-r*.04)+' '+n(y-r*.62)+'M'+n(x+r*.3)+' '+n(y-r*.5)+'l0.01 0'} fill="none" stroke="#FFFFFF" strokeWidth="1.7" strokeLinecap="round" opacity="0.92" vis={on}/>
        ];
      })}
    </svg>
    {/* glass surface, lid, base */}
    <svg style={box(0,0,168)} viewBox="0 0 168 168">
      <defs>
        <linearGradient id="gb_pink" x1="0" y1="0" x2="0" y2="1">{stops(['#FF86AB',lead,'#EE4179'])}</linearGradient>
        <linearGradient id="gb_dark" x1="0" y1="0" x2="0" y2="1">{stops(['#EC4279','#C92C62'])}</linearGradient>
        <linearGradient id="gb_teal" x1="0" y1="0" x2="0" y2="1">{stops(['#A9F3EE',teal,'#2BB0A7'])}</linearGradient>
      </defs>
      {/* inner shade (lower right), rim light, highlights */}
      <path d={'M'+pt(-42,R-1.5)+'A'+(R-1.5)+' '+(R-1.5)+' 0 0 1 '+pt(132,R-1.5)+'A49 49 0 0 0 '+pt(-42,R-1.5)+'Z'} fill={ink} opacity="0.1"/>
      <path d={arc(18,74,R-5)} fill="none" stroke="#FFFFFF" strokeWidth="1.6" strokeLinecap="round" opacity="0.75"/>
      <path d={arc(196,238,R-8.5)} fill="none" stroke="#FFFFFF" strokeWidth="5.5" strokeLinecap="round" opacity="0.92"/>
      <path d={arc(249,254,R-8.5)} fill="none" stroke="#FFFFFF" strokeWidth="5.5" strokeLinecap="round" opacity="0.92"/>
      <path d={arc(205,226,R-15.5)} fill="none" stroke="#FFFFFF" strokeWidth="2" strokeLinecap="round" opacity="0.6"/>
      <path d={circle(CX,CY,R)} fill="none" stroke={ink} strokeWidth="3"/>
      {/* lid + knob */}
      <path d={circle(84,6.2,3.4)} fill="url(#gb_teal)" stroke={ink} strokeWidth="2"/>
      <path d="M62 16.5C64 5.5 104 5.5 106 16.5Z" fill="url(#gb_pink)" stroke={ink} strokeWidth="2.5" strokeLinejoin="round"/>
      <path d="M68.5 13.5Q72 10 78 9.6" fill="none" stroke="#FFFFFF" strokeWidth="1.8" strokeLinecap="round" opacity="0.7"/>
      <path d="M60.5 16.5H107.5" stroke={ink} strokeWidth="3" strokeLinecap="round" fill="none"/>
      {/* collar */}
      <path d="M59 99.5Q59 98 60.5 98H107.5Q109 98 109 99.5V110H59Z" fill="url(#gb_dark)" stroke={ink} strokeWidth="2.5" strokeLinejoin="round"/>
      <path d="M63 101.6H105" stroke="#FF9DBD" strokeWidth="1.6" strokeLinecap="round" fill="none"/>
      {/* foot, then flared body */}
      <path d="M27 149.5H141Q144.5 149.5 144.5 153V154.5Q144.5 158 141 158H27Q23.500 158 23.500 154.500V153Q23.500 149.500 27 149.500Z" fill="url(#gb_dark)" stroke={ink} strokeWidth="2.5" strokeLinejoin="round"/>
      <path d="M49 109H119Q122.500 109 124 112.500L138.500 150H29.500L44 112.500Q45.500 109 49 109Z" fill="url(#gb_pink)" stroke={ink} strokeWidth="2.5" strokeLinejoin="round"/>
      <path d="M118 110.5H119Q121.500 110.500 122.700 113.300L136.400 148.600H127Z" fill={ink} opacity="0.13"/>
      <path d="M46.2 115.5L36.800 139.500" stroke="#FFFFFF" strokeWidth="2.2" strokeLinecap="round" fill="none" opacity="0.6"/>
      <path d="M35.200 143.600L34.700 144.900" stroke="#FFFFFF" strokeWidth="2.2" strokeLinecap="round" fill="none" opacity="0.6"/>
      {/* coin knob */}
      <path d={circle(121.5,133.2,8.6)} fill={ink} opacity="0.28"/>
      <path d={circle(121.5,131.5,8.6)} fill="#FFFAFC" stroke={ink} strokeWidth="2.2"/>
    </svg>
    <svg style={box(110,120,23)} viewBox="0 0 23 23" vis={f('if(bi(charging)=1,0,1)')}>
      <path d="M7.8 15.2L15.2 7.8" stroke={ink} strokeWidth="3" strokeLinecap="round" fill="none"/>
    </svg>
    <svg style={box(110,120,23)} viewBox="0 0 23 23" vis={f('bi(charging)')}>
      <path d={circle(11.5,11.5,7.5)} fill={teal}/>
      <path d="M12.9 4.8L7.4 12.5H11L10.1 18.2L15.7 10.3H12.1Z" fill={ink} stroke={ink} strokeWidth="0.8" strokeLinejoin="round"/>
    </svg>
    {/* number plate */}
    <div className="rounded-[9px]" style={{...box(45,117,63,29),background:'#FFF8FA',border:'2px solid '+ink,boxShadow:'0 1.5px 0 #FF9DBD'}}/>
    <div className="flex items-baseline justify-center" style={box(45,119,63,25)}>
      <span className="text-[23px] leading-[25px] font-extrabold tracking-tight" style={{color:ink}}>{f('bi(level)')}</span>
      <span className="text-[11px] leading-[14px] font-bold" style={{color:ink}}>%</span>
    </div>
    {/* empty state */}
    <div className="text-center font-extrabold text-[12px] leading-[15px]" style={{...box(44,43,80,16),color:ink}} vis={f('if(bi(level)<=5,1,0)')}>Out of gum</div>
    <div className="text-center font-bold text-[9.5px] leading-[13px]" style={{...box(44,59,80,14),color:'#D8376C'}} fit="false" vis={f('if(bi(level)<=5,1,0)')}>{f('if(bi(charging)=1,"refilling…","plug me in")')}</div>
    {/* charging tag */}
    <div className="rounded-full text-center text-[8.5px] leading-[13px] font-bold" style={{...box(6,10,45,16),background:teal,color:ink,border:'1.5px solid '+ink,boxShadow:'0 1.5px 0 rgba(67,39,77,0.3)'}} vis={f('bi(charging)')}>Charging</div>
  </Widget>
}
`,
  },
  {
    id: 'pop_rocket', name: 'Rocket Route', w: 336, h: 168, mode: 'jsx', css: '',
    desc: "A toy rocket flies from a small planet to a big one as the song plays. Tap anywhere to play or pause.",
    jsx: String.raw`
const box = (x,y,w,h=w) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const seq = n => Array.from({length:n},(_,i)=>i);
const PAPER='#F2EDFF', LEAD='#9462F5', COUNTER='#FF8359', INK='#251B53';
const W=336, H=168;

// Flight arc: a circle about C. The rocket layer spins about C, so progress is one rot formula.
const CX=160, CY=150, R=124, A0=-160, A1=-40;      // degrees, screen coords (y down)
const rad = a => a*Math.PI/180;
const n2 = v => (+v).toFixed(2);
const pol = (x,y,r,a) => [x+Math.cos(rad(a))*r, y+Math.sin(rad(a))*r];
const at = (a,r=R) => pol(CX,CY,r,a);
const tan = a => [-Math.sin(rad(a)), Math.cos(rad(a))];
const circ = (x,y,r) => 'M'+n2(x-r)+' '+n2(y)+'A'+n2(r)+' '+n2(r)+' 0 1 0 '+n2(x+r)+' '+n2(y)+'A'+n2(r)+' '+n2(r)+' 0 1 0 '+n2(x-r)+' '+n2(y)+'Z';
// Arc along a circle from angle a to b (clockwise on screen).
const arc = (x,y,r,a,b) => { const [x1,y1]=pol(x,y,r,a),[x2,y2]=pol(x,y,r,b);
  return 'M'+n2(x1)+' '+n2(y1)+'A'+n2(r)+' '+n2(r)+' 0 '+(b-a>180?1:0)+' 1 '+n2(x2)+' '+n2(y2); };
const star = (x,y,s) => 'M'+x+' '+(y-s)+'Q'+x+' '+y+' '+(x+s)+' '+y+'Q'+x+' '+y+' '+x+' '+(y+s)+'Q'+x+' '+y+' '+(x-s)+' '+y+'Q'+x+' '+y+' '+x+' '+(y-s)+'Z';

// Rocket drawn nose-right about (0,0); place() maps it onto the arc at angle A0 inside the spinning layer.
// Local +y points to the arc centre (the rocket's belly).
const L = 180, S = 1.14;                                     // layer half-size; layer box is centred on C
const lp = (x,y) => { const [px,py]=at(A0),[tx,ty]=tan(A0),nx=Math.cos(rad(A0)),ny=Math.sin(rad(A0));
  x*=S; y*=S; return [px+x*tx-y*nx-CX+L, py+x*ty-y*ny-CY+L]; };
function place(d) {
  const toks=d.match(/[MLCQZ]|-?\d*\.?\d+/g); let out='', nums=[];
  for (const t of toks) {
    if (/[MLCQZ]/.test(t)) { out+=t; continue; }
    nums.push(+t);
    if (nums.length===2) { const [x,y]=lp(nums[0],nums[1]); nums=[]; out+=n2(x)+' '+n2(y)+' '; }
  }
  return out;
}
const lcirc = (x,y,r) => { const [u,v]=lp(x,y); return circ(u,v,r*S); };

const BODY='M22 0C18 -7 9 -10 -3 -10L-12 -8.5Q-14 0 -12 8.5L-3 10C9 10 18 7 22 0Z';
const NOSE='M22 0C20 -3.5 16.75 -6 12.5 -7.63Q14.4 0 12.5 7.63C16.75 6 20 3.5 22 0Z';
const BELLY='M22 0C18 7 9 10 -3 10L-12 8.5Q-12.7 6 -13 3.6C-2 6 11 5 22 0Z';
const BAND='M-4 -9.83L-8.5 -9.08Q-10.2 0 -8.5 9.08L-4 9.83Q-5.8 0 -4 -9.83Z';
const NOZZLE='M-12.4 -5.6L-16 -6.8Q-17 0 -16 6.8L-12.4 5.6Q-13.2 0 -12.4 -5.6Z';
const FINS='M-1.5 -9.8C-6 -15.5 -12 -19 -18 -18Q-15.5 -13 -11.8 -8.6ZM-1.5 9.8C-6 15.5 -12 19 -18 18Q-15.5 13 -11.8 8.6Z';
const KEEL='M-3 0Q-8 -2.2 -13 -1.4L-13 1.4Q-8 2.2 -3 0Z';
const FLAME='M-16 -5.4Q-25 -7.5 -37 0Q-25 7.5 -16 5.4Z';
const CORE='M-16 -2.8Q-22 -3.2 -28 0Q-22 3.2 -16 2.8Z';

// Planets sit where the rocket's nozzle (0%) and nose (100%) touch them.
const r1=22, r2=46;
const p1=(()=>{const [x,y]=at(A0),[tx,ty]=tan(A0); return [x-tx*(16*S+r1), y-ty*(16*S+r1)];})();
const p2=(()=>{const [x,y]=at(A1),[tx,ty]=tan(A1); return [x+tx*(22.5*S+r2), y+ty*(22.5*S+r2)];})();

// Trail: one dot every STEP degrees between the two planet surfaces. Passed dots light up.
const STEP=5.4, D0=A0-3, ND=Math.floor((A1+9-D0)/STEP)+1;
const dotA = i => D0+i*STEP;
const dotPct = i => Math.max(1, Math.round((dotA(i)-A0+12)*100/(A1-A0)));

function Planet({c:[x,y], r, id, hi, mid, lo, rim, pit, craters}) {
  const shade = arc(x,y,r,-42,128)+'A'+n2(r*1.45)+' '+n2(r*1.45)+' 0 0 0 '+pol(x,y,r,-42).map(n2).join(' ')+'Z';
  return [
    <defs><radialGradient id={id} gradientUnits="userSpaceOnUse" cx={n2(x-r*.4)} cy={n2(y-r*.45)} r={n2(r*1.6)}>
      <stop offset="0" stopColor={hi}/><stop offset=".55" stopColor={mid}/><stop offset="1" stopColor={lo}/>
    </radialGradient></defs>,
    <path fill={'url(#'+id+')'} stroke={INK} strokeWidth="2" d={circ(x,y,r)}/>,
    <path fill={rim} d={craters.map(([u,v,k])=>circ(x+u*r+k*r*.16,y+v*r+k*r*.2,k*r)).join('')}/>,
    <path fill={pit} d={craters.map(([u,v,k])=>circ(x+u*r,y+v*r,k*r)).join('')}/>,
    <path fill={INK} opacity=".16" d={shade}/>,
    <path fill="none" stroke="#FFFFFF" opacity=".7" strokeWidth={n2(Math.max(1.6,r*.07))} strokeLinecap="round" d={arc(x,y,r-4.5,188,256)+arc(x,y,r-4.5,266,272)}/>,
  ];
}

export default function RocketRoute(){
  const [bx,by]=p2, ring='A66 13 -17 0 ';
  const e1=[bx-66*Math.cos(rad(17)), by+66*Math.sin(rad(17))], e2=[bx+66*Math.cos(rad(17)), by-66*Math.sin(rad(17))];
  const ringBack='M'+e1.map(n2).join(' ')+ring+'1 '+e2.map(n2).join(' ');
  const ringFront='M'+e1.map(n2).join(' ')+ring+'0 '+e2.map(n2).join(' ');
  return <Widget className="relative overflow-hidden rounded-[28px]" style={{background:PAPER}} touch="media:toggle|haptic">
    <svg style={box(0,0,W,H)} viewBox={'0 0 '+W+' '+H}>
      <defs>
        <radialGradient id="h1" gradientUnits="userSpaceOnUse" cx={n2(p1[0])} cy={n2(p1[1])} r="50"><stop offset=".4" stopColor="#FFD9CB"/><stop offset="1" stopColor={PAPER}/></radialGradient>
        <radialGradient id="h2" gradientUnits="userSpaceOnUse" cx={n2(bx)} cy={n2(by)} r="88"><stop offset=".5" stopColor="#D9CBFF"/><stop offset="1" stopColor={PAPER}/></radialGradient>
      </defs>
      <path fill="url(#h2)" d={circ(bx,by,88)}/>
      <path fill="url(#h1)" d={circ(p1[0],p1[1],50)}/>
      <path fill="#CBB9FA" d={[[14,58,1.2],[70,14,1],[104,40,1.2],[126,12,.9],[214,10,1.1],[248,34,1.2],[230,56,.9],[322,60,1],[96,140,1.1],[150,154,.9],[196,136,1.2],[236,158,1],[122,128,.8],[20,96,.9],[272,12,.9]].map(([x,y,r])=>circ(x,y,r)).join('')}/>
      <path fill="#CBB9FA" d={seq(ND).map(i=>{const [x,y]=at(dotA(i)); return circ(x,y,1.5);}).join('')}/>
      {seq(ND).map(i=>{const [x,y]=at(dotA(i)); return <path fill={LEAD} d={circ(x,y,2)} vis={f('if(mi(percent)>='+dotPct(i)+',1,0)')}/>;})}
      <path fill={COUNTER} d={star(26,24,5.5)+star(314,40,4.5)+star(176,146,3.5)}/>
      <path fill={LEAD} d={star(50,44,3)+star(296,62,3)+star(120,150,2.5)+star(190,54,2.5)}/>
      <path fill="#C9B4FF" stroke={INK} strokeWidth="1.4" d={circ(270,22,6)}/>
      <path fill={INK} opacity=".18" d={arc(270,22,6,-42,128)+'A8.7 8.7 0 0 0 '+pol(270,22,6,-42).map(n2).join(' ')+'Z'}/>
      <path fill="none" stroke={INK} strokeWidth="7.5" d={ringBack}/>
      <path fill="none" stroke={COUNTER} strokeWidth="4.5" d={ringBack}/>
      <Planet c={p2} r={r2} id="g2" hi="#B693FF" mid={LEAD} lo="#7B48E0" rim="#B79AFF" pit="#7A47E0" craters={[[-.5,-.28,.15],[.3,-.7,.09],[.62,-.3,.07],[-.12,.58,.16],[-.6,.3,.07]]}/>
      <path fill="none" stroke={INK} strokeWidth="7.5" d={ringFront}/>
      <path fill="none" stroke={COUNTER} strokeWidth="4.5" d={ringFront}/>
      <path fill="none" stroke="#FFC2AB" strokeWidth="1.3" d={ringFront}/>
      <Planet c={p1} r={r1} id="g1" hi="#FFAE8F" mid={COUNTER} lo="#EE6A40" rim="#FFB59B" pit="#E5643B" craters={[[-.38,-.12,.2],[.3,.38,.17],[.28,-.48,.1],[-.2,.55,.09]]}/>
    </svg>
    <div style={box(CX-L,CY-L,2*L)} rot={f('mi(percent)*'+((A1-A0)/100).toFixed(3))}>
      <svg style={box(0,0,2*L)} viewBox={'0 0 '+2*L+' '+2*L} vis={f('mi(playing)')}>
        <path fill={COUNTER} stroke={INK} strokeWidth="1.4" strokeLinejoin="round" d={place(FLAME)}/>
        <path fill="#FFE9B8" d={place(CORE)}/>
      </svg>
      <svg style={box(0,0,2*L)} viewBox={'0 0 '+2*L+' '+2*L}>
        <path fill={LEAD} stroke={INK} strokeWidth="1.6" strokeLinejoin="round" d={place(FINS)}/>
        <path fill={INK} stroke={INK} strokeWidth="1.2" strokeLinejoin="round" d={place(NOZZLE)}/>
        <path fill="#FFFFFF" d={place(BODY)}/>
        <path fill={LEAD} d={place(BAND)}/>
        <path fill={COUNTER} d={place(NOSE)}/>
        <path fill={INK} opacity=".14" d={place(BELLY)}/>
        <path fill="none" stroke={INK} strokeWidth="1.6" strokeLinejoin="round" d={place(BODY)}/>
        <path fill="#7A47E0" stroke={INK} strokeWidth="1.2" strokeLinejoin="round" d={place(KEEL)}/>
        <path fill="#CDBBFF" stroke={INK} strokeWidth="1.6" d={lcirc(5,0,4.6)}/>
        <path fill="#FFFFFF" d={lcirc(6.2,-1.4,1.3)}/>
      </svg>
    </div>
    <div className="text-[19px] leading-[24px] font-bold truncate" style={{...box(98,79,150,24),color:INK}}>{f('if(mi(title)="","Nothing playing",mi(title))')}</div>
    <div className="rounded-full" style={{...box(98,106,18),background:INK}}>
      <svg style={box(4,4,10)} viewBox="0 0 10 10" vis={f('if(mi(playing)=1,0,1)')}><path fill={PAPER} d="M2.6 1.2L9 5L2.6 8.8Z"/></svg>
      <svg style={box(4,4,10)} viewBox="0 0 10 10" vis={f('mi(playing)')}><path fill={PAPER} d="M1.8 1.4H4.2V8.6H1.8ZM5.8 1.4H8.2V8.6H5.8Z"/></svg>
    </div>
    <div className="text-[12px] leading-[18px] font-semibold truncate" style={{...box(122,106,124,18),color:'#7A47E0'}}>{f('if(mi(artist)="","Tap to play",mi(artist))')}</div>
    <div className="font-mono font-bold text-[10px] leading-[16px] text-center rounded-full" style={{...box(p1[0]+6,p1[1]+r1-17,38,16),color:PAPER,background:INK}} vis={f('if(mi(len)="",0,1)')}>{f('mi(pos)')}</div>
    <div className="font-mono font-bold text-[10px] leading-[16px] text-center rounded-full" style={{...box(bx-25,by-27,38,16),color:PAPER,background:INK}} vis={f('if(mi(len)="",0,1)')}>{f('mi(len)')}</div>
  </Widget>
}
`,
  },
  {
    id: 'pop_citrus', name: 'Citrus Week', w: 168, h: 168, mode: 'jsx', css: '',
    desc: "An orange slice for the week: today's wedge is pulled out, with the date in the centre. Tap to open the calendar.",
    jsx: String.raw`
const box = (x,y,w,h=w) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const seq = n => Array.from({length:n},(_,i)=>i);
const tau = 2*Math.PI;
const CX=79, CY=90;
const n2 = v => v.toFixed(2);
const P = (a,r,dx=0,dy=0) => n2(CX+dx+Math.cos(a)*r)+' '+n2(CY+dy+Math.sin(a)*r);
const ink='#363422', lead='#FF9235', green='#95D847', paper='#FFFBCE';
const HA = Math.PI/7;
const mid = i => -Math.PI/2 + i*tau/7;
const RIN=27.5, ROUT=55, RIND=70, PITH=58.6, PUSH=3.6;
const off = (i,push) => [Math.cos(mid(i))*push, Math.sin(mid(i))*push];

// One segment of flesh: a sector with straight membrane edges (half-gap h) and soft corners.
function wedgePath(i, rin, rout, push=0, h=1.7){
  const c=mid(i), [dx,dy]=off(i,push), k=8, ki=3;
  const L = r => c-HA+Math.asin(h/r), R = r => c+HA-Math.asin(h/r);
  return 'M'+P(L(rin+ki),rin+ki,dx,dy)+'L'+P(L(rout-k),rout-k,dx,dy)
    +'Q'+P(L(rout),rout,dx,dy)+' '+P(L(rout)+k/rout,rout,dx,dy)
    +'A'+rout+' '+rout+' 0 0 1 '+P(R(rout)-k/rout,rout,dx,dy)
    +'Q'+P(R(rout),rout,dx,dy)+' '+P(R(rout-k),rout-k,dx,dy)
    +'L'+P(R(rin+ki),rin+ki,dx,dy)
    +'Q'+P(R(rin),rin,dx,dy)+' '+P(R(rin)-ki/rin,rin,dx,dy)
    +'A'+rin+' '+rin+' 0 0 0 '+P(L(rin)+ki/rin,rin,dx,dy)
    +'Q'+P(L(rin),rin,dx,dy)+' '+P(L(rin+ki),rin+ki,dx,dy)+'Z';
}
// Juice vesicles: teardrops with the point toward the core and the bulb toward the rind.
// [angle as a fraction of the half wedge, tip radius, bulb radius, half width]
const SACS = [[-.74,37,50.5,1.5],[-.45,31.5,51.5,1.7],[-.15,33.5,52,1.8],[.16,31,51.5,1.7],[.46,34,52,1.8],[.75,38.5,50.5,1.5],
  [-.6,43.5,47,1.1],[-.3,39,44.5,1.2],[.02,41,46.5,1.2],[.31,38.5,45,1.2],[.61,42.5,47,1.1]];
function sacs(i, push=0){
  const c=mid(i), [dx,dy]=off(i,push);
  return SACS.map(([o,a,b,w])=>{
    const t=c+o*(HA-.09), m=a+(b-a)*.55;
    return 'M'+P(t,a,dx,dy)+'C'+P(t-w/m,m,dx,dy)+' '+P(t-w/b,b+w*.9,dx,dy)+' '+P(t,b+w*.9,dx,dy)
      +'C'+P(t+w/b,b+w*.9,dx,dy)+' '+P(t+w/m,m,dx,dy)+' '+P(t,a,dx,dy)+'Z';
  }).join('');
}
// Wet shine hugging the outer shoulder of a segment.
const shine = (i,push=0) => { const c=mid(i), [dx,dy]=off(i,push), r=ROUT-3.4;
  return 'M'+P(c-HA*.64,r,dx,dy)+'A'+r+' '+r+' 0 0 1 '+P(c-HA*.3,r,dx,dy)+'M'+P(c-HA*.12,r,dx,dy)+'h.01'; };
const on = (op,i) => f('if(df(f)'+op+(i+1)+',1,0)');
const Grad = ({id,cx,cy,stops}) => <defs><radialGradient id={id} gradientUnits="userSpaceOnUse" cx={n2(cx)} cy={n2(cy)} r={ROUT}>
  {stops.map(([o,c])=><stop offset={o} stopColor={c}/>)}</radialGradient></defs>;

function Wedge({i}){
  const [dx,dy]=off(i,PUSH), [sx,sy]=off(i,PUSH+1.2);
  return <div style={box(0,0,168)}>
    {/* past: ripe and juicy */}
    <svg style={box(0,0,168)} viewBox="0 0 168 168" vis={on('>',i)}>
      <Grad id="gp" cx={CX} cy={CY} stops={[[.48,'#FFC056'],[.8,'#FF9A33'],[1,'#F9801F']]}/>
      <path fill="url(#gp)" d={wedgePath(i,RIN,ROUT)}/>
      <path fill="#FFE2A0" opacity=".62" d={sacs(i)}/>
      <path fill="none" stroke="#FFFFFF" strokeOpacity=".6" strokeWidth="1.5" strokeLinecap="round" d={shine(i)}/>
    </svg>
    {/* to come: pale, unripe */}
    <svg style={box(0,0,168)} viewBox="0 0 168 168" vis={on('<',i)}>
      <Grad id="gf" cx={CX} cy={CY} stops={[[.48,'#FFF6D6'],[.85,'#FFE4B4'],[1,'#FFD79C']]}/>
      <path fill="url(#gf)" stroke="#FFC388" strokeWidth="1" d={wedgePath(i,RIN+.5,ROUT-.5)}/>
      <path fill="#FFC98A" opacity=".5" d={sacs(i)}/>
    </svg>
    {/* today: pulled out of the slice, deepest colour, inked */}
    <svg style={box(0,0,168)} viewBox="0 0 168 168" vis={on('=',i)}>
      <Grad id={'gt'+i} cx={CX+dx} cy={CY+dy} stops={[[.48,'#FFB13B'],[.8,'#FF7B1C'],[1,'#F2600C']]}/>
      <path fill="#B9781F" opacity=".3" d={wedgePath(i,RIN,ROUT,PUSH+.2).replace(/(-?\d+\.\d\d) (-?\d+\.\d\d)/g,(m,x,y)=>n2(+x+1.6)+' '+n2(+y+2.4))}/>
      <path fill={'url(#gt'+i+')'} stroke={ink} strokeWidth="1.7" strokeLinejoin="round" d={wedgePath(i,RIN,ROUT,PUSH)}/>
      <path fill="#FFDD94" opacity=".72" d={sacs(i,PUSH)}/>
      <path fill="none" stroke="#FFFFFF" strokeOpacity=".7" strokeWidth="1.5" strokeLinecap="round" d={shine(i,PUSH)}/>
    </svg>
  </div>
}

export default function Citrus(){
  // zest pores: round dots sitting between the weekday initials
  const pores = seq(7).map(i=>[-.33,.0,.34].map((o,j)=>{const a=mid(i)+HA+o*HA*.95, r=RIND-5.6+(j%2?-2.2:1.6);
    return 'M'+P(a,r)+'h.01';}).join('')).join('');
  return <Widget className="relative overflow-hidden rounded-[28px]" style={{background:paper}} touch="open_calendar">
    <svg style={box(0,0,168)} viewBox="0 0 168 168">
      <defs>
        <radialGradient id="gpaper" gradientUnits="userSpaceOnUse" cx={CX} cy={CY} r="118">
          <stop offset=".55" stopColor="#FFFDE2"/><stop offset="1" stopColor="#FFF7B6"/></radialGradient>
        <radialGradient id="grind" gradientUnits="userSpaceOnUse" cx={CX-9} cy={CY-12} r={RIND+13}>
          <stop offset=".72" stopColor="#FFA447"/><stop offset=".9" stopColor="#FF8A2A"/><stop offset="1" stopColor="#EE7016"/></radialGradient>
        <radialGradient id="gpith" gradientUnits="userSpaceOnUse" cx={CX} cy={CY} r={PITH}>
          <stop offset=".8" stopColor="#FFFCEB"/><stop offset="1" stopColor="#FFEFC4"/></radialGradient>
      </defs>
      <rect x="0" y="0" width="168" height="168" fill="url(#gpaper)"/>
      {/* soft ground shadow, three feathered passes */}
      <circle cx={CX+3} cy={CY+5.5} r={RIND+3.4} fill="#D9B93C" opacity=".1"/>
      <circle cx={CX+2.6} cy={CY+4.6} r={RIND+1.6} fill="#D9B93C" opacity=".14"/>
      <circle cx={CX+2.2} cy={CY+3.6} r={RIND} fill="#CFA42E" opacity=".2"/>
      {/* little leaf tucked behind, then the stem */}
      <path fill="#6FB52C" d="M126.5 37C120 26 122 14 130.5 6.5C137 15 136.5 28 126.5 37Z"/>
      <path fill="none" stroke="#5A9A22" strokeWidth="1" strokeLinecap="round" d="M127.5 33C128 24 129 16 130.3 10"/>
      {/* rind */}
      <circle cx={CX} cy={CY} r={RIND} fill="url(#grind)"/>
      <circle cx={CX} cy={CY} r={RIND-.7} fill="none" stroke="#E0660F" strokeWidth="1.4"/>
      <path fill="none" stroke="#FFC27A" strokeOpacity=".75" strokeWidth="1.2" strokeLinecap="round" d={pores}/>
      {/* soft highlight on the rind's shoulder */}
      <path fill="#FFFFFF" opacity=".5" d={'M'+P(3.72,RIND-3)+'A'+(RIND-3)+' '+(RIND-3)+' 0 0 1 '+P(4.5,RIND-3)+'A1.6 1.6 0 0 1 '+P(4.5,RIND-6.2)+'A'+(RIND-5.2)+' '+(RIND-5.2)+' 0 0 0 '+P(3.72,RIND-5)+'A1 1 0 0 1 '+P(3.72,RIND-3)+'Z'}/>
      {/* pith */}
      <circle cx={CX} cy={CY} r={PITH+.9} fill="#F08A2C" opacity=".55"/>
      <circle cx={CX} cy={CY} r={PITH} fill="url(#gpith)"/>
    </svg>
    {seq(7).map(i=><Wedge i={i}/>)}
    <svg style={box(0,0,168)} viewBox="0 0 168 168">
      {/* core */}
      <circle cx={CX} cy={CY+.8} r={RIN-2.2} fill="#F2C987" opacity=".5"/>
      <circle cx={CX} cy={CY} r={RIN-2.6} fill="#FFFEF3"/>
      <circle cx={CX} cy={CY} r={RIN-2.6} fill="none" stroke="#FFDDA8" strokeWidth="1"/>
      {/* stem and the leaf that carries the weekday */}
      <path fill="none" stroke="#5E8F26" strokeWidth="2.6" strokeLinecap="round" d="M121.5 39.5C124 35 127 32.5 131 31.5"/>
      <path fill="#5E9A22" opacity=".35" d="M130.5 33.5C137 15 152 6.5 165.5 8.5C163.5 24 149.5 36.5 130.5 33.5Z"/>
      <path fill={green} stroke="#5A9422" strokeWidth="1.3" strokeLinejoin="round" d="M129.5 31.5C135 14 151 4.5 164.5 6C163 21.5 149 34.5 129.5 31.5Z"/>
      <path fill="#B5EA6A" d="M131.5 29.5C136.5 15 150.5 6.5 163 7.2C151 9 140 16.5 131.5 29.5Z"/>
      <path fill="none" stroke="#E9FBC2" strokeWidth="1.1" strokeLinecap="round" d="M134.5 24.5C137 18 141.5 13.5 147 10.5"/>
      <path fill="none" stroke="#5A9422" strokeWidth="1" strokeLinecap="round" d="M132 30L136.5 27.2M157.5 11.2L162 8"/>
    </svg>
    {/* rind initials, Mon at the top, clockwise; today's turns ink */}
    {seq(7).map(i=>{const [x,y]=P(mid(i),RIND-5.6).split(' ').map(Number);
      return <div className="text-center font-sans font-extrabold text-[7.5px] leading-[9px]" style={{...box(x-5,y-4.5,10,9),color:'#FFF8DE'}} colorExpr={f('if(df(f)='+(i+1)+',"#363422","#FFF8DE")')}>{'MTWTFSS'[i]}</div>})}
    {/* weekday on the leaf */}
    <div className="text-center font-sans font-extrabold text-[11px] leading-[14px]" style={{...box(132,11.5,30,14),color:ink}} rot="-37">{f('df("EEE")')}</div>
    {/* date */}
    <div className="text-center font-sans font-extrabold text-[26px] leading-[28px] tracking-tight" style={{...box(CX-19,CY-17.5,38,28),color:ink}} fit>{f('df(d)')}</div>
    <div className="text-center font-sans font-bold uppercase text-[7.5px] leading-[9px] tracking-wide" style={{...box(CX-15,CY+9,30,9),color:'#C2611A'}}>{f('df("MMM")')}</div>
  </Widget>
}
`,
  },
  {
    id: 'pop_ticket', name: 'Ticket', w: 336, h: 168, mode: 'jsx', css: '',
    desc: "A cinema ticket for your next calendar event, with the start time on the stub. Tap to open the calendar.",
    jsx: String.raw`
// Cinema Ticket: the next calendar event on the wide half, its start time on the stub.
const box = (x,y,w,h=w) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const paper='#FFF3D9', lead='#FF525F', teal='#50CFD4', ink='#3F2338';
const n = v => Math.round(v*10)/10;
const full = box(0,0,336,168);

// Ticket outline with a punched notch above and below the perforation at x=232.
const ticket = (dx,dy) => {
  const p = (x,y) => n(x+dx)+' '+n(y+dy);
  return 'M'+p(26,20)+'L'+p(223,20)+'C'+p(223,25)+' '+p(227,29)+' '+p(232,29)+'C'+p(237,29)+' '+p(241,25)+' '+p(241,20)+
    'L'+p(310,20)+'Q'+p(322,20)+' '+p(322,32)+'L'+p(322,136)+'Q'+p(322,148)+' '+p(310,148)+
    'L'+p(241,148)+'C'+p(241,143)+' '+p(237,139)+' '+p(232,139)+'C'+p(227,139)+' '+p(223,143)+' '+p(223,148)+
    'L'+p(26,148)+'Q'+p(14,148)+' '+p(14,136)+'L'+p(14,32)+'Q'+p(14,20)+' '+p(26,20)+'Z';
};
// A second ticket peeking out behind, tilted by rotating its corner points in JS (no SVG transforms).
const tilt = (x,y,a=-4.5) => { const r=a*Math.PI/180, cx=168, cy=84, X=x-cx, Y=y-cy; return n(cx+X*Math.cos(r)-Y*Math.sin(r))+' '+n(cy+X*Math.sin(r)+Y*Math.cos(r)); };
const back = 'M'+tilt(30,22)+'L'+tilt(306,22)+'Q'+tilt(320,22)+' '+tilt(320,36)+'L'+tilt(320,132)+'Q'+tilt(320,146)+' '+tilt(306,146)+'L'+tilt(30,146)+'Q'+tilt(16,146)+' '+tilt(16,132)+'L'+tilt(16,36)+'Q'+tilt(16,22)+' '+tilt(30,22)+'Z';
const band = 'M26 20L223 20C223 25 227 29 232 29L232 48L14 48L14 32Q14 20 26 20Z';
const star = (x,y,r) => 'M'+x+' '+(y-r)+'Q'+x+' '+y+' '+(x+r)+' '+y+'Q'+x+' '+y+' '+x+' '+(y+r)+'Q'+x+' '+y+' '+(x-r)+' '+y+'Q'+x+' '+y+' '+x+' '+(y-r)+'Z';
const bars = [3,1,2,1,1,3,1,2,2,1,3,1,1,2,1,3,1,2];

export default function Ticket(){
  let bx = 249;
  return <Widget className="relative overflow-hidden rounded-[28px]" style={{background:'linear-gradient(155deg,#FFF9EA,#FFE4D4)'}} touch="open_calendar">
    <svg style={full} viewBox="0 0 336 168">
      <defs>
        <linearGradient id="band" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stopColor="#F4455A"/><stop offset="1" stopColor="#D92C4C"/></linearGradient>
        <linearGradient id="stock" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#FFFDF6"/><stop offset="1" stopColor="#FFF1DA"/></linearGradient>
        <linearGradient id="back" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stopColor="#7DE1E3"/><stop offset="1" stopColor="#3DBAC2"/></linearGradient>
      </defs>
      <path d={star(20,12,6)} fill={lead} opacity=".8"/>
      <path d={star(322,158,5)} fill={teal}/>
      <circle cx="306" cy="160" r="2" fill={lead} opacity=".7"/>
      <path d={back} fill="url(#back)" stroke={ink} strokeWidth="2.4" strokeLinejoin="round"/>
      <path d={ticket(3,5)} fill={ink} opacity=".2"/>
      <path d={ticket(0,0)} fill="url(#stock)"/>
      <path d={band} fill="url(#band)"/>
      <path d="M14 48L232 48" stroke={ink} strokeWidth="2"/>
      <path d="M22 26.5L214 26.5" stroke="#FFFFFF" strokeWidth="1.6" strokeLinecap="round" opacity=".35"/>
      <path d={star(206,34,5.5)} fill="#FFE08A"/>
      {/* sprocket holes along the foot of the wide half */}
      {Array.from({length:11},(_,i)=><rect x={30+i*17.6} y="133" width="9" height="6.5" rx="2" fill="#F3DDBF"/>)}
      {/* perforation */}
      {Array.from({length:12},(_,i)=><circle cx="232" cy={37+i*8.6} r="1.5" fill={ink} opacity=".45"/>)}
      {/* stub */}
      <rect x="248" y="38" width="58" height="18" rx="9" fill={teal} stroke={ink} strokeWidth="2"/>
      {bars.map(w=>{ const x=bx; bx+=w+1.6; return <rect x={n(x)} y="108" width={w} height="26" fill={ink} opacity=".85"/>; })}
      <path d={ticket(0,0)} fill="none" stroke={ink} strokeWidth="2.6" strokeLinejoin="round"/>
      {/* location pin */}
      <path d="M36 114C31.6 114 28.5 117.2 28.5 121.2C28.5 126 36 132 36 132C36 132 43.500 126 43.500 121.2C43.500 117.2 40.400 114 36 114Z" fill={lead} stroke={ink} strokeWidth="1.8" strokeLinejoin="round" vis={f('if(ci(loc,0)="",0,1)')}/>
    </svg>
    <svg style={full} viewBox="0 0 336 168" vis={f('if(ci(loc,0)="",0,1)')}><circle cx="36" cy="121" r="2.4" fill="#FFFDF6"/></svg>

    <div className="font-bold uppercase text-[11px] leading-[18px]" style={{...box(28,25,90,18),color:'#FFF8E8',letterSpacing:'1.6px'}} fit="false">Next up</div>
    <div className="font-bold uppercase text-[11px] leading-[18px] text-right" style={{...box(104,25,92,18),color:'#FFF8E8',letterSpacing:'.8px'}} fit="false">{f('df("EEE d MMM")')}</div>
    <div className="font-extrabold text-[23px] leading-[27px] tracking-tight line-clamp-2" style={{...box(28,54,194,56),color:ink}} maxLines="2" fit="false">{f('if(ci(title,0)="","Nothing scheduled",ci(title,0))')}</div>
    <div className="font-semibold text-[12px] leading-[18px] truncate" style={{...box(48,112,170,18),color:'#77505F'}} fit="false">{f('ci(loc,0)')}</div>
    <div className="font-bold uppercase text-center text-[9px] leading-[18px]" style={{...box(248,38,58,18),color:ink,letterSpacing:'1.4px'}} fit="false">Starts</div>
    <div className="font-extrabold text-center text-[28px] leading-[38px] tracking-tight" style={{...box(238,61,78,38),color:ink}} fit>{f('if(ci(start,0)="","--:--",ci(start,0))')}</div>
  </Widget>
}
`,
  },
  {
    id: 'pop_noodles', name: 'Neon Noodles', w: 336, h: 168, mode: 'jsx', css: '',
    desc: "The weather over a bowl of neon ramen: temperature beside it, high and low on the bowl. Tap to refresh.",
    jsx: String.raw`
// Neon Noodles: weather over a ramen bowl. Temperature on quiet paper, high/low on the bowl, feels-like on the chopstick tag.
const box = (x,y,w,h=w) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const paper='#FFF6E6', lead='#FF4429', lime='#CCFF00', ink='#341432';
const full = box(0,0,336,168);

// Neon tube: soft halo, saturated stroke, narrow bright core.
function Tube({d, color, core, w=6}){
  return [
    <path d={d} fill="none" stroke={color} strokeWidth={w+7} strokeLinecap="round" strokeLinejoin="round" opacity=".16"/>,
    <path d={d} fill="none" stroke={color} strokeWidth={w} strokeLinecap="round" strokeLinejoin="round"/>,
    <path d={d} fill="none" stroke={core} strokeWidth={w*.32} strokeLinecap="round" strokeLinejoin="round"/>,
  ];
}
const RED = {color:lead, core:'#FFE1D6'}, LIME = {color:'#A4D900', core:'#F4FFB0'};

export default function Noodles(){
  return <Widget className="relative overflow-hidden rounded-[28px]" style={{background:'linear-gradient(160deg,#FFFAEF,#FFEBD2)'}} touch="refresh">
    <svg style={full} viewBox="0 0 336 168">
      <defs>
        <linearGradient id="bowl" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stopColor="#5A2A55"/><stop offset=".5" stopColor={ink}/><stop offset="1" stopColor="#220B22"/></linearGradient>
        <linearGradient id="broth" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stopColor="#FFC24A"/><stop offset="1" stopColor="#FF8A2B"/></linearGradient>
        <linearGradient id="stick" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stopColor="#E7A55C"/><stop offset="1" stopColor="#FFD9A0"/></linearGradient>
      </defs>
      {/* glow behind the bowl and a table line */}
      <circle cx="238" cy="92" r="88" fill="#FFD9B0" opacity=".45"/>
      <circle cx="238" cy="92" r="62" fill="#FFE7C6" opacity=".6"/>
      <ellipse cx="238" cy="157" rx="74" ry="5" fill={ink} opacity=".14"/>

      {/* steam, fixed decoration */}
      <Tube d="M196 62C188 52 204 46 196 34C191 27 198 22 200 18" {...LIME} w={4}/>
      <Tube d="M172 78C165 70 178 64 172 54" {...LIME} w={3.4}/>

      {/* bowl */}
      <rect x="212" y="146" width="52" height="12" rx="5" fill="#220B22"/>
      <path d="M154 96C154 134 188 152 238 152C288 152 322 134 322 96Z" fill="url(#bowl)"/>
      <path d="M163 121C174 139 202 147.500 238 147.500C274 147.500 302 139 313 121" fill="none" stroke={lead} strokeWidth="4.500" strokeLinecap="round"/>
      <path d="M163 121C174 139 202 147.500 238 147.500C274 147.500 302 139 313 121" fill="none" stroke="#FFC9BC" strokeWidth="1.2" strokeLinecap="round" opacity=".9"/>
      <path d="M162 104C164 116 170 126 180 134" fill="none" stroke="#FFFFFF" strokeWidth="3" strokeLinecap="round" opacity=".22"/>
      <ellipse cx="238" cy="96" rx="84" ry="11" fill="#4B2149"/>
      <ellipse cx="238" cy="96.500" rx="77" ry="8" fill="url(#broth)"/>

      {/* toppings peeking over the rim */}
      <ellipse cx="290" cy="92" rx="14" ry="9" fill="#FFFDF4" stroke={ink} strokeWidth="2"/>
      <circle cx="290" cy="92" r="5.200" fill="#FFA41C"/>
      <circle cx="288.400" cy="90.400" r="1.500" fill="#FFE7A8"/>
      <path d="M262 99L268 78L282 82L276 100Z" fill="#2E5F3C" stroke={ink} strokeWidth="2" strokeLinejoin="round"/>

      {/* noodles in the broth and lifted by the chopsticks */}
      <Tube d="M172 97C184 88 196 104 208 95C220 86 232 104 246 96" {...RED} w={5}/>
      <Tube d="M196 96C192 74 206 54 222 66" {...RED}/>
      <Tube d="M212 97C207 80 216 62 232 72" {...LIME}/>
      <Tube d="M252 97C257 84 251 70 240 78" {...RED}/>
      <Tube d="M236 98C240 88 236 78 228 80" {...LIME} w={5}/>

      {/* chopsticks */}
      <path d="M212 71L326 12" stroke={ink} strokeWidth="7" strokeLinecap="round"/>
      <path d="M212 71L326 12" stroke="url(#stick)" strokeWidth="4" strokeLinecap="round"/>
      <path d="M220 82L334 30" stroke={ink} strokeWidth="7" strokeLinecap="round"/>
      <path d="M220 82L334 30" stroke="url(#stick)" strokeWidth="4" strokeLinecap="round"/>
      <path d="M300 25.500L318 16.200" stroke={lead} strokeWidth="4" strokeLinecap="butt"/>
      <path d="M307 42.300L325 34" stroke={lead} strokeWidth="4" strokeLinecap="butt"/>

      {/* neon underline beneath the readings */}
      <Tube d="M24 140C36 132 44 148 56 140C68 132 76 148 88 140" {...RED} w={4}/>
    </svg>

    <div className="font-bold uppercase text-[11px] leading-[16px] truncate" style={{...box(22,20,128,16),color:'#C9301A',letterSpacing:'1.4px'}} fit="false">{f('li(city)')}</div>
    <div className="font-extrabold text-[58px] leading-[62px] tracking-tight" style={{...box(19,36,128,62),color:ink}} fit="false">{f('wi(temp)+"°"')}</div>
    <div className="font-bold text-[15px] leading-[20px] truncate" style={{...box(22,100,124,20),color:ink}} fit="false">{f('wi(cond)')}</div>
    <div className="font-semibold text-[11px] leading-[14px] truncate" style={{...box(22,119,124,14),color:'#7A4E64'}} fit="false">{f('"Feels "+wi(feels)+"°"')}</div>
    <div className="font-bold text-center text-[13px] leading-[18px]" style={{...box(188,123,100,18),color:'#FFF6E6',letterSpacing:'.4px'}} fit="false">{f('"H "+wi(max)+"°   L "+wi(min)+"°"')}</div>
  </Widget>
}
`,
  },
  {
    id: 'pop_mushroom', name: 'Mushroom Meadow', w: 168, h: 168, mode: 'jsx', css: '',
    desc: "Today's steps under a spotted mushroom. Five sprouts grow, one for each fifth of your step goal.",
    jsx: String.raw`
// Mushroom Meadow: today's steps under a spotted cap. Five sprouts grow, one per 20% of the step goal.
const box = (x,y,w,h=w) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const paper='#F6FFD9', lead='#FF6757', green='#7AC777', ink='#25352A';
const full = box(0,0,168,168);

const cap = 'M16 82C16 42 48 16 84 16C120 16 152 42 152 82C152 91 143 94 133 92C101 85 67 85 35 92C25 94 16 91 16 82Z';
const stem = 'M47 88C42 106 37 126 41 144C58 151 110 151 127 144C131 126 126 106 121 88Z';
const spots = [[112,50,17],[56,44,10],[84,28,6],[35,70,6],[82,66,7],[138,72,5]];
const sproutX = [20,52,84,116,148];
// Shrink the mushroom about its top centre: every path below is written at full size and mapped through tf().
const S=.86, X=x=>Math.round((84+(x-84)*S)*10)/10, Y=y=>Math.round((10+(y-16)*S)*10)/10;
const tf = d => { let i=0; return d.replace(/-?\d*\.?\d+/g, v => (i++%2 ? Y(+v) : X(+v))); };

function Sprout({x, i}){
  const y = 162 - (i%2)*3, on = 'hc(pct)>='+((i+1)*20);
  return [
    <svg style={full} viewBox="0 0 168 168" vis={f('if('+on+',1,0)')}>
      <path d={'M'+x+' '+y+'L'+x+' '+(y-11)} stroke={ink} strokeWidth="2.2" strokeLinecap="round"/>
      <path d={'M'+x+' '+(y-9)+'C'+(x-9)+' '+(y-10)+' '+(x-11)+' '+(y-17)+' '+(x-9)+' '+(y-19)+'C'+(x-3)+' '+(y-19)+' '+x+' '+(y-14)+' '+x+' '+(y-9)+'Z'} fill="#3FA35A" stroke={ink} strokeWidth="1.8" strokeLinejoin="round"/>
      <path d={'M'+x+' '+(y-10)+'C'+(x+9)+' '+(y-11)+' '+(x+12)+' '+(y-19)+' '+(x+10)+' '+(y-22)+'C'+(x+3)+' '+(y-22)+' '+x+' '+(y-16)+' '+x+' '+(y-10)+'Z'} fill="#57BD6B" stroke={ink} strokeWidth="1.8" strokeLinejoin="round"/>
    </svg>,
    <svg style={full} viewBox="0 0 168 168" vis={f('if('+on+',0,1)')}>
      <ellipse cx={x} cy={y-1} rx="4.500" ry="3" fill="#8C6A46" stroke={ink} strokeWidth="1.6"/>
    </svg>,
  ];
}

export default function Mushroom(){
  return <Widget className="relative overflow-hidden rounded-[28px]" style={{background:'linear-gradient(180deg,#FBFFEA,#E6F6C2)'}}>
    <svg style={full} viewBox="0 0 168 168">
      <defs>
        <linearGradient id="cap" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#FF8672"/><stop offset=".6" stopColor={lead}/><stop offset="1" stopColor="#E94A44"/></linearGradient>
        <linearGradient id="stem" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stopColor="#FFFDF2"/><stop offset=".7" stopColor="#FFF6DF"/><stop offset="1" stopColor="#F1DFBD"/></linearGradient>
        <linearGradient id="hill" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#B4E58F"/><stop offset="1" stopColor="#8BD07A"/></linearGradient>
      </defs>
      {/* sun glow and a far hill */}
      <circle cx="84" cy="62" r="72" fill="#FFFFFF" opacity=".55"/>
      <path d="M0 122C30 108 70 112 96 120C124 110 150 110 168 118L168 168L0 168Z" fill="#CDEEA6"/>
      <path d="M0 134C40 123 128 123 168 134L168 168L0 168Z" fill="url(#hill)"/>
      <ellipse cx="84" cy="127" rx="46" ry="4.500" fill={ink} opacity=".13"/>

      <path d={tf(stem)} fill="url(#stem)" stroke={ink} strokeWidth="2.6" strokeLinejoin="round"/>
      {/* gills */}
      <path d={tf("M33 91C66 84 102 84 135 91C118 101 50 101 33 91Z")} fill="#F7E3BD" stroke={ink} strokeWidth="2.4" strokeLinejoin="round"/>
      {[52,68,84,100,116].map(x=><path d={tf('M'+x+' '+(88+Math.abs(84-x)*.05)+'L'+(84+(x-84)*.86)+' '+(97.500-Math.abs(84-x)*.06))} stroke="#D9BE8D" strokeWidth="1.4" strokeLinecap="round"/>)}

      <path d={tf(cap)} fill="url(#cap)" stroke={ink} strokeWidth="2.6" strokeLinejoin="round"/>
      <path d={tf("M22 84C22 86 26 87.500 34 86C66 79 102 79 134 86C142 87.500 146 86 146 84")} fill="none" stroke="#C93A3C" strokeWidth="2.400" strokeLinecap="round" opacity=".55"/>
      {spots.map(([x,y,r])=>[
        <circle cx={X(x)} cy={Y(y)+1.2} r={r*S} fill="#D6413F" opacity=".5"/>,
        <circle cx={X(x)} cy={Y(y)} r={r*S} fill="#FFF8E8"/>,
      ])}
      <path d={tf("M27 62C31 44 44 31 60 25")} fill="none" stroke="#FFFFFF" strokeWidth="3" strokeLinecap="round" opacity=".55"/>
      <circle cx={X(67)} cy={Y(22.5)} r="1.500" fill="#FFFFFF" opacity=".6"/>
    </svg>
    {sproutX.map((x,i)=><Sprout x={x} i={i}/>)}

    <div className="font-extrabold text-center text-[10px] leading-[16px]" style={{...box(93,31,30,16),color:ink}} fit="false">{f('hc(pct)+"%"')}</div>
    <div className="font-extrabold text-center text-[24px] leading-[28px] tracking-tight" style={{...box(50,83,68,28),color:ink}} fit>{f('hc(steps)')}</div>
    <div className="font-bold uppercase text-center text-[9px] leading-[12px]" style={{...box(50,110,68,12),color:'#6B7A55',letterSpacing:'1.4px'}} fit="false">steps</div>
  </Widget>
}
`,
  },
  {
    id: 'pop_cat', name: 'Cat Window', w: 168, h: 168, mode: 'jsx', css: '',
    desc: "A cat on the windowsill with hours and minutes in the panes. It naps by day and wakes at night. Tap to open the clock.",
    jsx: String.raw`
// Cat Window: hours in the left pane, minutes in the right. The sky and the cat's eyes follow day and night.
const box = (x,y,w,h=w) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const paper='#FFF1DC', lead='#F78D36', peri='#8493FF', ink='#36203E';
const full = box(0,0,168,168);
const day=f('if(ai(isday)=0,0,1)'), night=f('if(ai(isday)=0,1,0)');
const star = (x,y,r) => 'M'+x+' '+(y-r)+'Q'+x+' '+y+' '+(x+r)+' '+y+'Q'+x+' '+y+' '+x+' '+(y+r)+'Q'+x+' '+y+' '+(x-r)+' '+y+'Q'+x+' '+y+' '+x+' '+(y-r)+'Z';

const body = 'M40 121C30 121 26 112 30 103C36 90 54 82 78 82C104 82 124 92 128 106C130 115 125 121 116 121Z';
const head = 'M30 104C24 92 30 80 42 77L41 66L51 74C56 73 61 73 66 75L77 67L75 80C83 87 84 99 76 107C66 115 40 115 30 104Z';
const tail = 'M120 113C142 112 157 124 156 140C155 153 143 161 130 160';

export default function CatWindow(){
  return <Widget className="relative overflow-hidden rounded-[28px]" style={{background:'linear-gradient(180deg,#FFF6E6,#FFE9CB)'}} touch="open_clock">
    <svg style={full} viewBox="0 0 168 168">
      {/* wallpaper stripes */}
      {[14,42,70,98,126,154].map(x=><rect x={x-5} y="0" width="10" height="168" fill="#FFE3BD" opacity=".5"/>)}
      {/* window frame */}
      <rect x="15" y="15" width="138" height="103" rx="13" fill={ink} opacity=".16"/>
      <rect x="13" y="10" width="142" height="104" rx="13" fill="#FFFDF6" stroke={ink} strokeWidth="2.6"/>
    </svg>

    {/* day sky */}
    <svg style={full} viewBox="0 0 168 168" vis={day}>
      <defs><linearGradient id="dsky" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#C9D3FF"/><stop offset="1" stopColor="#F1F3FF"/></linearGradient></defs>
      <rect x="21" y="18" width="60" height="88" rx="7" fill="url(#dsky)" stroke={ink} strokeWidth="2.2"/>
      <rect x="87" y="18" width="60" height="88" rx="7" fill="url(#dsky)" stroke={ink} strokeWidth="2.2"/>
      <circle cx="102" cy="68" r="9" fill="#FFE9A8" opacity=".7"/>
      <circle cx="102" cy="68" r="5.500" fill="#FFC53D"/>
      <path d="M118.0 73.0C118.0 69.7 121.0 67.5 124.0 68.5C125.5 65.0 131.0 65.0 132.5 68.5C136.0 68.0 138.5 70.5 138.0 73.5C138.0 75.0 137.0 76.0 135.5 76.0L120.5 76.0C119.0 76.0 118.0 75.0 118.0 73.0Z" fill="#FFFFFF"/>
    </svg>
    {/* night sky */}
    <svg style={full} viewBox="0 0 168 168" vis={night}>
      <defs><linearGradient id="nsky" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#2F2560"/><stop offset="1" stopColor="#6658C4"/></linearGradient></defs>
      <rect x="21" y="18" width="60" height="88" rx="7" fill="url(#nsky)" stroke={ink} strokeWidth="2.2"/>
      <rect x="87" y="18" width="60" height="88" rx="7" fill="url(#nsky)" stroke={ink} strokeWidth="2.2"/>
      <path d="M100.0 57.0C94.5 58.5 91.0 63.5 92.0 69.0C93.0 74.0 98.0 77.5 103.5 76.5C99.0 74.5 96.5 70.0 97.0 65.0C97.3 62.0 98.3 59.0 100.0 57.0Z" fill="#FFE9A8"/>
      <path d={star(30,70,3)} fill="#FFFFFF"/>
      <path d={star(68,64,2.6)} fill="#FFFFFF" opacity=".85"/>
      <path d={star(136,72,3.2)} fill="#FFE9A8"/>
      <circle cx="118" cy="76" r="1" fill="#FFFFFF"/>
      <circle cx="46" cy="66" r="1" fill="#FFFFFF"/>
    </svg>

    <div className="font-extrabold text-center text-[35px] leading-[40px] tracking-tight" style={{...box(21,24,60,40),color:ink}} colorExpr={f('if(ai(isday)=0,"#FFF6E6","#36203E")')} fit="false">{f('df("HH")')}</div>
    <div className="font-extrabold text-center text-[35px] leading-[40px] tracking-tight" style={{...box(87,24,60,40),color:ink}} colorExpr={f('if(ai(isday)=0,"#FFF6E6","#36203E")')} fit="false">{f('df("mm")')}</div>

    <svg style={full} viewBox="0 0 168 168">
      <defs>
        <linearGradient id="fur" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#FFA552"/><stop offset="1" stopColor="#F07F26"/></linearGradient>
        <linearGradient id="sill" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#FFFDF6"/><stop offset="1" stopColor="#F3DDBB"/></linearGradient>
      </defs>
      {/* sill */}
      <rect x="7" y="116" width="154" height="11" rx="5" fill={ink} opacity=".18"/>
      <rect x="5" y="112" width="158" height="11" rx="5.500" fill="url(#sill)" stroke={ink} strokeWidth="2.4"/>
      {/* tail hangs off the sill and curls around the date badge */}
      <path d={tail} fill="none" stroke={ink} strokeWidth="11.500" strokeLinecap="round"/>
      <path d={tail} fill="none" stroke="#F58A30" strokeWidth="6.500" strokeLinecap="round"/>
      <path d="M152 131L156.500 128M155 141L160 141M150 151L154 154.500" stroke="#C9601A" strokeWidth="2.200" strokeLinecap="round"/>
      <path d="M133.500 160C131 160 129 160 127.500 159.500" stroke="#FFF6E6" strokeWidth="7.500" strokeLinecap="round"/>
      {/* cat loaf */}
      <path d={body} fill="url(#fur)" stroke={ink} strokeWidth="2.6" strokeLinejoin="round"/>
      <path d="M92 84.500L94 93M104 86.500L105.500 95M115 91L115.500 99" stroke="#C9601A" strokeWidth="2.600" strokeLinecap="round"/>
      <path d="M58 121C62 114 72 112 80 116C84 118 86 121 86 121Z" fill="#FFF6E6" stroke={ink} strokeWidth="2.200" strokeLinejoin="round"/>
      <path d={head} fill="url(#fur)" stroke={ink} strokeWidth="2.600" strokeLinejoin="round"/>
      <path d="M43.500 70.500L44.500 76.500L48.500 74.500ZM73.500 71.500L72.500 77.500L68.500 76Z" fill="#FFC9B0"/>
      <path d="M49 79.500L49.500 84M55 78.500L55 83.500M61 79.500L60.500 84" stroke="#C9601A" strokeWidth="2.200" strokeLinecap="round"/>
      <path d="M45 103C48 108 62 108 66 103C62 99 49 99 45 103Z" fill="#FFF6E6"/>
      <path d="M53.500 98.500L57.500 98.500L55.500 101Z" fill="#E8607A" stroke={ink} strokeWidth="1.200" strokeLinejoin="round"/>
      <path d="M55.500 101C55.500 104 51.500 105 50 103M55.500 101C55.500 104 59.500 105 61 103" fill="none" stroke={ink} strokeWidth="1.600" strokeLinecap="round"/>
      <path d="M33 98L24 96M33 102L25 103.500M78 98L87 96M78 102L86 103.500" stroke={ink} strokeWidth="1.300" strokeLinecap="round" opacity=".7"/>
      <circle cx="38" cy="100" r="3.200" fill="#FF8FA0" opacity=".55"/>
      <circle cx="73" cy="100" r="3.200" fill="#FF8FA0" opacity=".55"/>
      {/* date badge */}
      <circle cx="131" cy="141" r="15.500" fill={ink} opacity=".16"/>
      <circle cx="130" cy="139" r="15" fill="#FFFDF6" stroke={ink} strokeWidth="2.400"/>
      <circle cx="130" cy="139" r="11.500" fill="none" stroke={peri} strokeWidth="2"/>
    </svg>
    {/* asleep by day, wide awake at night */}
    <svg style={full} viewBox="0 0 168 168" vis={day}>
      <path d="M40 92C42.500 95 46.500 95 49 92M62 92C64.500 95 68.500 95 71 92" fill="none" stroke={ink} strokeWidth="2.200" strokeLinecap="round"/>
    </svg>
    <svg style={full} viewBox="0 0 168 168" vis={night}>
      <ellipse cx="44.500" cy="91.500" rx="5" ry="5.500" fill="#D8F26A" stroke={ink} strokeWidth="1.800"/>
      <ellipse cx="66.500" cy="91.500" rx="5" ry="5.500" fill="#D8F26A" stroke={ink} strokeWidth="1.800"/>
      <ellipse cx="44.500" cy="91.500" rx="1.700" ry="4" fill={ink}/>
      <ellipse cx="66.500" cy="91.500" rx="1.700" ry="4" fill={ink}/>
      <circle cx="43" cy="89.500" r="1" fill="#FFFFFF"/>
      <circle cx="65" cy="89.500" r="1" fill="#FFFFFF"/>
    </svg>

    <div className="font-extrabold text-center text-[14px] leading-[18px]" style={{...box(118,130,24,18),color:ink}} fit="false">{f('df(d)')}</div>
    <div className="font-extrabold text-[15px] leading-[18px]" style={{...box(14,131,96,18),color:ink}} fit="false">{f('df("EEEE")')}</div>
    <div className="font-bold uppercase text-[10px] leading-[14px]" style={{...box(14,148,96,14),color:'#B5631F',letterSpacing:'1.4px'}} fit="false">{f('df("MMMM")')}</div>
  </Widget>
}
`,
  },
  {
    id: 'pop_groove_clock', name: 'Groove Clock', w: 336, h: 168, mode: 'jsx', css: GROOVE_CLOCK_CSS,
    desc: "Seventies poster numerals with a hard ink shadow and the date on a tilted ribbon. Transparent, made for the Groove Tape wallpaper. Tap to open the clock.",
    jsx: String.raw`
// Groove Clock: 70s poster numerals with an ink outline and a hard offset shadow; the date rides a tilted ribbon.
// Transparent on purpose: it belongs on the Groove Tape wallpaper's cream sky, and the outline keeps it readable elsewhere.
const box = (x,y,w,h=w) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const INK='#282039', ORANGE='#FF745A', MUSTARD='#FFC23D', PINK='#FF6FA5', TEAL='#54CBCD';
const star = (x,y,s) => 'M'+x+' '+(y-s)+'Q'+x+' '+y+' '+(x+s)+' '+y+'Q'+x+' '+y+' '+x+' '+(y+s)+'Q'+x+' '+y+' '+(x-s)+' '+y+'Q'+x+' '+y+' '+x+' '+(y-s)+'Z';
const TIME = f('df("H:mm")');

// Text boxes are exactly one natural line tall (ascent + descent), so Studio and Android put the baseline in the same place.
const SHRIK=[1.026,.432,.669], FRED=[.974,.236,.7];   // ascent, descent, cap height in em
const line = (x, capTop, w, size, [a,d,cap]) => box(x, capTop-(a-cap)*size, w, (a+d)*size);

// One size for 9:41, a smaller one for 23:58, so both fill the width without shrinking at runtime.
function Numerals({size, capTop, vis}) {
  const layer = (dx, dy, fill) => <div className="text-center font-normal" style={{...line(dx,capTop+dy,336,size,SHRIK), fontFamily:'Shrikhand', fontSize:size+'px', lineHeight:1.458, color:fill}} strokeColor={INK} strokeW="2.5" vis={vis}>{TIME}</div>;
  return [layer(3,3.5,INK), layer(6,7,INK), layer(0,0,ORANGE)];
}

export default function GrooveClock(){
  return <Widget className="relative" style={{background:"rgba(0,0,0,0.004)"}} touch="open_clock">
    <svg style={box(0,0,336,168)} viewBox="0 0 336 168">
      <path fill={PINK} d={star(16,18,10)}/>
      <path fill={TEAL} d={star(326,11,7)}/>
      <path fill={MUSTARD} d={star(316,132,11)}/>
      <path fill={ORANGE} d={star(26,136,7)}/>
    </svg>
    <Numerals size={116} capTop={21} vis={f('if(df(H)<10,1,0)')}/>
    <Numerals size={90} capTop={32} vis={f('if(df(H)<10,0,1)')}/>
    <div style={box(80,116,176,32)} rot="-4">
      <div className="rounded-full" style={{...box(2,5,172,27),background:INK}}/>
      <div className="rounded-full" style={{...box(0,0,176,30),background:MUSTARD,border:"3px solid "+INK}}/>
      <div className="text-center uppercase font-semibold" style={{...line(12,10,152,14,FRED), fontFamily:'Fredoka', fontSize:'14px', lineHeight:1.21, letterSpacing:'2px', color:INK}} fit>{f('df("EEE · d MMM")')}</div>
    </div>
  </Widget>
}
`,
  },
  {
    id: 'pop_groove_tape', name: 'Groove Tape', w: 336, h: 84, mode: 'jsx', css: GROOVE_TAPE_CSS,
    desc: "A cassette for your music. Tape winds from the left reel to the right as the song plays, and the orange button plays or pauses.",
    jsx: String.raw`
// Groove Tape: a cassette. Tape winds from the left reel to the right as the song plays; the hubs turn with it.
const box = (x,y,w,h=w) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const seq = n => Array.from({length:n},(_,i)=>i);
const n2 = v => (+v).toFixed(2);
const PAPER='#FFF0D9', INK='#282039', ORANGE='#FF745A', MUSTARD='#FFC23D', TEAL='#54CBCD', TAPE='#A6533F', GROOVE='#8A4232';
const circ = (x,y,r) => 'M'+n2(x-r)+' '+n2(y)+'A'+n2(r)+' '+n2(r)+' 0 1 0 '+n2(x+r)+' '+n2(y)+'A'+n2(r)+' '+n2(r)+' 0 1 0 '+n2(x-r)+' '+n2(y)+'Z';

// Reels: tape area is conserved, so radius follows the square root of progress. Unknown length rests at half.
const LX=41, RX=101, CY=39, RMIN=10, RMAX=19.5, STEPS=10;
const P = 'if(mi(len)="",50,mi(percent))';
const ringR = k => RMIN + (k+1)*(RMAX-RMIN)/STEPS;
const ringPct = k => { const r = ringR(k) - (RMAX-RMIN)/STEPS/2; return Math.round((r*r-RMIN*RMIN)*100/(RMAX*RMAX-RMIN*RMIN)); };
// Text boxes are exactly one natural line tall (ascent + descent), so Studio and Android put the baseline in the same place.
const line = (x, base, w, size, a, d) => box(x, base-a*size, w, (a+d)*size);
const HAS_ARTIST = f('if(mi(artist)="",0,1)'), NO_ARTIST = f('if(mi(artist)="",1,0)');

function Reel({cx, full}) {
  // full(k) is the formula that shows ring k
  return [
    ...seq(STEPS).reverse().map(k => <path fill={TAPE} stroke={GROOVE} strokeWidth="1" d={circ(cx,CY,ringR(k)-.5)} vis={full(k)}/>),
    <path fill={TAPE} stroke={GROOVE} strokeWidth="1" d={circ(cx,CY,RMIN-.5)}/>,
  ];
}
function Hub({cx}) {
  const tooth = a => { const c=Math.cos(a*Math.PI/180), s=Math.sin(a*Math.PI/180); return 'M'+n2(11+c*4)+' '+n2(11+s*4)+'L'+n2(11+c*8)+' '+n2(11+s*8); };
  return <div style={box(cx-11,CY-11,22)} rot={f('mi(percent)*10.8')}>
    <svg style={box(0,0,22)} viewBox="0 0 22 22">
      <path fill={PAPER} d={circ(11,11,8)}/>
      <path fill="none" stroke={INK} strokeWidth="2.4" strokeLinecap="round" d={tooth(-90)+tooth(30)+tooth(150)}/>
      <path fill={INK} d={circ(11,11,2.8)}/>
    </svg>
  </div>;
}

export default function GrooveTape(){
  const title = {fontFamily:"Shrikhand", color:INK};
  return <Widget className="relative" style={{background:"rgba(0,0,0,0.004)"}}>
    <svg style={box(0,0,336,84)} viewBox="0 0 336 84">
      {/* shell with a hard ink shadow, like the clock numerals */}
      <rect x="4" y="7" width="330.5" height="75.5" rx="16" fill={INK}/>
      <rect x="1.5" y="1.5" width="330" height="75" rx="15" fill={PAPER} stroke={INK} strokeWidth="3"/>
      <path fill={INK} d={circ(11.5,11.5,2.2)+circ(321.5,11.5,2.2)+circ(11.5,66.5,2.2)+circ(321.5,66.5,2.2)}/>
      {/* window */}
      <rect x="15" y="13" width="112" height="52" rx="26" fill={INK}/>
      <Reel cx={LX} full={k => f('if('+P+'<='+(100-ringPct(k))+',1,0)')}/>
      <Reel cx={RX} full={k => f('if('+P+'>='+ringPct(k)+',1,0)')}/>
      <path fill="none" stroke={PAPER} strokeWidth="2" strokeLinecap="round" opacity=".3" d="M58 19.5H84"/>
      {/* label stripes */}
      <rect x="138" y="56" width="122" height="3.6" fill={ORANGE}/>
      <rect x="138" y="61.2" width="122" height="3.6" fill={MUSTARD}/>
      <rect x="138" y="66.4" width="122" height="3.6" fill={TEAL}/>
      {/* button */}
      <path fill={INK} d={circ(298,42,25.5)}/>
      <path fill={ORANGE} stroke={INK} strokeWidth="3" d={circ(298,38.5,24)}/>
    </svg>
    <Hub cx={LX}/><Hub cx={RX}/>
    <div className="truncate font-normal text-[16.5px] leading-[24px]" style={{...line(138,25,126,16.5,1.026,.432),...title}} vis={HAS_ARTIST}>{f('mi(title)')}</div>
    <div className="truncate font-semibold text-[13px] leading-[16px]" style={{...line(138,45.5,126,13,.974,.236), fontFamily:'Fredoka', color:'#5A4560'}} vis={HAS_ARTIST}>{f('mi(artist)')}</div>
    <div className="truncate font-normal text-[16.5px] leading-[24px]" style={{...line(138,35,126,16.5,1.026,.432),...title}} vis={NO_ARTIST}>{f('mi(title)')}</div>
    <div style={box(266,0,66,78)} touch="media:toggle|haptic">
      <svg style={box(20,26.5,24)} viewBox="0 0 24 24" vis={f('if(mi(playing)=1,0,1)')}><path fill={PAPER} stroke={PAPER} strokeWidth="2" strokeLinejoin="round" d="M8 5.5L19 12L8 18.5Z"/></svg>
      <svg style={box(20,26.5,24)} viewBox="0 0 24 24" vis={f('mi(playing)')}><path fill={PAPER} d="M6 4.5H10.4V19.5H6ZM13.6 4.5H18V19.5H13.6Z"/></svg>
    </div>
  </Widget>
}
`,
  },
  {
    id: 'pop_groove_wallpaper', name: 'Groove Tape Wallpaper', w: 360, h: 780, kind: 'wallpaper', mode: 'jsx', css: '',
    desc: "A live wallpaper: an outlined rainbow rising from a plum ground into a cream sky of sparkles that drift as you swipe and fade in when you unlock. Pairs with Groove Clock and Groove Tape.",
    jsx: String.raw`
// Groove Tape wallpaper: an outlined rainbow rising from a plum ground into a cream sky of sparkles.
// The sky is kept quiet so the clock and cassette read wherever the launcher puts them.
const W=360, H=780, CX=180, BASE=566;
const INK='#282039', PAPER='#FFF0D9', TEAL='#54CBCD', MUSTARD='#FFC23D', ORANGE='#FF745A', PINK='#FF6FA5', PLUM='#3B1F3A', STRIPE='#4F2A4D';
const star = (x,y,s) => 'M'+x+' '+(y-s)+'Q'+x+' '+y+' '+(x+s)+' '+y+'Q'+x+' '+y+' '+x+' '+(y+s)+'Q'+x+' '+y+' '+(x-s)+' '+y+'Q'+x+' '+y+' '+x+' '+(y-s)+'Z';
const half = r => 'M'+(CX-r)+' '+(BASE+40)+'V'+BASE+'A'+r+' '+r+' 0 0 1 '+(CX+r)+' '+BASE+'V'+(BASE+40)+'Z';
const wave = y => 'M-30 '+y+'Q15 '+(y-18)+' 60 '+y+'T150 '+y+'T240 '+y+'T330 '+y+'T420 '+y;
const BANDS=[[200,TEAL],[174,MUSTARD],[148,ORANGE],[122,PINK],[96,PAPER]];
const Art = ({children, ...p}) => <svg className="absolute inset-0 w-full h-full" viewBox={"0 0 "+W+" "+H} {...p}>{children}</svg>;
const stars = (list) => list.map(([x,y,s,c]) => <path fill={c} d={star(x,y,s)}/>);

export default function GrooveWallpaper(){
  return <Widget className="relative overflow-hidden bg-[linear-gradient(180deg,#FFF3E0_0%,#FFF0D9_55%,#FFE6CC_100%)]" texture="grain" textureAlpha={0.04} name="Groove Tape">
    {/* two sparkle depths drift as you change pages and fade in on unlock; no loop, so the wallpaper draws nothing while idle */}
    <Art name="Sparkles A" anim="bg_scroll:scroll:18; unlock:fade_in:100">
      {stars([[42,96,13,PINK],[316,212,15,MUSTARD],[70,330,8,MUSTARD],[250,300,5,TEAL],[150,40,5,ORANGE]])}
    </Art>
    <Art name="Sparkles B" anim="bg_scroll:scroll:30; unlock:fade_in:60">
      {stars([[318,82,10,TEAL],[50,218,9,ORANGE],[290,322,7,PINK],[118,268,4,PINK],[226,128,4,MUSTARD]])}
    </Art>
    <Art name="Rainbow">
      {BANDS.map(([r,c]) => <path fill={c} stroke={INK} strokeWidth="3" strokeLinejoin="round" d={half(r)}/>)}
      <path fill={MUSTARD} d={star(180,500,14)}/>
      <path fill={PINK} d={star(148,516,6)}/>
      <path fill={TEAL} d={star(214,508,8)}/>
    </Art>
    <Art name="Ground">
      <path fill={PLUM} d={wave(BASE)+'V'+(H+10)+'H-30Z'}/>
      <path fill="none" stroke={INK} strokeWidth="3" d={wave(BASE)}/>
      <path fill="none" stroke={STRIPE} strokeWidth="10" strokeLinecap="round" d={wave(624)+wave(712)}/>
      <path fill="none" stroke={STRIPE} strokeWidth="4" strokeLinecap="round" d={wave(648)+wave(736)}/>
      <path fill="#6A3A66" d={star(38,596,5)+star(322,668,6)+star(96,690,4)+star(262,604,4)+star(200,756,5)}/>
    </Art>
  </Widget>
}
`,
  },
];
