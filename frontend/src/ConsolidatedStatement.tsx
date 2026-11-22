import {useEffect,useRef,useState} from 'react';

type Connection={id:string;name:string};
type Summary={currency:string;inflowCount:number;outflowCount:number;transactionCount:number;inflowTotal:number|null;outflowTotal:number|null;netFlow:number|null};
type Row={id:string;description:string;date:string;amount:number|null;currency:string;status:string;connectionId:string;connectionName:string;accountId:string;accountName:string};
type Result={status:'COMPLETE'|'PARTIAL'|'FAILED';partial:boolean;period:{dateFrom:string;dateTo:string};connections:(Connection&{status:string;accountCount:number|null;summaryByCurrency:Summary[]|null;error?:{message:string}})[];summaryByCurrency:Summary[];dailySummary:(Summary&{date:string})[];inflows:Row[];outflows:Row[];pending:Row[];unclassified:Row[];warnings:string[]};
const money=(amount:number|null,currency:string)=>amount===null?'Indisponível':new Intl.NumberFormat('pt-BR',{style:'currency',currency}).format(amount);
const date=(value:string)=>value.split('-').reverse().join('/');
const local=(value:Date)=>`${value.getFullYear()}-${String(value.getMonth()+1).padStart(2,'0')}-${String(value.getDate()).padStart(2,'0')}`;

export function ConsolidatedStatement({connections}:{connections:Connection[]}){
 const [downloading,setDownloading]=useState(false);
 const now=new Date();
 const [selected,setSelected]=useState(connections.map(c=>c.id));
 const [from,setFrom]=useState(local(new Date(now.getFullYear(),now.getMonth(),1)));
 const [to,setTo]=useState(local(now));
 const [result,setResult]=useState<Result|null>(null),[error,setError]=useState(''),[busy,setBusy]=useState(false);
 const active=useRef<AbortController|null>(null);
 useEffect(()=>()=>active.current?.abort(),[]);
 async function consult(){
  if(!selected.length||!from||!to||from>to)return;
  active.current?.abort();const controller=new AbortController();active.current=controller;
  setBusy(true);setError('');setResult(null);
  try{
   const query=new URLSearchParams({connectionIds:selected.join(','),dateFrom:from,dateTo:to});
   const response=await fetch(`/api/v1/statements?${query}`,{signal:controller.signal});
   const body=await response.json();controller.signal.throwIfAborted();
   if(!response.ok)throw Error(body.message||'Não foi possível consultar o extrato.');
   setResult(body);
  }catch(e){if(!controller.signal.aborted)setError(e instanceof Error?e.message:'Falha na consulta.');}
  finally{if(!controller.signal.aborted)setBusy(false);}
 }
 async function download(){
  if(!result)return;
  setDownloading(true);setError('');
  try{
   const query=new URLSearchParams({connectionIds:result.connections.map(c=>c.id).join(','),...result.period});
   const response=await fetch(`/api/v1/statements/export?${query}`);
   if(!response.ok){const body=await response.json();throw Error(body.message||'Falha ao exportar.');}
   const url=URL.createObjectURL(await response.blob());const a=document.createElement('a');a.href=url;
   a.download=`extrato-consolidado-${result.period.dateFrom}-${result.period.dateTo}.xlsx`;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);
  }catch(e){setError(e instanceof Error?e.message:'Falha ao exportar.');}finally{setDownloading(false);}
 }
 const changed=result&&(result.period.dateFrom!==from||result.period.dateTo!==to||result.connections.map(c=>c.id).sort().join(',')!==[...selected].sort().join(','));
 function rows(items:Row[],title:string){return <section className="panel"><div className="section-title"><h2>{title}</h2><span>{items.length} lançamentos</span></div>{!items.length?<p className="empty">Nenhum lançamento retornado.</p>:<div className="scroll"><table><thead><tr><th>Banco / conta</th><th>Descrição</th><th>Data</th><th>Status</th><th className="right">Valor</th></tr></thead><tbody>{items.map(r=><tr key={`${r.connectionId}:${r.accountId}:${r.id}`}><td>{r.connectionName}<small>{r.accountName}</small></td><td><strong>{r.description}</strong></td><td>{date(r.date)}</td><td>{r.status==='POSTED'?'Confirmado':r.status==='PENDING'?'Pendente':'Não confirmado'}</td><td className="right value">{money(r.amount,r.currency)}</td></tr>)}</tbody></table></div>}</section>}
 return <main><header><span className="eyebrow">MEU FINANCEIRO / EXTRATO CONSOLIDADO</span></header><div className="heading"><div><h1>Seus bancos, lado a lado.</h1><p>Escolha as conexões e consulte suas movimentações em um só lugar.</p></div></div>
 <form className="consolidated-form" onSubmit={e=>{e.preventDefault();void consult()}}>
  <fieldset className="bank-options"><legend>Bancos para consultar</legend><button type="button" className="subtle" onClick={()=>setSelected(connections.map(c=>c.id))}>Selecionar todos</button><button type="button" className="subtle" onClick={()=>setSelected([])}>Limpar seleção</button><div className="bank-checks">{connections.map(c=><label key={c.id}><input type="checkbox" checked={selected.includes(c.id)} onChange={e=>setSelected(current=>e.target.checked?[...current,c.id]:current.filter(id=>id!==c.id))}/>{c.name}</label>)}</div>{!selected.length&&<p className="amber">Selecione pelo menos um banco.</p>}</fieldset>
  <div className="filters"><label>De<input type="date" required value={from} max={to} onChange={e=>setFrom(e.target.value)}/></label><label>Até<input type="date" required value={to} min={from} onChange={e=>setTo(e.target.value)}/></label><button className="primary" disabled={!selected.length||busy||!from||!to||from>to}>{busy?'Consultando…':'Consultar'}</button></div>
 </form>
 {busy&&<p role="status" className="loading">Consultando os bancos selecionados…</p>}
 {error&&<p role="alert" className="notice error">{error} Tente consultar novamente.</p>}
 {!result&&!busy&&!error&&<p className="welcome">Selecione os bancos e o período e clique em Consultar.</p>}
 {result&&<><div className="export-bar"><p>Excel do período consultado · somente confirmados</p><button className="primary" disabled={downloading||result.partial||result.status!=='COMPLETE'} onClick={download}>{downloading?'Preparando…':'↓ Baixar Excel do extrato'}</button></div><p className="period">Resultado de {date(result.period.dateFrom)} a {date(result.period.dateTo)} · {result.connections.map(c=>c.name).join(', ')}</p>
 {changed&&<p className="notice">Os filtros foram alterados. Clique em Consultar para atualizar o resultado abaixo.</p>}
 {result.partial&&<div role="alert" className="notice error"><strong>{result.status==='FAILED'?'Nenhum banco pôde ser consultado.':'Resultado parcial — totais incompletos.'}</strong><p>Bancos com falha ficaram fora dos totais. Confira a situação de cada banco abaixo.</p></div>}
 {result.status!=='FAILED'&&result.summaryByCurrency.map(s=><section key={s.currency} aria-label={`Totais ${s.currency}`}><h2>{result.partial?'Totais dos bancos consultados':'Totais do período'} · {s.currency}</h2><div className="metrics">{[['Entradas',s.inflowTotal,s.inflowCount],['Saídas',s.outflowTotal,s.outflowCount],['Fluxo líquido',s.netFlow,s.transactionCount]].map(([label,total,count])=><article key={String(label)}><span>{label}</span><strong>{money(total as number|null,s.currency)}</strong><small>{count} movimentos confirmados</small></article>)}</div></section>)}
 <section className="panel"><div className="section-title"><h2>Resumo por banco</h2></div><div className="scroll"><table><thead><tr><th>Banco</th><th>Situação</th><th>Entradas</th><th>Saídas</th><th>Fluxo líquido</th></tr></thead><tbody>{result.connections.flatMap(c=>c.summaryByCurrency?.length?c.summaryByCurrency.map(s=><tr key={`${c.id}:${s.currency}`}><td>{c.name}<small>{c.accountCount} contas · {s.currency}</small></td><td>Consultado</td><td>{money(s.inflowTotal,s.currency)}</td><td>{money(s.outflowTotal,s.currency)}</td><td>{money(s.netFlow,s.currency)}</td></tr>):[<tr key={c.id}><td>{c.name}</td><td colSpan={4}>{c.status==='FAILED'?c.error?.message||'Falha na consulta':'Nenhuma conta bancária disponível'}</td></tr>])}</tbody></table></div></section>
 {result.status!=='FAILED'&&<>{rows(result.inflows,'Entradas')}{rows(result.outflows,'Saídas')}<section className="panel"><div className="section-title"><h2>Resumo diário por moeda</h2></div>{result.dailySummary.length?<div className="scroll"><table><thead><tr><th>Dia / moeda</th><th>Entradas / saídas</th><th>Entradas</th><th>Saídas</th><th>Fluxo líquido</th></tr></thead><tbody>{result.dailySummary.map(s=><tr key={`${s.date}:${s.currency}`}><td>{date(s.date)} · {s.currency}</td><td>{s.inflowCount} / {s.outflowCount}</td><td>{money(s.inflowTotal,s.currency)}</td><td>{money(s.outflowTotal,s.currency)}</td><td>{money(s.netFlow,s.currency)}</td></tr>)}</tbody></table></div>:<p className="empty">Nenhuma movimentação confirmada retornada no período.</p>}</section>{rows(result.pending,'Pendentes')}{rows(result.unclassified,'Status não confirmado')}</>}
 <details className="notice"><summary>Informações para conferência</summary>{result.warnings.map(w=><p key={w}>{w}</p>)}</details>
 </>}
 <footer>OpenFinance <span>Movimentação bruta · sem compensação de transferências próprias</span></footer></main>;
}
