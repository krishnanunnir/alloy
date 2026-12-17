import { iconPalettes, type IconPalette } from './icon-palettes.ts';

export const scenes = ['Stillwater','Petal press','Silk dunes'] as const;
export interface Recipe {
  scene: typeof scenes[number];
  palette: IconPalette;
  seed: number;
  horizon: number;
  ratio: number;
}

function mix(a:string,b:string,t:number) {
  return '#'+[1,3,5].map(i=>Math.round(parseInt(a.slice(i,i+2),16)*(1-t)+parseInt(b.slice(i,i+2),16)*t).toString(16).padStart(2,'0')).join('');
}
export const defaults = Object.freeze({
  scene: scenes[0], palette: 'Dusk', seed: 812, horizon: .53, ratio: 19.5 / 9,
  overlay: false, finish: 'porcelain', radius: 30, weight: 2,
} as const);

export function resolveRecipe(options: Partial<Recipe> = {}): Recipe {
  const { scene, palette, seed, horizon, ratio } = options;
  return {
    scene: scene && scenes.includes(scene) ? scene : defaults.scene,
    palette: palette && Object.hasOwn(iconPalettes, palette) ? palette : defaults.palette,
    seed: typeof seed === 'number' && Number.isInteger(seed) && seed >= 0 && seed <= 999999 ? seed : defaults.seed,
    horizon: typeof horizon === 'number' && horizon >= .38 && horizon <= .66 ? horizon : defaults.horizon,
    ratio: typeof ratio === 'number' && ratio >= 16/9 && ratio <= 20/9 ? ratio : defaults.ratio,
  };
}

export function renderWallpaper(options: Partial<Recipe> = {}) {
  const { scene, palette, seed, horizon, ratio } = resolveRecipe(options);
  const colors=iconPalettes[palette];
  const h=Math.round(360*ratio), y=Math.round(h*horizon);
  let state=seed>>>0;
  const rand=()=>((state=Math.imul(1664525,state)+1013904223>>>0)/4294967296);
  const n=(x:number)=>Math.round(x*10)/10;
  const paper='#fff3d8', white='#fffced', night='#19192f';
  const [a,b,c,d]=colors;
  const deep=mix(a,night,.62);
  const paths:string[]=[], defs:string[]=[];
  function gradient(name:string,stops:string[],x=0) {
    defs.push(`<linearGradient id="${name}" x2="${x}" y2="1">${stops.map((color,i)=>`<stop offset="${i/(stops.length-1)}" stop-color="${color}"/>`).join('')}</linearGradient>`);
    return 'url(#'+name+')';
  }
  const path=(shape:string,fill:string,alpha=1)=>paths.push(`<path d="${shape}" fill="${fill}" opacity="${alpha}"/>`);
  const rect=(top:number,fill:string)=>path(`M0 ${top}H360V${h}H0Z`,fill);
  const dot=(x:number,y:number,r:number,fill:string,alpha=1)=>paths.push(`<circle cx="${n(x)}" cy="${n(y)}" r="${n(r)}" fill="${fill}" opacity="${alpha}"/>`);
  if(scene==='Stillwater'){
    for(let i=0;i<4;i++)rand();
    const x=n(86+rand()*188), sunY=y-158+rand()*28;
    rect(0,gradient('sky',[mix(c,paper,.28),mix(b,paper,.53),mix(paper,d,.19),paper,paper]));
    for(let i=0;i<26;i++){
      const u=n(rand()*390-30),v=n(rand()*(y-75)),w=n(rand()*84+10);
      path(`M${u} ${v}q${w*.4} -4 ${w} -1q${-w*.4} 2 ${-w} 1`,white,.21);
    }
    for(const r of [86,65,48,37])dot(x,sunY,r,white,r===37?.98:.14);
    for(let i=0;i<5;i++){
      const u=n((x>180?65:243)+i*13),v=n(sunY-36+Math.sin(i)*10);
      paths.push(`<path d="M${u} ${v}q4 -1 6 3q2 -5 7 -6" fill="none" stroke="${deep}" stroke-width="1.2" stroke-linecap="round"/>`);
    }
    function ridge(k:number) {
      const phase=rand()*6,side=k%2?1:-1;
      const pts=[];
      for(let i=0;i<=360;i+=3){
        const slope=(i-180)/180*side;
        const height=(4-k)*16+9+(1+slope)*22+Math.sin(i/55+phase)*13+Math.sin(i/19+phase)*3+rand()*3;
        pts.push([i,n(y-height)]);
      }
      const shape='M'+pts.join('L')+'L360 '+y+'H0Z';
      const color=[mix(d,paper,.5),mix(b,paper,.24),mix(a,c,.5),mix(a,night,.19),mix(a,night,.44)][k];
      path(shape,gradient('hill'+k,[color,mix(color,paper,.34)]));
    }
    for(let i=0;i<5;i++)ridge(i);
    rect(y,gradient('lake',[mix(paper,c,.18),mix(c,paper,.42),mix(a,night,.12),deep]));
    for(let i=0;i<180;i++){
      const distance=rand()**1.65, v=n(y+distance*(h-y)), shine=i%3===0;
      const u=n(shine?x+(rand()-.5)*(28+distance*100):rand()*360);
      const w=n(2+rand()*24);
      path(`M${u} ${v}l${w} -.7l${-w*.7} ${n(1+distance*2)}Z`,white,shine?.71:.28);
    }
    for(let k=0;k<3;k++){
      const flip=k%2, base=y+28+k*54, end=145+rand()*115;
      const bank=(u:number)=>base+u*.29+Math.sin(u/32)*6+Math.sin(u/12)*2;
      const pos=(u:number)=>n(flip?360-u:u);
      let line='';
      for(let u=0;u<end;u+=2){
        const v=n(bank(u)),ht=n((1-u/end)*(15+rand()*(22+k*25))+3);
        line+=(u?'L':'M')+pos(u)+' '+v;
        if(rand()<.72){
          const w=ht*.16;
          let tree=`M${pos(u)} ${v-ht}`;
          for(let j=1;j<5;j++)tree+=`L${pos(u+w*j/4)} ${n(v-ht+j*ht/4)}L${pos(u+w*j/9)} ${n(v-ht+j*ht/4)}`;
          for(let j=4;j>0;j--)tree+=`L${pos(u-w*j/4)} ${n(v-ht+j*ht/4)}L${pos(u-w*j/10)} ${n(v-ht+(j-1)*ht/4)}`;
          path(tree+'Z',mix(deep,b,.28-k*.13));
        }
      }
      let shore='';
      for(let j=0;j<=18;j++){
        const t=j/18;
        shore+='L'+pos(end*(1-t))+' '+n(bank(end)+t*12+Math.sin(t*10)*2+rand()*1.5);
      }
      path(line+shore+'Z',mix(deep,b,.28-k*.13));
      for(let j=0;j<9;j++){
        const u=pos(rand()*end),v=n(bank(end)+11+rand()*11);
        path(`M${u} ${v}h${n(4+rand()*24)}l-5 .8Z`,deep,.33);
      }
    }
    path(`M0 ${h-94}Q130 ${h-139} 360 ${h-42}V${h}H0Z`,deep,.53);
  } else if(scene==='Petal press'){
    rect(0,mix(paper,d,.17));
    const blooms=[[40,y-155,105],[334,y-95,127],[143,y+47,114],[8,y+180,95],[307,y+203,121],[123,y+329,141],[345,y+422,148]];
    blooms.forEach(([cx,cy,r],i)=>{
      const count=7+Math.floor(rand()*6),angle=rand()*55,fill=colors[i%colors.length];
      for(let j=0;j<count;j++)paths.push(`<ellipse cx="${cx}" cy="${cy-r*.54}" rx="${r*2.1/count}" ry="${r*.55}" transform="rotate(${n(angle+j*360/count)} ${cx} ${cy})" fill="${fill}"/>`);
      dot(cx,cy,r*.29,i%2?deep:white);
      for(let j=0;j<38;j++){
        const t=j*2.4,rad=Math.sqrt(j)*r*.039;
        dot(cx+Math.cos(t)*rad,cy+Math.sin(t)*rad,r*.014,i%2?paper:deep);
      }
    });
  } else {
    rect(0,gradient('sky',[mix(c,paper,.23),paper,mix(b,paper,.33)]));
    dot(80+rand()*200,y-108,59,white,.9);
    for(let i=0;i<9;i++){
      const top=n(y-96+i*(h-y+90)/9),s=i%2?1:-1, lift=n((70+rand()*175)*s);
      const shape=`M-5 ${top-lift*.45}C120 ${top+lift} 245 ${top-lift} 365 ${top+lift*.35}`;
      const base=colors[i%colors.length];
      path(shape+`V${h+150}H-5Z`,gradient('wave'+i,[mix(base,paper,.36),mix(base,deep,.38),deep],i%2?.6:0));
      for(let j=0;j<10;j++) paths.push(`<path d="${shape}" transform="translate(0 ${j*3})" fill="none" stroke="${paper}" stroke-width=".6" opacity="${.55-j*.05}"/>`);
    }
  }
  return `<svg xmlns="http://www.w3.org/2000/svg" width="1440" height="${h*4}" viewBox="0 0 360 ${h}"><defs>${defs.join('')}</defs>${paths.join('')}</svg>`;
}
