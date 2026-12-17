import type { JsxPreset } from './jsx-presets.ts';

const geometry = `
const box = (x,y,w,h=w) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const seq = n => Array.from({length:n},(_,i)=>i);
const polar = (a,r,c=168) => [c+Math.cos(a)*r,c+Math.sin(a)*r].map(x=>x.toFixed(2)).join(' ');
const tau = 2*Math.PI;
`;

export const KINETIC_PRESETS: JsxPreset[] = [
  {
    id: 'silk_clock', name: 'Silk', w: 336, h: 336, mode: 'jsx', css: '',
    desc: 'Two rings of silk petals turn with the hour and minute. Tap to open the clock.',
    jsx: geometry + `
// Draw each petal as a loop of cubic curves, grouped by ink colour.
function Bloom({count, radius, twist, inks, angle}) {
  return <div style={box(0,0,336)} rot={angle}>
    <svg style={box(0,0,336)} viewBox="0 0 336 336">
      {inks.map((ink,k)=><path fill="none" stroke={ink} strokeWidth="0.85" d={
        seq(count).map(i=>{
          const a = tau*(i+k/inks.length)/count;
          const r = radius-23*(1-Math.cos(tau*k/inks.length));
          return 'M'+polar(a,74)+'C'+polar(a-twist,112)+' '+polar(a-.32,r)+' '+polar(a,r)+
            'C'+polar(a+.32,r)+' '+polar(a+twist,112)+' '+polar(a,74);
        }).join('')
      }/>)}
    </svg>
  </div>
}
export default function Silk(){
  return <Widget className="relative overflow-hidden rounded-[38px]" style={{background:'#FFF6EB'}} texture="grain" textureAlpha={0.025} touch="open_clock">
    <Bloom count={12} radius={160} twist={.74} inks={['#C02146','#D4204D','#E62B46','#EF4140','#FA6734','#FF9534','#FFB236','#FF9534','#FA6734','#EF4140','#E62B46','#D4204D']} angle={f('df(m)*6')}/>
    <Bloom count={9} radius={119} twist={.45} inks={['#891449','#AA164F','#E4294A','#FF7435','#FFA53E','#FF7435','#E4294A','#AA164F']} angle={f('df(H)*30+df(m)/2')}/>
    <svg style={box(0,0,336)} viewBox="0 0 336 336">
      <path d={seq(60).map(i=>'M'+polar(i*tau/60,i%5?68:65)+'L'+polar(i*tau/60,71)).join('')} stroke="#9C3440" strokeWidth="1.1" fill="none"/>
    </svg>
    <div className="font-serif text-center text-[42px] leading-[50px] tracking-tight" style={{...box(108,143,120,50),color:'#62203A'}} fit>{f('df("HH:mm")')}</div>
    <div className="font-mono text-center uppercase text-[10px] font-bold" style={{...box(122,126,92,14),color:'#BB3248'}}>{f('df("EEE")')}</div>
    <div className="font-serif italic text-center text-[13px]" style={{...box(120,195,96,17),color:'#A72D46'}}>{f('df("d MMM")')}</div>
  </Widget>
}
`,
  },
  {
    id: 'volt_city', name: 'Volt', w: 336, h: 168, mode: 'jsx', css: '',
    desc: 'A miniature skyline with 25 towers. Each four percent of battery lights another roof.',
    jsx: geometry + `
export default function Volt(){
  return <Widget className="relative overflow-hidden rounded-[26px]" style={{background:'linear-gradient(140deg,#F2FAFF,#BAE2FF)'}}>
    <div className="text-[12px] font-semibold" style={{...box(20,18,110,18),color:'#1847B6'}}>{f('if(bi(charging)=1,"Charging","Battery")')}</div>
    <div className="text-[50px] leading-[58px] font-bold tracking-tight" style={{...box(17,33,114,60),color:'#102C79'}} fit>{f('bi(level)+"%"')}</div>
    {seq(25).map(i=><div style={{...box(21+i%5*17,108+Math.floor(i/5)*7,14,4),background:'#B1CDEA'}} bgExpr={f('if(bi(level)>'+i*4+',"#214FE3","#AEC9E5")')}/>)}
    {seq(25).map(i=>{
      const u=i%5,v=Math.floor(i/5), x=213+20*(u-v), y=69+10*(u+v);
      const h=[14,28,42,23,10,22,46,63,39,16,18,33,53,28,13,9,26,37,17,9,5,12,22,10,5][i];
      const on='bi(level)>'+i*4;
      return <div style={box(x-19,y-h-9,38,h+19)} yExpr={f('if('+on+','+(y-h-9)+','+(y-12)+')')}>
        <svg viewBox="0 0 38 82" style={box(0,0,38,82)} vis={f('if('+on+',1,0)')}>
          <path fill="#376CFF" d={'M0 9L19 18V'+(18+h)+'L0 '+(9+h)+'Z'}/>
          <path fill="#13299E" d={'M19 18L38 9V'+(9+h)+'L19 '+(18+h)+'Z'}/>
          <path fill={i%6===0?'#C4FF67':'#79DFFF'} d="M0 9L19 0L38 9L19 18Z"/>
          <path fill="none" stroke="#95F4FF" strokeWidth="1.3" d={seq(Math.floor(h/5)).map(j=>'M3 '+(15+j*5)+'l11 5').join('') || 'M0 0L0 0'}/>
        </svg>
        <svg viewBox="0 0 38 20" style={box(0,0,38,20)} vis={f('if('+on+',0,1)')}>
          <path fill="#94BBE2" d="M0 9L19 0L38 9V11L19 20L0 11Z"/>
          <path fill="#E6F4FF" d="M0 9L19 0L38 9L19 18Z"/>
        </svg>
      </div>
    })}
  </Widget>
}
`,
  },
  {
    id: 'side_a', name: 'Side A', w: 336, h: 196, mode: 'jsx', css: '',
    desc: 'A strawberry cassette that winds with playback. Tap the transport keys to change tracks or pause.',
    jsx: geometry + `
const ink='#461C38';
function Reel({x,left}){
  return <div style={box(x-34,54,68)}>
    {seq(12).map(i=><div className="rounded-full" style={{...box(2+i*1.4,2+i*1.4,64-i*2.8),background:i%2?'#532D40':'#381F33'}}
      vis={f('if('+(left?'100-mi(percent)':'mi(percent)')+'>='+(11-i)*8+',1,0)')}/>)}
    <div className="rounded-full" style={{...box(20,20,28),background:'#FFF1CB'}} rot={f('mi(percent)*18')}>
      <svg style={box(0,0,28)} viewBox="0 0 28 28">
        <path stroke={ink} strokeWidth="4" fill="none" d={seq(6).map(i=>'M'+polar(i*tau/6,7,14)+'L'+polar(i*tau/6,11,14)).join('')}/>
      </svg>
      <div className="rounded-full" style={{...box(9,9,10),background:ink}}/>
    </div>
  </div>
}
export default function Tape(){
  return <Widget className="relative overflow-hidden rounded-[20px]" style={{background:'linear-gradient(170deg,#FFABB4,#FF676A 60%,#F54D57)',border:'2px solid #C63850'}} texture="grain" textureAlpha={.04}>
    <div className="rounded-[11px]" style={{...box(17,11,298,128),background:'#FFF3D7',border:'2px solid #571D39'}}/>
    {['#FFCB43','#FF873D','#FA4059','#AD2461'].map((c,i)=><div style={{...box(19,62+i*15,294,15),background:c}}/>)}
    <div className="text-[23px] font-bold text-center rounded-[5px]" style={{...box(27,20,30,31),background:ink,color:'#FFF3D7'}}>A</div>
    <div className="font-serif italic text-[21px] leading-[24px] font-bold truncate" style={{...box(67,16,234,25),color:ink}}>{f('if(mi(title)="","Mixtape",mi(title))')}</div>
    <div className="font-mono text-[10px] uppercase truncate" style={{...box(68,41,230,14),color:ink}}>{f('if(mi(artist)="","Press play",mi(artist))')}</div>
    <div className="rounded-full" style={{...box(61,53,210,70),background:'#29192B'}}/>
    <div className="rounded-full" style={{...box(65,57,202,62),background:'#9D5260'}}/>
    <Reel x={97} left={true}/><Reel x={235} left={false}/>
    <div className="rounded-[4px] text-center font-mono font-bold text-[13px] leading-[24px]" style={{...box(135,76,62,24),background:'#FFE4A6',color:ink}}>{f('mi(pos)')}</div>
    {seq(11).map(i=><div style={{...box(136+i*6,104,1,i%5?3:6),background:'#FFE4A6'}}/>)}
    {[[10,10],[322,10],[10,182],[322,182]].map(([x,y])=><div className="rounded-full" style={{...box(x-5,y-5,10),background:ink}}>
      <div style={{...box(2,4,6,2),background:'#FFF1D6'}} rot="45"/>
    </div>)}
    {['prev','toggle','next'].map((key,i)=><div className="rounded-[6px]" touch={'media:'+key+'|haptic'} style={{...box(64+i*69,145,66,39),background:'linear-gradient(180deg,#FFF5DE,#FFD1A0)',boxShadow:'0 3px 0 #882141'}}>
      <svg style={box(23,10,20)} viewBox="0 0 20 20" vis={i===1?f('if(mi(playing)=1,0,1)'):'1'}>
        <path fill={ink} d={['M2 3H5V17H2ZM5 10L17 3V17Z','M4 2L18 10L4 18Z','M18 3H15V17H18ZM15 10L3 3V17Z'][i]}/>
      </svg>
      {i===1?<svg style={box(23,10,20)} viewBox="0 0 20 20" vis={f('mi(playing)')}><path fill={ink} d="M4 3H8V17H4ZM12 3H16V17H12Z"/></svg>:null}
    </div>)}
  </Widget>
}
`,
  },
];
