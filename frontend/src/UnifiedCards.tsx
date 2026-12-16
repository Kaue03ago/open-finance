import {useEffect,useRef,useState} from 'react';

type Connection={id:string;name:string};
type Card={id:string;name:string;currency:string;balance:number;connectionId:string;connectionName:string};
type Result={status:string;cards:Card[];connections:(Connection&{status:string;cardCount:number|null})[];warnings:string[]};

export function UnifiedCards({connections,onOpen}:{connections:Connection[];onOpen:(connectionId:string,cardId:string,period:{from:string;to:string})=>void}){
 const today=new Date();const local=(d:Date)=>`${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;
 const [from,setFrom]=useState(local(new Date(today.getFullYear(),today.getMonth(),0))),[to,setTo]=useState(local(new Date(today.getFullYear(),today.getMonth()+1,0)));
 const validPeriod=!!from&&!!to&&from<=to;
 const [selected,setSelected]=useState(connections.map(c=>c.id));
 const [result,setResult]=useState<Result|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState('');
 const active=useRef<AbortController|null>(null);
 useEffect(()=>()=>active.current?.abort(),[]);
 function select(ids:string[]){active.current?.abort();setBusy(false);setSelected(ids);setResult(null);setError('')}
 async function consult(){
  active.current?.abort();const controller=new AbortController();active.current=controller;
  setBusy(true);setResult(null);setError('');
  try{
   const response=await fetch('/api/v1/cards/unified?'+new URLSearchParams({connectionIds:selected.join(',')}),{signal:controller.signal});
   const body=await response.json();controller.signal.throwIfAborted();
   if(!response.ok)throw Error(body.message||'Não foi possível consultar os cartões.');
   setResult(body);
  }catch(e){if(!controller.signal.aborted)setError(e instanceof Error?e.message:'Falha na consulta.')}
  finally{if(!controller.signal.aborted)setBusy(false)}
 }
 return <main className="unified-cards">
  <header><h1>Todos os seus cartões.</h1></header>
  <section className="panel"><div className="section-title"><h2>Bancos</h2><div><button onClick={()=>select(connections.map(c=>c.id))}>Selecionar todos</button> <button onClick={()=>select([])}>Limpar seleção</button></div></div>
   <div className="bank-checks">{connections.map(c=><label key={c.id}><input type="checkbox" checked={selected.includes(c.id)} onChange={()=>select(selected.includes(c.id)?selected.filter(id=>id!==c.id):[...selected,c.id])}/>{c.name}</label>)}</div>

  </section>
  <section className="filters"><label>Início do período<input type="date" required value={from} max={to} onChange={e=>setFrom(e.target.value)}/></label><label>Fim do período<input type="date" required value={to} min={from} onChange={e=>setTo(e.target.value)}/></label><button className="primary" disabled={!selected.length||busy||!validPeriod} onClick={consult}>{busy?'Consultando…':'Consultar cartões'}</button></section>
  <p className="period">O intervalo será aplicado ao abrir a prévia de cada cartão. A lista de cartões e os saldos informados não são filtrados por data; faturas fechadas continuam disponíveis por vencimento.</p>
  {!validPeriod&&<p role="alert" className="notice">Informe um intervalo válido, com início menor ou igual ao fim.</p>}
  {error&&<p role="alert" className="notice error">{error}</p>}
  {busy&&<p role="status" className="loading">Consultando os bancos selecionados…</p>}
  {result&&<>
   {result.status!=='COMPLETE'&&<p role="alert" className="notice error">{result.status==='FAILED'?'Nenhum banco pôde ser consultado. Tente novamente.':'Resultado parcial: alguns bancos não puderam ser consultados.'}</p>}
   <section className="panel"><div className="section-title"><h2>Resultado por banco</h2></div>{result.connections.map(c=><p key={c.id}>{c.name} · {c.status==='FAILED'?'Falha na consulta':c.status==='NO_CARDS'?'Nenhum cartão disponível':`${c.cardCount} cartão(ões)`}</p>)}</section>
   {!!result.cards.length&&<section className="panel"><div className="section-title"><h2>Cartões disponíveis</h2><span>{result.cards.length} cartões</span></div><div className="card-gallery">{result.cards.map(card=><article className="bank-card" key={`${card.connectionId}/${card.id}`}><div className="bank-card-top"><span>{card.connectionName}</span><span className="card-chip" aria-hidden="true"/></div><h3>{card.name.trim()}</h3><div><small>Saldo informado · {card.currency}</small><strong>{new Intl.NumberFormat('pt-BR',{style:'currency',currency:card.currency}).format(card.balance)}</strong></div><button className="primary" disabled={!validPeriod} aria-label={`Ver prévia de ${card.name.trim()} — ${card.connectionName}`} onClick={()=>onOpen(card.connectionId,card.id,{from,to})}>Ver lançamentos no período ↗</button></article>)}</div><p className="period">O saldo informado não é o total do período. Ao abrir o cartão, a prévia usa as datas acima; faturas fechadas podem ser escolhidas explicitamente na tela de detalhes.</p></section>}
  </>}
  {!result&&!busy&&!error&&<p className="empty">Selecione um, vários ou todos os bancos para consultar.</p>}
 </main>;
}
