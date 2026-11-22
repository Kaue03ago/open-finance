import {useEffect,useRef,useState} from 'react';

type Connection={id:string;name:string};
type Card={id:string;name:string;currency:string;balance:number;connectionId:string;connectionName:string};
type Result={status:string;cards:Card[];connections:(Connection&{status:string;cardCount:number|null})[];warnings:string[]};

export function UnifiedCards({connections,onOpen}:{connections:Connection[];onOpen:(connectionId:string,cardId:string)=>void}){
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
  <header><span className="eyebrow">MEU FINANCEIRO / CARTÕES</span></header>
  <div className="heading"><div><h1>Todos os seus cartões.</h1><p>Escolha os bancos e abra um cartão para conferir suas faturas.</p></div></div>
  <section className="panel"><div className="section-title"><h2>Bancos</h2><div><button onClick={()=>select(connections.map(c=>c.id))}>Selecionar todos</button> <button onClick={()=>select([])}>Limpar seleção</button></div></div>
   <div className="bank-checks">{connections.map(c=><label key={c.id}><input type="checkbox" checked={selected.includes(c.id)} onChange={()=>select(selected.includes(c.id)?selected.filter(id=>id!==c.id):[...selected,c.id])}/>{c.name}</label>)}</div>
   <button className="primary" disabled={!selected.length||busy} onClick={consult}>{busy?'Consultando…':'Consultar cartões'}</button>
  </section>
  {error&&<p role="alert" className="notice error">{error}</p>}
  {busy&&<p role="status" className="loading">Consultando os bancos selecionados…</p>}
  {result&&<>
   {result.status!=='COMPLETE'&&<p role="alert" className="notice error">{result.status==='FAILED'?'Nenhum banco pôde ser consultado. Tente novamente.':'Resultado parcial: alguns bancos não puderam ser consultados.'}</p>}
   <section className="panel"><div className="section-title"><h2>Resultado por banco</h2></div>{result.connections.map(c=><p key={c.id}>{c.name} · {c.status==='FAILED'?'Falha na consulta':c.status==='NO_CARDS'?'Nenhum cartão disponível':`${c.cardCount} cartão(ões)`}</p>)}</section>
   {!!result.cards.length&&<section className="panel"><div className="section-title"><h2>Cartões disponíveis</h2><span>{result.cards.length} cartões</span></div><div className="scroll"><table><thead><tr><th>Banco</th><th>Cartão</th><th className="right">Saldo informado</th><th>Faturas</th></tr></thead><tbody>{result.cards.map(card=><tr key={`${card.connectionId}/${card.id}`}><td>{card.connectionName}</td><td>{card.name.trim()}</td><td className="right">{new Intl.NumberFormat('pt-BR',{style:'currency',currency:card.currency}).format(card.balance)}</td><td><button className="primary" aria-label={`Ver faturas de ${card.name.trim()} — ${card.connectionName}`} onClick={()=>onOpen(card.connectionId,card.id)}>Ver faturas</button></td></tr>)}</tbody></table></div><p className="period">O saldo do cartão não representa necessariamente o total de uma fatura. Abra o cartão para escolher o vencimento.</p></section>}
  </>}
  {!result&&!busy&&!error&&<p className="empty">Selecione um, vários ou todos os bancos para consultar.</p>}
 </main>;
}
