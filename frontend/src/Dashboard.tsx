import {useState,useId} from 'react';

const paths = {
 menu:'M3 4h18v16H3z M9 4v16 M5.5 8h1 M5.5 12h1',
 card:'M2 5h20v14H2z M2 10h20 M6 15h4',
 bank:'M2 9l10-6 10 6H2z M5 12v6 M12 12v6 M19 12v6 M2 21h20',
 chart:'M4 19V9 M11 19V4 M18 19v-7',
 cards:'M3 7h15v13H3z M6 4h15v13 M3 12h15',
 refresh:'M20 10a8 8 0 1 0-1 7 M20 4v6h-6',
 search:'M17 10a7 7 0 1 1-14 0 7 7 0 1 1 14 0 M15 15l6 6',
 check:'M3 12l6 6L21 6'
};
export function Icon({name}:{name:keyof typeof paths}){
 return <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={paths[name]}/></svg>
}

type Movement={date:string;amount:number|null;currency:string};
export function Activity({rows,currency,card}:{rows:Movement[];currency:string;card:boolean}){
 const id=useId();
 const [hover,setHover]=useState<number|null>(null);
 const days=new Map<string,number>();
 for(const row of rows){
  if(row.amount==null||row.currency!==currency)return null;
  days.set(row.date,(days.get(row.date)??0)+row.amount);
 }
 const data=[...days].sort(([a],[b])=>a.localeCompare(b));
 if(!data.length)return null;
 const values=data.map(([,v])=>v);
 const low=Math.min(0,...values), high=Math.max(0,...values);
 const x=(i:number)=>data.length===1?300:8+584*i/(data.length-1);
 const y=(v:number)=>144-130*(v-low)/(high-low||1);
 const line=values.map((v,i)=>(i?'L':'M')+x(i)+' '+y(v)).join(' ');
 const index=Math.min(hover??data.length-1,data.length-1);
 const day=(i:number)=>data[i][0].slice(5,10).split('-').reverse().join('/');
 const amount=new Intl.NumberFormat('pt-BR',{style:'currency',currency}).format(values[index]);
 return <section className="activity"><div className="chart-head"><h2>{card?'Compras e estornos por dia':'Fluxo líquido por dia'}</h2><output>{day(index)} · {amount}</output></div>
 <svg viewBox="0 0 600 156" preserveAspectRatio="none" role="img" aria-label="Valores diários dos lançamentos" onPointerLeave={()=>setHover(null)} onPointerMove={e=>{
 const box=e.currentTarget.getBoundingClientRect();
 setHover(Math.max(0,Math.round(((e.clientX-box.left)*600/box.width-8)/584*(data.length-1))));
 }}>
 <defs><linearGradient id={id} x2="0" y2="1"><stop stopColor="#ff6635" stopOpacity=".28"/><stop offset="1" stopColor="#ff6635" stopOpacity=".01"/></linearGradient></defs>
 {[14,46,79,111,144].map(v=><path key={v} d={'M0 '+v+'h600'} stroke="#ffffff0e"/>)}
 <path d={line+' L'+x(data.length-1)+' '+y(0)+' L'+x(0)+' '+y(0)+'Z'} fill={'url(#'+id+')'}/>
 <path d={line} fill="none" stroke="#ff723f" strokeWidth="2.3" strokeLinejoin="round" vectorEffect="non-scaling-stroke"/>
 <path d={'M'+x(index)+' 0V150'} stroke="#ffffff40" strokeDasharray="3 5"/>
 <circle cx={x(index)} cy={y(values[index])} r="4" fill="#ff7848" stroke="white"/>
 </svg><div className="axis">{data.map(([d],i)=>i%Math.ceil(data.length/6)===0?<span key={d}>{day(i)}</span>:null)}</div></section>
}
