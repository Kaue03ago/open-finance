import {afterEach,expect,test,vi} from 'vitest';
import {act,cleanup,fireEvent,render,screen,waitFor} from '@testing-library/react';
import {ConsolidatedStatement} from './ConsolidatedStatement';

afterEach(()=>{cleanup();vi.restoreAllMocks();vi.unstubAllGlobals()});
const connections=[{id:'a',name:'Banco A'},{id:'b',name:'Banco B'},{id:'c',name:'Banco C'}];
const summary={currency:'BRL',inflowCount:1,outflowCount:0,transactionCount:1,inflowTotal:20,outflowTotal:0,netFlow:20};
function result(ids:string[],status='COMPLETE'){
 return {status,partial:status!=='COMPLETE',period:{dateFrom:'2026-11-01',dateTo:'2026-11-30'},connections:connections.filter(c=>ids.includes(c.id)).map((c,i)=>({...c,status:status==='FAILED'||status==='PARTIAL'&&i===1?'FAILED':'SUCCESS',accountCount:1,summaryByCurrency:status==='FAILED'||status==='PARTIAL'&&i===1?null:[summary],error:{message:'Falha fictícia'}})),summaryByCurrency:status==='FAILED'?[]:[summary],dailySummary:[],inflows:[],outflows:[],pending:[],unclassified:[],warnings:[]};
}
function dates(){fireEvent.change(screen.getByLabelText('De'),{target:{value:'2026-11-01'}});fireEvent.change(screen.getByLabelText('Até'),{target:{value:'2026-11-30'}})}

test('selection supports subset all and one without automatic queries and empty selection is disabled',async()=>{
 const fetchMock=vi.fn(async(input:RequestInfo|URL)=>{
  const query=new URL(String(input),'http://localhost').searchParams;
  return {ok:true,json:async()=>result(query.get('connectionIds')!.split(','))};
 });vi.stubGlobal('fetch',fetchMock);
 render(<ConsolidatedStatement connections={connections}/>);dates();
 fireEvent.click(screen.getByLabelText('Banco B'));expect(fetchMock).not.toHaveBeenCalled();
 fireEvent.click(screen.getByRole('button',{name:'Consultar'}));
 await waitFor(()=>expect(fetchMock).toHaveBeenCalledTimes(1));
 expect(String(fetchMock.mock.calls[0][0])).toContain('connectionIds=a%2Cc');
 await screen.findByRole('heading',{name:'Resumo por banco'});
 fireEvent.click(screen.getByRole('button',{name:'Selecionar todos'}));
 expect(fetchMock).toHaveBeenCalledTimes(1);
 expect(screen.getByText(/Os filtros foram alterados/)).toBeTruthy();
 fireEvent.click(screen.getByRole('button',{name:'Consultar'}));
 await waitFor(()=>expect(fetchMock).toHaveBeenCalledTimes(2));
 expect(String(fetchMock.mock.calls[1][0])).toContain('connectionIds=a%2Cb%2Cc');
 await screen.findByRole('button',{name:'Consultar'});
 fireEvent.click(screen.getByRole('button',{name:'Limpar seleção'}));
 expect((screen.getByRole('button',{name:'Consultar'}) as HTMLButtonElement).disabled).toBe(true);
 fireEvent.click(screen.getByLabelText('Banco B'));
 fireEvent.click(screen.getByRole('button',{name:'Consultar'}));
 await waitFor(()=>expect(fetchMock).toHaveBeenCalledTimes(3));
 expect(String(fetchMock.mock.calls[2][0])).toContain('connectionIds=b&');
});

test('partial and total failures are visibly distinguished from zero movement',async()=>{
 const fetchMock=vi.fn().mockResolvedValueOnce({ok:true,json:async()=>result(['a','b'],'PARTIAL')}).mockResolvedValueOnce({ok:true,json:async()=>result(['a','b'],'FAILED')});
 vi.stubGlobal('fetch',fetchMock);render(<ConsolidatedStatement connections={connections.slice(0,2)}/>);dates();
 fireEvent.click(screen.getByRole('button',{name:'Consultar'}));
 await screen.findByText('Resultado parcial — totais incompletos.');
 expect(screen.getByText('Totais dos bancos consultados · BRL')).toBeTruthy();
 expect((screen.getByText('↓ Baixar Excel do extrato') as HTMLButtonElement).disabled).toBe(true);
 fireEvent.click(screen.getByRole('button',{name:'Consultar'}));
 await screen.findByText('Nenhum banco pôde ser consultado.');
 expect(screen.queryByLabelText('Totais BRL')).toBeNull();
});

test('unmount cancels pending request and no stale result is rendered on remount',async()=>{
 let resolve!:(value:unknown)=>void;
 const fetchMock=vi.fn((_input:RequestInfo|URL,_options?:RequestInit)=>new Promise(r=>{resolve=r}));vi.stubGlobal('fetch',fetchMock);
 const first=render(<ConsolidatedStatement connections={connections}/>);dates();
 fireEvent.click(screen.getByRole('button',{name:'Consultar'}));
 first.unmount();
 expect(fetchMock.mock.calls[0][1]?.signal?.aborted).toBe(true);
 render(<ConsolidatedStatement connections={connections}/>);
 await act(async()=>{resolve({ok:true,json:async()=>result(['a'])})});
 expect(screen.queryByRole('heading',{name:'Resumo por banco'})).toBeNull();
});


test('Excel download uses consulted banks and period instead of unapplied filters',async()=>{
 const fetchMock=vi.fn(async(input:RequestInfo|URL)=>String(input).includes('/export?')?{ok:true,blob:async()=>new Blob(['xlsx'])}:{ok:true,json:async()=>result(['a','b'])});
 vi.stubGlobal('fetch',fetchMock);
 vi.spyOn(URL,'createObjectURL').mockReturnValue('blob:fixture');vi.spyOn(URL,'revokeObjectURL').mockImplementation(()=>{});
 const click=vi.spyOn(HTMLAnchorElement.prototype,'click').mockImplementation(()=>{});
 render(<ConsolidatedStatement connections={connections.slice(0,2)}/>);dates();
 fireEvent.click(screen.getByRole('button',{name:'Consultar'}));
 await screen.findByText('↓ Baixar Excel do extrato');
 fireEvent.click(screen.getByLabelText('Banco B'));
 fireEvent.change(screen.getByLabelText('De'),{target:{value:'2026-10-01'}});
 fireEvent.click(screen.getByText('↓ Baixar Excel do extrato'));
 await waitFor(()=>expect(click).toHaveBeenCalled());
 expect(fetchMock).toHaveBeenLastCalledWith('/api/v1/statements/export?connectionIds=a%2Cb&dateFrom=2026-11-01&dateTo=2026-11-30');
});
